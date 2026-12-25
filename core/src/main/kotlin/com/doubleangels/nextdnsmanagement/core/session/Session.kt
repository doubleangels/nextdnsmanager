package com.doubleangels.nextdnsmanagement.core.session

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.text.SafeText
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import com.doubleangels.nextdnsmanagement.core.vault.StoredAccount
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Accounts, the active account and app lock, as one state machine.
 *
 * - The state is recomputed synchronously on every input, so a lifecycle call
 *   made before the first frame (such as [onForeground]) is reflected in that
 *   frame. There is no moment where [SessionState.Active] shows before
 *   [SessionState.Locked].
 * - Nothing goes to the network while locked. Profiles load after unlocking.
 * - Each active account gets its own [AccountContext]. Switching, removing or
 *   rejecting an account cancels its scope and drops its profiles first.
 * - Account changes are serialised. Once a change reaches the vault it runs to
 *   the end even if the caller is cancelled, so the vault and the state agree.
 */
public class Session(
    vault: Vault,
    private val directory: ProfileDirectory,
    private val preferences: SessionPreferences,
    clock: MonotonicClock,
    private val canAuthenticate: () -> Boolean,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val sessionOnlyVault: (() -> Vault)? = null,
    /**
     * Called when what the home screen widget shows may have changed: the profile
     * index, the active account, app lock, or a removed account (section 7.4).
     */
    private val onWidgetDataChanged: () -> Unit = {},
) {
    private val guard = Any()
    private val changes = Mutex()
    private val lock = AppLock(clock)

    private val mutableState = MutableStateFlow<SessionState>(SessionState.Initializing)
    public val state: StateFlow<SessionState> = mutableState.asStateFlow()

    // All fields below are guarded by [guard].
    private var started = false
    private val primaryVault: Vault = vault
    private var store: Vault = vault
    private var sessionOnlyMode = false
    private var loaded = false
    private var storageFailure: VaultFailure? = null
    private var accounts: List<StoredAccount> = emptyList()
    private var damaged: List<AccountId> = emptyList()
    private var index: List<ProfileIndexEntry> = emptyList()
    private val rejected = mutableSetOf<AccountId>()
    private var context: AccountContext? = null
    private var profiles: Profiles = Profiles.Loading

    /** The active account for repositories. Null while locked, rejected or signed out. */
    public val current: AccountContext?
        get() = synchronized(guard) { context?.takeIf { compute() is SessionState.Active } }

    public var lockTimeout: LockTimeout
        get() = synchronized(guard) { lock.timeout }
        set(value) = synchronized(guard) { lock.timeout = value }

    public val appLockEnabled: Boolean get() = synchronized(guard) { lock.enabled }

    /**
     * True when secure storage does not work on this device, so keys are kept in
     * memory only and must be entered again after the process ends. Never true
     * while a stored account exists: one vault is never mixed with the other.
     */
    public val sessionOnly: Boolean get() = synchronized(guard) { sessionOnlyMode }

    /** Reads the vault. Call once, at process start. */
    public fun start() {
        synchronized(guard) {
            if (started) return
            started = true
        }
        scope.launch {
            val result = withContext(io) { store.load() }
            synchronized(guard) {
                loaded = true
                when (result) {
                    is VaultResult.Failed -> if (!useSessionOnly(result.failure)) storageFailure = result.failure
                    is VaultResult.Ok -> {
                        val contents = result.value
                        lock.restore(contents.appLock)
                        accounts = contents.accounts
                        damaged = contents.damaged
                        index = contents.index
                        storageFailure = storageFailureFor(accounts, damaged)
                        val preferred = preferences.activeAccount()
                        activate(accounts.firstOrNull { it.id == preferred } ?: accounts.firstOrNull())
                    }
                }
                publish()
                requestProfiles(force = false)
            }
        }
    }

    // ---- Lifecycle and app lock ----

    public fun onBackground(): Unit = synchronized(guard) {
        lock.onBackground()
        publish()
    }

    /** Call from `onStart`, before the first frame. Also refreshes profiles, to pick up edits made on the web. */
    public fun onForeground(): Unit = synchronized(guard) {
        lock.onForeground()
        publish()
        requestProfiles(force = true)
    }

    /** The platform reported a successful authentication. */
    public fun unlock(): Unit = synchronized(guard) {
        lock.unlock()
        publish()
        requestProfiles(force = false)
    }

    public fun lockNow(): Unit = synchronized(guard) {
        lock.lockNow()
        publish()
    }

    /** Turns app lock on or off. The caller authenticates first. Every vault entry is sealed again. */
    public suspend fun setAppLock(enabled: Boolean): VaultResult<Unit> = change {
        if (synchronized(guard) { !isUsable() }) return@change VaultResult.Failed(VaultFailure.Unavailable)
        val result = withContext(io) { store.setAppLock(enabled) }
        if (result is VaultResult.Ok) {
            synchronized(guard) {
                if (enabled) lock.enable() else lock.disable()
                publish()
            }
            onWidgetDataChanged()
        }
        result
    }

    // ---- Accounts ----

    /**
     * Checks [apiKey] by listing its profiles, stores it and makes it active.
     * If the caller is cancelled before the key is stored, nothing is stored.
     */
    public suspend fun addAccount(apiKey: ApiKey): AccountResult = change {
        synchronized(guard) {
            if (!loaded || storageFailure != null || lock.isLocked) return@change AccountResult.NotReady
            accounts.firstOrNull { it.apiKey == apiKey }?.let { return@change AccountResult.AlreadyAdded(it.id) }
        }
        val list = when (val r = directory.list(apiKey)) {
            is ApiResult.Failure -> return@change AccountResult.Failed(r.error)
            is ApiResult.Success -> r.value
        }
        currentCoroutineContext().ensureActive()
        commit {
            val label = list.firstOrNull()?.name?.let(::cleanLabel)?.takeIf { it.isNotEmpty() } ?: DEFAULT_LABEL
            var target = synchronized(guard) { store }
            var stored = withContext(io) { target.addAccount(label, apiKey) }
            if (stored is VaultResult.Failed && synchronized(guard) { useSessionOnly(stored.failure) }) {
                target = synchronized(guard) { store }
                stored = withContext(io) { target.addAccount(label, apiKey) }
            }
            when (stored) {
                is VaultResult.Failed -> AccountResult.StorageFailed(stored.failure)
                is VaultResult.Ok -> {
                    val account = stored.value
                    synchronized(guard) {
                        accounts = accounts + account
                        activate(account)
                        showProfiles(list)
                        publish()
                    }
                    writeIndex(account.id, list)
                    AccountResult.Done(account.summary())
                }
            }
        }
    }

    /**
     * Replaces an account's key in place. The new key must see at least one of
     * the profiles known for this account, unless [force] is set, so a key from
     * another account is not stored under this one by mistake.
     */
    public suspend fun replaceKey(id: AccountId, apiKey: ApiKey, force: Boolean = false): AccountResult = change {
        val known = synchronized(guard) {
            if (!isUsable() || accounts.none { it.id == id }) return@change AccountResult.NotReady
            accounts.firstOrNull { it.apiKey == apiKey && it.id != id }?.let { return@change AccountResult.AlreadyAdded(it.id) }
            knownProfiles(id)
        }
        val list = when (val r = directory.list(apiKey)) {
            is ApiResult.Failure -> return@change AccountResult.Failed(r.error)
            is ApiResult.Success -> r.value
        }
        if (!force && known.isNotEmpty() && list.none { it.id in known }) return@change AccountResult.NoSharedProfiles
        currentCoroutineContext().ensureActive()
        commit {
            when (val stored = withContext(io) { store.replaceKey(id, apiKey) }) {
                is VaultResult.Failed -> AccountResult.StorageFailed(stored.failure)
                is VaultResult.Ok -> {
                    val account = stored.value
                    synchronized(guard) {
                        accounts = accounts.map { if (it.id == id) account else it }
                        rejected -= id
                        if (context?.account == id) {
                            activate(account)
                            showProfiles(list)
                        }
                        publish()
                    }
                    writeIndex(id, list)
                    AccountResult.Done(account.summary())
                }
            }
        }
    }

    public suspend fun rename(id: AccountId, label: String): AccountResult = change {
        val clean = cleanLabel(label)
        when {
            clean.isEmpty() -> return@change AccountResult.Failed(AppError.Invalid(ValidationError.Empty))
            clean.codePointCount(0, clean.length) > MAX_LABEL -> return@change AccountResult.Failed(AppError.Invalid(ValidationError.TooLong))
        }
        if (synchronized(guard) { !isUsable() || accounts.none { it.id == id } }) return@change AccountResult.NotReady
        commit {
            when (val stored = withContext(io) { store.rename(id, clean) }) {
                is VaultResult.Failed -> AccountResult.StorageFailed(stored.failure)
                is VaultResult.Ok -> synchronized(guard) {
                    accounts = accounts.map { if (it.id == id) stored.value else it }
                    publish()
                    AccountResult.Done(stored.value.summary())
                }
            }
        }
    }

    /** Removes an account, including one listed as damaged. Removing the active one switches to the next. */
    public suspend fun removeAccount(id: AccountId): AccountResult = change {
        if (synchronized(guard) { !loaded || lock.isLocked || (accounts.none { it.id == id } && id !in damaged) }) {
            return@change AccountResult.NotReady
        }
        commit {
            when (val removed = withContext(io) { store.removeAccount(id) }) {
                is VaultResult.Failed -> AccountResult.StorageFailed(removed.failure)
                is VaultResult.Ok -> synchronized(guard) {
                    val summary = accounts.firstOrNull { it.id == id }?.summary()
                    accounts = accounts.filter { it.id != id }
                    damaged = damaged - id
                    index = index.filter { it.account != id }
                    rejected -= id
                    preferences.setSelectedProfile(id, null)
                    if (accounts.isEmpty() && damaged.isEmpty()) lock.disable()
                    storageFailure = storageFailureFor(accounts, damaged)
                    if (context?.account == id || context == null) activate(accounts.firstOrNull())
                    publish()
                    requestProfiles(force = false)
                    AccountResult.Done(summary ?: AccountSummary(id, "", ""))
                }.also { onWidgetDataChanged() }
            }
        }
    }

    public fun switchAccount(id: AccountId): Boolean = synchronized(guard) {
        if (!isUsable()) return false
        if (context?.account == id) return true
        val account = accounts.firstOrNull { it.id == id } ?: return false
        activate(account)
        publish()
        requestProfiles(force = false)
        onWidgetDataChanged()
        true
    }

    /**
     * Loads the profile list again after a profile was created, duplicated,
     * renamed or deleted. [select], if given, is selected once it is listed.
     */
    public fun reloadProfiles(select: ProfileId? = null): Unit = synchronized(guard) {
        val ctx = context ?: return
        select?.let { preferences.setSelectedProfile(ctx.account, it) }
        requestProfiles(force = true)
    }

    public fun selectProfile(id: ProfileId): Boolean = synchronized(guard) {
        val ctx = context ?: return false
        val ready = profiles as? Profiles.Ready ?: return false
        val profile = ready.list.firstOrNull { it.id == id } ?: return false
        profiles = ready.copy(selected = profile)
        preferences.setSelectedProfile(ctx.account, id)
        publish()
        true
    }

    /**
     * Called by repositories on a 401 or 403. Moves that account, and only that
     * account, to [SessionState.KeyRejected] and stops its work.
     */
    public fun reportKeyRejected(id: AccountId): Unit = synchronized(guard) {
        if (accounts.none { it.id == id }) return
        rejected += id
        val ctx = context
        if (ctx?.account == id) ctx.scope.coroutineContext.job.cancelChildren()
        publish()
    }

    /** Deletes every account and the vault key. The recovery path from any state, including a lock that can never open. */
    public suspend fun signOutAndWipe(): Unit = change {
        commit {
            withContext(io) {
                store.wipe()
                if (store !== primaryVault) primaryVault.wipe()
            }
            synchronized(guard) {
                // The next sign-in tries secure storage again.
                store = primaryVault
                sessionOnlyMode = false
                loaded = true
                accounts = emptyList()
                damaged = emptyList()
                index = emptyList()
                rejected.clear()
                storageFailure = null
                lock.disable()
                activate(null)
                preferences.clear()
                publish()
            }
            onWidgetDataChanged()
        }
    }

    // ---- Internals ----

    private suspend fun <T> change(block: suspend () -> T): T = changes.withLock { block() }

    /** Runs a vault write and its state update to the end, even if the caller is cancelled meanwhile. */
    private suspend fun <T> commit(block: suspend () -> T): T = withContext(NonCancellable) { block() }

    /**
     * Must hold [guard]. Switches to the in-memory vault when secure storage is
     * unavailable and nothing is stored yet. Returns whether it switched.
     */
    private fun useSessionOnly(failure: VaultFailure): Boolean {
        val fallback = sessionOnlyVault ?: return false
        if (failure != VaultFailure.Unavailable || sessionOnlyMode || accounts.isNotEmpty() || damaged.isNotEmpty()) return false
        store = fallback()
        sessionOnlyMode = true
        return true
    }

    private fun isUsable(): Boolean = loaded && storageFailure == null && !lock.isLocked && accounts.isNotEmpty()

    /** Must hold [guard]. Cancels the previous account's work before anything of the next one is visible. */
    private fun activate(account: StoredAccount?) {
        context?.scope?.cancel()
        profiles = Profiles.Loading
        context = account?.let {
            val job = SupervisorJob(scope.coroutineContext[Job])
            AccountContext(it.id, it.apiKey, CoroutineScope(scope.coroutineContext + job))
        }
        preferences.setActiveAccount(account?.id)
    }

    /** Must hold [guard]. Loads profiles unless locked, rejected or already requested. */
    private fun requestProfiles(force: Boolean) {
        val ctx = context ?: return
        if (!loaded || lock.isLocked || ctx.account in rejected) return
        if (ctx.profilesRequested && !force) return
        ctx.profilesRequested = true
        ctx.scope.launch {
            val result = directory.list(ctx.apiKey)
            var write: List<ProfileSummary>? = null
            synchronized(guard) {
                if (context !== ctx) return@launch
                when (result) {
                    is ApiResult.Success -> {
                        showProfiles(result.value)
                        write = result.value
                    }
                    is ApiResult.Failure -> when (val error = result.error) {
                        AppError.KeyRejected -> {
                            rejected += ctx.account
                            ctx.scope.coroutineContext.job.cancelChildren()
                        }
                        else -> profiles = when (val current = profiles) {
                            is Profiles.Ready -> current.copy(lastError = error)
                            else -> Profiles.Failed(error)
                        }
                    }
                }
                publish()
            }
            write?.let { writeIndex(ctx.account, it) }
        }
    }

    /** Must hold [guard]. Keeps the saved selection if the profile still exists, else picks the first. */
    private fun showProfiles(list: List<ProfileSummary>) {
        val ctx = context ?: return
        val wanted = preferences.selectedProfile(ctx.account)
        val selected = list.firstOrNull { it.id == wanted } ?: list.firstOrNull()
        if (selected?.id != wanted) preferences.setSelectedProfile(ctx.account, selected?.id)
        profiles = Profiles.Ready(list, selected)
        ctx.profilesRequested = true
    }

    /** Keeps the widget's index in step. A failed write is not worth interrupting the user for. */
    private suspend fun writeIndex(account: AccountId, list: List<ProfileSummary>) {
        val rows = list.map { ProfileIndexEntry(account, it.id, it.name) }
        val changed = synchronized(guard) {
            if (accounts.none { it.id == account } || index.filter { it.account == account } == rows) return
            true
        }
        if (changed && withContext(io) { store.writeIndex(account, rows) } is VaultResult.Ok) {
            synchronized(guard) { index = index.filter { it.account != account } + rows }
            onWidgetDataChanged()
        }
    }

    /** Must hold [guard]. */
    private fun knownProfiles(id: AccountId): Set<ProfileId> {
        val fromIndex = index.filter { it.account == id }.map { it.profile }
        val live = if (context?.account == id) (profiles as? Profiles.Ready)?.list?.map { it.id }.orEmpty() else emptyList()
        return (fromIndex + live).toSet()
    }

    /** Must hold [guard]. */
    private fun publish() {
        mutableState.value = compute()
    }

    /** Must hold [guard]. The order of these checks is the security property: locked wins over everything with data. */
    private fun compute(): SessionState {
        if (!loaded) return SessionState.Initializing
        storageFailure?.let { return SessionState.StorageUnavailable(it) }
        val ctx = context ?: return SessionState.NoAccounts
        if (lock.isLocked) return SessionState.Locked(canAuthenticate())
        val summaries = accounts.map { it.summary() }
        val active = summaries.first { it.id == ctx.account }
        return if (ctx.account in rejected) {
            SessionState.KeyRejected(active, summaries, damaged)
        } else {
            SessionState.Active(active, summaries, damaged, profiles)
        }
    }

    private fun StoredAccount.summary(): AccountSummary = AccountSummary(id, label, apiKey.suffix)

    private fun Job.cancelChildren() {
        children.forEach { it.cancel() }
    }

    private companion object {
        const val DEFAULT_LABEL = "NextDNS account"
        const val MAX_LABEL = 64

        fun cleanLabel(label: String): String = SafeText.singleLine(label).trim()

        /** Only damaged entries left means nothing can be opened: treat it like an unreadable vault. */
        fun storageFailureFor(accounts: List<StoredAccount>, damaged: List<AccountId>): VaultFailure? =
            if (accounts.isEmpty() && damaged.isNotEmpty()) VaultFailure.Corrupt else null
    }
}
