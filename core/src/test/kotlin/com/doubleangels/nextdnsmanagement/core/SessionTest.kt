package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.MonotonicClock
import com.doubleangels.nextdnsmanagement.core.session.ProfileDirectory
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.Session
import com.doubleangels.nextdnsmanagement.core.session.SessionPreferences
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.AesGcmVaultCipher
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import com.doubleangels.nextdnsmanagement.core.vault.StoredAccount
import com.doubleangels.nextdnsmanagement.core.vault.MemoryVault
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.core.vault.VaultStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.InvalidKeyException
import java.security.KeyStoreException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@OptIn(ExperimentalCoroutinesApi::class)
class SessionTest {

    // ---- Fakes ----

    private class MemoryStorage : VaultStorage {
        var bytes: ByteArray? = null
        override fun read(): ByteArray? = bytes
        override fun write(bytes: ByteArray) { this.bytes = bytes.copyOf() }
        override fun delete() { bytes = null }
    }

    private class FakeDirectory : ProfileDirectory {
        val responses = mutableMapOf<ApiKey, ApiResult<List<ProfileSummary>>>()
        val gates = mutableMapOf<ApiKey, CompletableDeferred<ApiResult<List<ProfileSummary>>>>()
        val calls = mutableListOf<ApiKey>()

        override suspend fun list(apiKey: ApiKey): ApiResult<List<ProfileSummary>> {
            calls += apiKey
            gates.remove(apiKey)?.let { return it.await() }
            return responses[apiKey] ?: ApiResult.Failure(AppError.KeyRejected)
        }

        fun gate(key: ApiKey): CompletableDeferred<ApiResult<List<ProfileSummary>>> =
            CompletableDeferred<ApiResult<List<ProfileSummary>>>().also { gates[key] = it }
    }

    private class MemoryPreferences : SessionPreferences {
        var active: AccountId? = null
        val selected = mutableMapOf<AccountId, ProfileId>()
        override fun activeAccount(): AccountId? = active
        override fun setActiveAccount(id: AccountId?) { active = id }
        override fun selectedProfile(account: AccountId): ProfileId? = selected[account]
        override fun setSelectedProfile(account: AccountId, profile: ProfileId?) {
            if (profile == null) selected.remove(account) else selected[account] = profile
        }
        override fun clear() { active = null; selected.clear() }
    }

    private val storage = MemoryStorage()
    private var secret: SecretKey? = null
    private var keyFailure: Exception? = null
    private val vault = Vault(
        storage,
        AesGcmVaultCipher(
            key = {
                keyFailure?.let { throw it }
                secret ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { secret = it }
            },
            onDestroy = { secret = null },
            classify = { if (it is InvalidKeyException) VaultFailure.KeyInvalidated else null },
        ),
    )
    private val directory = FakeDirectory()
    private val preferences = MemoryPreferences()
    private var now = 1_000_000L
    private var deviceSecure = true

    private fun key(c: Char): ApiKey = ApiKey.parse(c.toString().repeat(40)).valueOrNull()!!
    private fun pid(s: String): ProfileId = ProfileId.parse(s).valueOrNull()!!
    private fun profile(id: String, name: String = "Profile $id", role: Role = Role.Owner) = ProfileSummary(pid(id), name, role)

    private val keyA = key('a')
    private val keyB = key('b')
    private val keyA2 = key('c')
    private val home = profile("home1", "Home")
    private val kids = profile("kids1", "Kids", Role.Editor)
    private val work = profile("work1", "Work", Role.Viewer)

    private var widgetUpdates = 0

    private fun TestScope.session(fallback: (() -> Vault)? = null): Session {
        // Not backgroundScope: advanceUntilIdle skips background work, and the session's work must run.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(SupervisorJob() + dispatcher)
        return Session(vault, directory, preferences, MonotonicClock { now }, { deviceSecure }, appScope, dispatcher, fallback) { widgetUpdates++ }
    }

    private fun TestScope.started(): Session = session().also { it.start(); advanceUntilIdle() }

    private fun <T> VaultResult<T>.ok(): T = (this as? VaultResult.Ok)?.value ?: error("Expected Ok but was $this")

    private fun stored(label: String, apiKey: ApiKey, vararg profiles: ProfileSummary): StoredAccount {
        val account = vault.addAccount(label, apiKey).ok()
        vault.writeIndex(account.id, profiles.map { ProfileIndexEntry(account.id, it.id, it.name) }).ok()
        directory.responses[apiKey] = ApiResult.Success(profiles.toList())
        return account
    }

    private val Session.active: SessionState.Active get() = state.value as? SessionState.Active ?: error("Expected Active but was ${state.value}")

    private val Session.ready: Profiles.Ready get() = active.profiles as? Profiles.Ready ?: error("Expected Ready but was ${active.profiles}")

    // ---- Start and app lock ----

    @Test
    fun startsInitializingThenNoAccounts() = runTest {
        val session = session()
        assertEquals(SessionState.Initializing, session.state.value)
        assertNull(session.current)
        session.start()
        session.start() // a second call is ignored
        advanceUntilIdle()
        assertEquals(SessionState.NoAccounts, session.state.value)
    }

    @Test
    fun coldStartWithAppLockNeverShowsAccountDataBeforeUnlock() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        val session = session()
        val seen = mutableListOf<SessionState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { session.state.collect { seen += it } }
        session.start()
        advanceUntilIdle()
        assertEquals(listOf(SessionState.Initializing, SessionState.Locked(canUnlock = true)), seen)
        assertTrue("No request may be made while locked", directory.calls.isEmpty())
        assertNull(session.current)

        session.unlock()
        advanceUntilIdle()
        assertEquals(listOf(home), session.ready.list)
        assertNotNull(session.current)
    }

    @Test
    fun immediateTimeoutLocksAsSoonAsTheAppLeaves() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        val session = started()
        session.unlock()
        advanceUntilIdle()
        session.onBackground()
        assertEquals(SessionState.Locked(true), session.state.value)
        session.onForeground()
        assertEquals(SessionState.Locked(true), session.state.value)
    }

    @Test
    fun backgroundTimeoutUsesTheMonotonicClock() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        val session = started()
        session.lockTimeout = LockTimeout.After1Minute
        assertEquals(LockTimeout.After1Minute, session.lockTimeout)
        session.unlock()
        advanceUntilIdle()

        session.onBackground()
        now += 59_999
        session.onForeground()
        assertTrue(session.state.value is SessionState.Active)

        session.onBackground()
        now += 60_000
        session.onForeground()
        // Locked synchronously, before any frame could draw the old screen.
        assertEquals(SessionState.Locked(true), session.state.value)
    }

    @Test
    fun aClockThatRunsBackwardsLocks() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        val session = started()
        session.lockTimeout = LockTimeout.After15Minutes
        session.unlock()
        session.onBackground()
        now -= 5_000
        session.onForeground()
        assertEquals(SessionState.Locked(true), session.state.value)
    }

    @Test
    fun foregroundRefreshDoesNotRunWhileLocked() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        val session = started()
        session.onForeground()
        advanceUntilIdle()
        assertTrue(directory.calls.isEmpty())
    }

    @Test
    fun lockNowAndToggleAppLock() = runTest {
        stored("Main", keyA, home)
        val session = started()
        session.lockNow() // no effect while app lock is off
        assertTrue(session.state.value is SessionState.Active)
        session.setAppLock(true).ok()
        assertTrue(session.appLockEnabled)
        assertTrue(vault.load().ok().appLock)
        assertTrue("Turning the lock on does not lock the user out", session.state.value is SessionState.Active)
        session.lockNow()
        assertEquals(SessionState.Locked(true), session.state.value)
        session.unlock()
        session.setAppLock(false).ok()
        assertFalse(vault.load().ok().appLock)
        session.onBackground()
        assertTrue(session.state.value is SessionState.Active)
    }

    @Test
    fun removedScreenLockOffersOnlyWipe() = runTest {
        stored("Main", keyA, home)
        vault.setAppLock(true).ok()
        deviceSecure = false
        val session = started()
        assertEquals(SessionState.Locked(canUnlock = false), session.state.value)
        assertEquals(AccountResult.NotReady, session.addAccount(keyB))
        assertFalse(session.switchAccount(AccountId.generate()))

        session.signOutAndWipe()
        assertEquals(SessionState.NoAccounts, session.state.value)
        assertFalse(session.appLockEnabled)
        assertNull(storage.bytes)
        assertNull(preferences.active)
    }

    @Test
    fun invalidatedKeystoreKeyRecoversThroughWipe() = runTest {
        stored("Main", keyA, home)
        keyFailure = InvalidKeyException("invalidated")
        val session = started()
        assertEquals(SessionState.StorageUnavailable(VaultFailure.KeyInvalidated), session.state.value)
        assertEquals(AccountResult.NotReady, session.addAccount(keyB))

        session.signOutAndWipe()
        keyFailure = null
        assertEquals(SessionState.NoAccounts, session.state.value)
        directory.responses[keyB] = ApiResult.Success(listOf(work))
        assertTrue(session.addAccount(keyB) is AccountResult.Done)
        assertEquals(listOf(work), session.ready.list)
    }

    @Test
    fun onlyDamagedEntriesLeftIsStorageUnavailable() = runTest {
        stored("Main", keyA, home)
        val text = storage.bytes!!.toString(Charsets.UTF_8)
        val sealed = Regex("\"sealed\":\"([^\"]+)\"").find(text)!!.groupValues[1]
        val flipped = (if (sealed[5] == 'A') "B" else "A").let { sealed.substring(0, 5) + it + sealed.substring(6) }
        storage.bytes = text.replace(sealed, flipped).toByteArray()
        val session = started()
        assertEquals(SessionState.StorageUnavailable(VaultFailure.Corrupt), session.state.value)
    }

    // ---- Sign in ----

    @Test
    fun signInStoresTheKeyAndShowsProfilesWithoutASecondRequest() = runTest {
        val session = started()
        directory.responses[keyA] = ApiResult.Success(listOf(home, kids))
        val result = session.addAccount(keyA) as AccountResult.Done
        assertEquals("Home", result.account.label)
        assertEquals(keyA.suffix, result.account.keySuffix)
        assertEquals(1, directory.calls.size)
        assertEquals(home, session.ready.selected)
        assertEquals(Role.Owner, session.active.role)
        advanceUntilIdle()
        val contents = vault.load().ok()
        assertEquals(listOf(keyA), contents.accounts.map { it.apiKey })
        assertEquals(listOf(home.id, kids.id), contents.index.map { it.profile })
        assertEquals(result.account.id, preferences.active)
        assertEquals(AccountResult.AlreadyAdded(result.account.id), session.addAccount(keyA))
    }

    @Test
    fun signInWithAKeyThatSeesNoProfilesGetsADefaultLabel() = runTest {
        val session = started()
        directory.responses[keyA] = ApiResult.Success(emptyList())
        val result = session.addAccount(keyA) as AccountResult.Done
        assertEquals("NextDNS account", result.account.label)
        assertEquals(Profiles.Ready(emptyList(), null), session.active.profiles)
        assertNull(session.active.role)
    }

    @Test
    fun rejectedKeyIsNotStored() = runTest {
        val session = started()
        assertEquals(AccountResult.Failed(AppError.KeyRejected), session.addAccount(keyA))
        assertEquals(SessionState.NoAccounts, session.state.value)
        assertNull(storage.bytes)
    }

    @Test
    fun cancelledSignInStoresNothing() = runTest {
        val session = started()
        val gate = directory.gate(keyA)
        val job = launch { session.addAccount(keyA) }
        runCurrent()
        job.cancel()
        gate.complete(ApiResult.Success(listOf(home)))
        advanceUntilIdle()
        assertEquals(SessionState.NoAccounts, session.state.value)
        assertNull(storage.bytes)
    }

    // ---- Key rejection and replacement ----

    @Test
    fun keyRejectionAffectsOnlyThatAccount() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        val context = session.current!!
        val work = context.scope.launch { awaitCancellation() }

        session.reportKeyRejected(b.id)
        assertEquals(a.id, session.active.account.id)
        assertTrue(work.isActive)

        session.reportKeyRejected(a.id)
        val rejected = session.state.value as SessionState.KeyRejected
        assertEquals(a.id, rejected.account.id)
        assertEquals(2, rejected.accounts.size)
        assertNull(session.current)
        assertTrue("The rejected account's work stops", work.isCancelled)

        session.reportKeyRejected(AccountId.generate()) // unknown: ignored
        // A rejection sticks to its account until the key is replaced.
        assertTrue(session.switchAccount(b.id))
        advanceUntilIdle()
        assertEquals(b.id, (session.state.value as SessionState.KeyRejected).account.id)
        assertTrue("No request is made with a key known to be rejected", directory.calls.none { it == keyB })
    }

    @Test
    fun a401WhileLoadingProfilesMovesToKeyRejected() = runTest {
        val a = stored("A", keyA, home)
        directory.responses[keyA] = ApiResult.Failure(AppError.KeyRejected)
        val session = started()
        assertEquals(a.id, (session.state.value as SessionState.KeyRejected).account.id)
        session.onForeground()
        advanceUntilIdle()
        assertEquals("No more requests with a rejected key", 1, directory.calls.size)
    }

    @Test
    fun replacingTheKeyKeepsTheAccount() = runTest {
        val a = stored("Mine", keyA, home, kids)
        directory.responses[keyA] = ApiResult.Failure(AppError.KeyRejected)
        val session = started()
        directory.responses[keyA2] = ApiResult.Success(listOf(home, kids))

        val result = session.replaceKey(a.id, keyA2) as AccountResult.Done
        assertEquals(a.id, result.account.id)
        assertEquals("Mine", result.account.label)
        assertEquals(keyA2.suffix, session.active.account.keySuffix)
        assertEquals(keyA2, session.current!!.apiKey)
        assertEquals(listOf(keyA2), vault.load().ok().accounts.map { it.apiKey })
    }

    @Test
    fun aKeyFromAnotherAccountNeedsConfirmation() = runTest {
        val a = stored("Mine", keyA, home)
        val session = started()
        directory.responses[keyA2] = ApiResult.Success(listOf(work))
        assertEquals(AccountResult.NoSharedProfiles, session.replaceKey(a.id, keyA2))
        assertEquals(keyA, vault.load().ok().accounts.single().apiKey)
        assertTrue(session.replaceKey(a.id, keyA2, force = true) is AccountResult.Done)
        assertEquals(listOf(work), session.ready.list)
    }

    @Test
    fun replaceKeyRejectsBadInput() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        assertEquals(AccountResult.AlreadyAdded(b.id), session.replaceKey(a.id, keyB))
        assertEquals(AccountResult.NotReady, session.replaceKey(AccountId.generate(), keyA2))
        assertEquals(AccountResult.Failed(AppError.KeyRejected), session.replaceKey(a.id, keyA2))
        // Replacing a non-active account's key does not switch to it.
        directory.responses[keyA2] = ApiResult.Success(listOf(work))
        assertTrue(session.replaceKey(b.id, keyA2) is AccountResult.Done)
        assertEquals(a.id, session.active.account.id)
    }

    // ---- Switching and profiles ----

    @Test
    fun switchingAccountsClearsTheOldDataFirst() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        val old = session.current!!
        val oldWork = old.scope.launch { awaitCancellation() }

        val gateB = directory.gate(keyB)
        assertTrue(session.switchAccount(b.id))
        assertTrue(session.switchAccount(b.id)) // already active
        assertEquals(b.id, session.active.account.id)
        assertEquals("Nothing of A is visible while B loads", Profiles.Loading, session.active.profiles)
        assertTrue(oldWork.isCancelled)
        assertEquals(b.id, preferences.active)

        gateB.complete(ApiResult.Success(listOf(work)))
        advanceUntilIdle()
        assertEquals(listOf(work), session.ready.list)
        assertFalse(session.switchAccount(AccountId.generate()))
    }

    @Test
    fun aLateResultForTheOldAccountIsDropped() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        val gateA = directory.gate(keyA)
        session.onForeground() // refresh A, held at the gate
        runCurrent()
        session.switchAccount(b.id)
        advanceUntilIdle()
        gateA.complete(ApiResult.Success(listOf(home, kids)))
        advanceUntilIdle()
        assertEquals(b.id, session.active.account.id)
        assertEquals(listOf(work), session.ready.list)
        assertEquals(listOf(work.id), vault.load().ok().index.filter { it.account == b.id }.map { it.profile })
        assertEquals(listOf(home.id), vault.load().ok().index.filter { it.account == a.id }.map { it.profile })
    }

    @Test
    fun selectionSurvivesAndFallsBackWhenTheProfileIsDeleted() = runTest {
        val a = stored("A", keyA, home, kids)
        val session = started()
        assertTrue(session.selectProfile(kids.id))
        assertFalse(session.selectProfile(pid("nope1")))
        assertEquals(kids, session.ready.selected)
        assertEquals(Role.Editor, session.active.role)
        assertEquals(kids.id, preferences.selected[a.id])

        directory.responses[keyA] = ApiResult.Success(listOf(home))
        session.onForeground()
        advanceUntilIdle()
        assertEquals(home, session.ready.selected)
        assertEquals(home.id, preferences.selected[a.id])
        assertEquals(listOf(home.id), vault.load().ok().index.map { it.profile })
    }

    @Test
    fun reloadSelectsANewProfileOnceListed() = runTest {
        val a = stored("A", keyA, home)
        val session = started()
        assertEquals(home, session.ready.selected)
        directory.responses[keyA] = ApiResult.Success(listOf(home, kids))
        session.reloadProfiles(select = kids.id)
        advanceUntilIdle()
        assertEquals(listOf(home, kids), session.ready.list)
        assertEquals(kids, session.ready.selected)
        assertEquals(kids.id, preferences.selected[a.id])

        // Deleting the selected profile falls back to the first one left.
        directory.responses[keyA] = ApiResult.Success(listOf(home))
        session.reloadProfiles()
        advanceUntilIdle()
        assertEquals(home, session.ready.selected)
    }

    @Test
    fun offlineStartAndFailedRefresh() = runTest {
        stored("A", keyA, home)
        directory.responses[keyA] = ApiResult.Failure(AppError.Offline)
        val session = started()
        assertEquals(Profiles.Failed(AppError.Offline), session.active.profiles)
        assertFalse(session.selectProfile(home.id))

        directory.responses[keyA] = ApiResult.Success(listOf(home))
        session.onForeground()
        advanceUntilIdle()
        assertEquals(listOf(home), session.ready.list)

        directory.responses[keyA] = ApiResult.Failure(AppError.Timeout)
        session.onForeground()
        advanceUntilIdle()
        assertEquals("The last good list stays", listOf(home), session.ready.list)
        assertEquals(AppError.Timeout, session.ready.lastError)
    }

    // ---- Rename and remove ----

    @Test
    fun renameValidatesAndStores() = runTest {
        val a = stored("A", keyA, home)
        val session = started()
        assertEquals(AccountResult.Failed(AppError.Invalid(ValidationError.Empty)), session.rename(a.id, " \u202E\n "))
        assertEquals(AccountResult.Failed(AppError.Invalid(ValidationError.TooLong)), session.rename(a.id, "x".repeat(65)))
        assertEquals(AccountResult.NotReady, session.rename(AccountId.generate(), "Other"))
        val renamed = session.rename(a.id, "  Family\tDNS ") as AccountResult.Done
        assertEquals("Family DNS", renamed.account.label)
        assertEquals("Family DNS", session.active.account.label)
        assertEquals("Family DNS", vault.load().ok().accounts.single().label)
    }

    @Test
    fun removingTheActiveAccountSwitchesToTheNext() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        session.setAppLock(true).ok()
        val old = session.current!!

        assertTrue(session.removeAccount(a.id) is AccountResult.Done)
        advanceUntilIdle()
        assertFalse(old.scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
        assertEquals(b.id, session.active.account.id)
        assertEquals(listOf(work), session.ready.list)
        assertTrue(session.appLockEnabled)
        assertEquals(AccountResult.NotReady, session.removeAccount(a.id))

        assertTrue(session.removeAccount(b.id) is AccountResult.Done)
        assertEquals(SessionState.NoAccounts, session.state.value)
        assertFalse("Removing the last account turns the lock off with the vault", session.appLockEnabled)
        assertNull(storage.bytes)
    }

    @Test
    fun widgetsHearOfEveryChangeTheyShow() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        var expected = widgetUpdates
        directory.responses[keyA] = ApiResult.Success(listOf(home, kids))
        session.reloadProfiles()
        advanceUntilIdle()
        assertEquals("A renamed or added profile", ++expected, widgetUpdates)
        session.reloadProfiles()
        advanceUntilIdle()
        assertEquals("The same list writes nothing", expected, widgetUpdates)
        assertTrue(session.switchAccount(b.id))
        assertEquals("Switching account", ++expected, widgetUpdates)
        advanceUntilIdle()
        expected = widgetUpdates
        session.setAppLock(true).ok()
        assertEquals("App lock", ++expected, widgetUpdates)
        session.removeAccount(a.id)
        assertEquals("Removing an account", ++expected, widgetUpdates)
        session.signOutAndWipe()
        assertEquals("Wiping", ++expected, widgetUpdates)
    }

    @Test
    fun removingANonActiveAccountKeepsTheActiveOne() = runTest {
        val a = stored("A", keyA, home)
        val b = stored("B", keyB, work)
        preferences.active = a.id
        val session = started()
        val context = session.current
        session.removeAccount(b.id)
        assertSame(context, session.current)
        assertEquals(listOf(a.id), session.active.accounts.map { it.id })
    }

    @Test
    fun storageFailuresAreReported() = runTest {
        val a = stored("A", keyA, home)
        val session = started()
        keyFailure = InvalidKeyException("gone")
        assertEquals(AccountResult.StorageFailed(VaultFailure.KeyInvalidated), session.rename(a.id, "B"))
        assertEquals(VaultResult.Failed(VaultFailure.KeyInvalidated), session.setAppLock(true))
        directory.responses[keyB] = ApiResult.Success(listOf(work))
        assertEquals(AccountResult.StorageFailed(VaultFailure.KeyInvalidated), session.addAccount(keyB))
        directory.responses[keyA2] = ApiResult.Success(listOf(home))
        assertEquals(AccountResult.StorageFailed(VaultFailure.KeyInvalidated), session.replaceKey(a.id, keyA2))
        assertEquals("A", session.active.account.label)
    }

    // ---- Session-only mode ----

    @Test
    fun unavailableStorageFallsBackToMemoryAndWritesNothing() = runTest {
        keyFailure = KeyStoreException("no keystore")
        val session = session(fallback = { MemoryVault.create() }).also { it.start(); advanceUntilIdle() }
        directory.responses[keyA] = ApiResult.Success(listOf(home))
        assertTrue(session.addAccount(keyA) is AccountResult.Done)
        advanceUntilIdle()
        assertTrue(session.sessionOnly)
        assertEquals("Home", session.active.account.label)
        assertNull(storage.bytes)
    }

    @Test
    fun withoutFallbackUnavailableStorageFails() = runTest {
        keyFailure = KeyStoreException("no keystore")
        val session = started()
        directory.responses[keyA] = ApiResult.Success(listOf(home))
        assertEquals(AccountResult.StorageFailed(VaultFailure.Unavailable), session.addAccount(keyA))
        assertFalse(session.sessionOnly)
    }

    @Test
    fun otherStorageFailuresNeverFallBack() = runTest {
        keyFailure = InvalidKeyException("invalidated")
        val session = session(fallback = { MemoryVault.create() }).also { it.start(); advanceUntilIdle() }
        directory.responses[keyA] = ApiResult.Success(listOf(home))
        assertEquals(AccountResult.StorageFailed(VaultFailure.KeyInvalidated), session.addAccount(keyA))
        assertFalse(session.sessionOnly)
    }

    @Test
    fun wipeLeavesSessionOnlyModeAndTriesSecureStorageAgain() = runTest {
        keyFailure = KeyStoreException("no keystore")
        val session = session(fallback = { MemoryVault.create() }).also { it.start(); advanceUntilIdle() }
        directory.responses[keyA] = ApiResult.Success(listOf(home))
        session.addAccount(keyA)
        session.signOutAndWipe()
        assertFalse(session.sessionOnly)
        assertEquals(SessionState.NoAccounts, session.state.value)
        keyFailure = null
        assertTrue(session.addAccount(keyA) is AccountResult.Done)
        assertNotNull(storage.bytes)
        assertFalse(session.sessionOnly)
    }
}
