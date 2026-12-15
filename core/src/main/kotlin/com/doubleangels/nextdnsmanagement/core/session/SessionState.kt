package com.doubleangels.nextdnsmanagement.core.session

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import kotlinx.coroutines.CoroutineScope

/** An account as the UI sees it. The key itself is never part of UI state. */
public data class AccountSummary(val id: AccountId, val label: String, val keySuffix: String)

public data class ProfileSummary(val id: ProfileId, val name: String, val role: Role)

/** Lists the profiles a key can see. M6 implements it over `GET /profiles`. */
public fun interface ProfileDirectory {
    public suspend fun list(apiKey: ApiKey): ApiResult<List<ProfileSummary>>
}

/** Non-secret choices kept between launches. Account IDs are random, so they reveal nothing. */
public interface SessionPreferences {
    public fun activeAccount(): AccountId?
    public fun setActiveAccount(id: AccountId?)
    public fun selectedProfile(account: AccountId): ProfileId?
    public fun setSelectedProfile(account: AccountId, profile: ProfileId?)
    public fun clear()
}

/** The profiles of the active account. */
public sealed interface Profiles {
    public data object Loading : Profiles

    /** [lastError] is set when a refresh failed and this list is the last good one. */
    public data class Ready(
        val list: List<ProfileSummary>,
        val selected: ProfileSummary?,
        val lastError: AppError? = null,
    ) : Profiles

    public data class Failed(val error: AppError) : Profiles
}

public sealed interface SessionState {

    /** The vault has not been read yet. The UI shows nothing but a blank screen. */
    public data object Initializing : SessionState

    /** The vault cannot be read. The only way forward is to wipe it and sign in again. */
    public data class StorageUnavailable(val failure: VaultFailure) : SessionState

    public data object NoAccounts : SessionState

    /**
     * App lock is on and the user has not authenticated. [canUnlock] is false
     * when the device no longer has a screen lock, in which case the UI offers
     * "sign out and wipe" instead of a prompt that can never succeed.
     */
    public data class Locked(val canUnlock: Boolean) : SessionState

    public data class Active(
        val account: AccountSummary,
        val accounts: List<AccountSummary>,
        val damaged: List<AccountId>,
        val profiles: Profiles,
    ) : SessionState {
        /** The role on the selected profile. Null until profiles load. */
        val role: Role? get() = (profiles as? Profiles.Ready)?.selected?.role
    }

    /** The active account's key was refused. Other accounts are unaffected. */
    public data class KeyRejected(
        val account: AccountSummary,
        val accounts: List<AccountSummary>,
        val damaged: List<AccountId>,
    ) : SessionState
}

/**
 * The active account as repositories see it. [scope] is cancelled when the
 * account stops being active, so no request or stream outlives a switch.
 */
public class AccountContext internal constructor(
    public val account: AccountId,
    public val apiKey: ApiKey,
    public val scope: CoroutineScope,
) {
    internal var profilesRequested: Boolean = false
    override fun toString(): String = "AccountContext(${account.value})"
}

public sealed interface AccountResult {
    public data class Done(val account: AccountSummary) : AccountResult

    /** The key was checked against the API and refused, or the check failed. */
    public data class Failed(val error: AppError) : AccountResult

    public data class StorageFailed(val failure: VaultFailure) : AccountResult

    /** This key is already stored for [account]. */
    public data class AlreadyAdded(val account: AccountId) : AccountResult

    /** The new key sees none of the account's known profiles, so it is probably another account's key. */
    public data object NoSharedProfiles : AccountResult

    /** The session is locked, not loaded, or the account does not exist. */
    public data object NotReady : AccountResult
}
