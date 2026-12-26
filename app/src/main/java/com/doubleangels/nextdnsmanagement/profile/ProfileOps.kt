package com.doubleangels.nextdnsmanagement.profile

import com.doubleangels.nextdnsmanagement.core.api.CopySection
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import androidx.lifecycle.ViewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.api.ProfileCopy
import com.doubleangels.nextdnsmanagement.core.backup.ProfileBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/** What came of a profile operation, shown once. */
sealed interface OpsOutcome {
    val id: Long

    data class Created(override val id: Long, val name: String) : OpsOutcome
    data class Duplicated(override val id: Long, val name: String, val rewritesMissing: Int) : OpsOutcome
    data class Renamed(override val id: Long) : OpsOutcome
    data class Deleted(override val id: Long, val name: String) : OpsOutcome
    data class DataCleared(override val id: Long) : OpsOutcome
    data class Copied(override val id: Long, val target: String, val failed: Int) : OpsOutcome
    data class Failed(override val id: Long, val error: AppError) : OpsOutcome
    data class BackedUp(override val id: Long) : OpsOutcome
    data class Restored(override val id: Long, val name: String, val rewritesMissing: Int) : OpsOutcome
    data class BadBackup(override val id: Long, val problem: ProfileBackup.Problem?) : OpsOutcome
}

/** A backup file read and checked, waiting for the user to name the new profile. */
data class RestoreDraft(val copy: ProfileCopy, val suggestedName: String)

data class OpsState(val busy: Boolean = false, val outcome: OpsOutcome? = null, val restore: RestoreDraft? = null)

/**
 * Profile-level operations: create, duplicate, rename and delete. They run in
 * the account's scope and reload the session's profile list when done, so
 * the switcher and the widget index follow.
 */
class ProfileOpsViewModel(private val graph: AppGraph) : ViewModel() {
    private val ids = AtomicLong()
    private val mutable = MutableStateFlow(OpsState())
    val state: StateFlow<OpsState> = mutable.asStateFlow()

    fun create(name: ProfileName) = run { api ->
        when (val r = api.createProfile(name)) {
            is ApiResult.Success -> {
                graph.session.reloadProfiles(select = r.value.id)
                OpsOutcome.Created(ids.incrementAndGet(), r.value.name)
            }
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    fun duplicate(source: ProfileId, name: ProfileName) = run { api ->
        when (val r = api.duplicateProfile(source, name)) {
            is ApiResult.Success -> {
                graph.session.reloadProfiles(select = r.value.profile.id)
                OpsOutcome.Duplicated(ids.incrementAndGet(), r.value.profile.name, r.value.rewritesMissing)
            }
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    fun rename(profile: ProfileId, name: ProfileName) = run { api ->
        when (val r = api.renameProfile(profile, name)) {
            is ApiResult.Success -> {
                graph.session.reloadProfiles()
                OpsOutcome.Renamed(ids.incrementAndGet())
            }
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    /** Copies [sections] of [source] onto [target], replacing what [target] had there. */
    fun copySections(source: ProfileId, target: ProfileSummary, sections: Set<CopySection>) = run { api ->
        when (val r = api.copySections(source, target.id, sections)) {
            is ApiResult.Success -> OpsOutcome.Copied(ids.incrementAndGet(), target.name, r.value.failed)
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    /** Deletes the profile's query logs on the server. */
    fun clearData(profile: ProfileId) = run { api ->
        when (val r = api.clearLogs(profile)) {
            is ApiResult.Success -> OpsOutcome.DataCleared(ids.incrementAndGet())
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    fun delete(profile: ProfileId, name: String) = run { api ->
        when (val r = api.deleteProfile(profile)) {
            is ApiResult.Success -> {
                graph.session.reloadProfiles()
                OpsOutcome.Deleted(ids.incrementAndGet(), name)
            }
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    /** Writes [profile]'s configuration as a backup file through [write], which runs off the main thread. */
    fun backup(profile: ProfileId, write: (String) -> Unit) = run { api ->
        when (val r = api.profileConfiguration(profile)) {
            is ApiResult.Success -> try {
                val text = ProfileBackup.encode(ProfileCopy.of(r.value))
                withContext(Dispatchers.IO) { write(text) }
                OpsOutcome.BackedUp(ids.incrementAndGet())
            } catch (_: IOException) {
                OpsOutcome.Failed(ids.incrementAndGet(), AppError.StorageUnavailable)
            }
            is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
        }
    }

    /** Checks a backup file. A good one waits in [OpsState.restore] for a name. [bytes] is null when it could not be read. */
    fun readBackup(bytes: ByteArray?) {
        val outcome = when (val decoded = bytes?.let(ProfileBackup::decode)) {
            null -> OpsOutcome.BadBackup(ids.incrementAndGet(), null)
            is ProfileBackup.Decoded.Failed -> OpsOutcome.BadBackup(ids.incrementAndGet(), decoded.problem)
            is ProfileBackup.Decoded.Ok -> {
                mutable.update { it.copy(restore = RestoreDraft(decoded.copy, decoded.name.orEmpty())) }
                return
            }
        }
        mutable.update { it.copy(outcome = outcome) }
    }

    fun cancelRestore() = mutable.update { it.copy(restore = null) }

    fun restore(name: ProfileName) {
        val draft = mutable.value.restore ?: return
        mutable.update { it.copy(restore = null) }
        run { api ->
            when (val r = api.createFromCopy(draft.copy.named(name))) {
                is ApiResult.Success -> {
                    graph.session.reloadProfiles(select = r.value.profile.id)
                    OpsOutcome.Restored(ids.incrementAndGet(), r.value.profile.name, r.value.rewritesMissing)
                }
                is ApiResult.Failure -> OpsOutcome.Failed(ids.incrementAndGet(), r.error)
            }
        }
    }

    fun outcomeShown(id: Long) = mutable.update { if (it.outcome?.id == id) it.copy(outcome = null) else it }

    /** One operation at a time. A second tap while one runs is ignored. */
    private fun run(block: suspend (NextDnsApi) -> OpsOutcome) {
        val context = graph.session.current ?: return
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true) }
        val api = NextDnsApi(graph.api, context.apiKey, onKeyRejected = { graph.session.reportKeyRejected(context.account) })
        context.scope.launch {
            val outcome = try {
                block(api)
            } finally {
                mutable.update { it.copy(busy = false) }
            }
            mutable.update { it.copy(outcome = outcome) }
        }
    }
}
