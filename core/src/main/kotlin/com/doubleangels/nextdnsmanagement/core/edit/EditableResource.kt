package com.doubleangels.nextdnsmanagement.core.edit

import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/** An edit that has not reached the server yet. [apply] is how it changes the value. */
public class PendingEdit<T> internal constructor(public val id: Long, internal val apply: (T) -> T)

/** An edit the server refused. The edit is gone from the overlay and the value was fetched again. */
public data class EditFailure(val id: Long, val error: AppError)

/**
 * What a screen shows for one resource. [base] is the last value from the
 * server and [pending] are the edits still on their way, oldest first.
 */
public data class EditState<T>(
    val base: Section<T> = Section.Loading,
    val pending: List<PendingEdit<T>> = emptyList(),
    /** True while a refresh runs over a value that is already on screen. */
    val refreshing: Boolean = false,
    /** The latest refused edit, until [EditableResource.failureShown]. */
    val failure: EditFailure? = null,
) {
    /** [base] with every pending edit applied in order: what the user should see. */
    val shown: Section<T>
        get() = when (base) {
            is Section.Ready -> Section.Ready(pending.fold(base.value) { value, edit -> edit.apply(value) })
            else -> base
        }

    val busy: Boolean get() = pending.isNotEmpty()
}

/**
 * One resource of a profile (its security settings, its denylist, and so on)
 * with its edits sent one at a time, in order (section 6.3).
 *
 * An edit shows at once as an overlay on the last fetched value. When the
 * server accepts it, it moves into the base value. When the server refuses
 * it, only that edit is dropped, the failure is reported and the value is
 * fetched again, so the screen ends up showing what the server holds.
 *
 * Fetches go through the same queue as edits. A fetch therefore never
 * overlaps an edit, and its answer already includes every edit before it.
 */
public class EditableResource<T>(
    scope: CoroutineScope,
    private val fetch: suspend () -> ApiResult<T>,
) {
    private sealed interface Job {
        data class Edit<T>(val edit: PendingEdit<T>, val send: suspend () -> ApiResult<*>) : Job
        data object Fetch : Job
    }

    private val jobs = Channel<Job>(Channel.UNLIMITED)
    private val mutableState = MutableStateFlow(EditState<T>())
    private val ids = AtomicLong(1)

    public val state: StateFlow<EditState<T>> = mutableState.asStateFlow()

    init {
        scope.launch {
            for (job in jobs) {
                when (job) {
                    is Job.Fetch -> runFetch()
                    is Job.Edit<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        runEdit(job as Job.Edit<T>)
                    }
                }
            }
        }
    }

    /** Fetches the value. Edits already queued go first. */
    public fun refresh() {
        jobs.trySend(Job.Fetch)
    }

    /**
     * Queues an edit and shows it at once. [send] makes the call. Returns the
     * edit's id, or null while there is no value to edit yet.
     */
    public fun edit(apply: (T) -> T, send: suspend () -> ApiResult<*>): Long? {
        if (mutableState.value.base !is Section.Ready) return null
        val edit = PendingEdit(ids.getAndIncrement(), apply)
        mutableState.update { it.copy(pending = it.pending + edit) }
        jobs.trySend(Job.Edit(edit, send))
        return edit.id
    }

    public fun failureShown(id: Long) {
        mutableState.update { if (it.failure?.id == id) it.copy(failure = null) else it }
    }

    /** Stops the queue. Edits not yet sent are dropped. */
    public fun close() {
        jobs.close()
    }

    private suspend fun runFetch() {
        mutableState.update { it.copy(refreshing = it.base is Section.Ready) }
        val result = fetch()
        mutableState.update { state ->
            when (result) {
                is ApiResult.Success -> state.copy(base = Section.Ready(result.value), refreshing = false)
                // A failed refresh keeps the value on screen. Only a first load shows the error.
                is ApiResult.Failure -> state.copy(
                    base = if (state.base is Section.Ready) state.base else Section.Failed(result.error),
                    refreshing = false,
                    failure = if (state.base is Section.Ready) state.failure ?: EditFailure(ids.getAndIncrement(), result.error) else state.failure,
                )
            }
        }
    }

    private suspend fun runEdit(job: Job.Edit<T>) {
        when (val result = job.send()) {
            is ApiResult.Success -> mutableState.update { state ->
                val base = state.base
                state.copy(
                    base = if (base is Section.Ready) Section.Ready(job.edit.apply(base.value)) else base,
                    pending = state.pending - job.edit,
                )
            }
            is ApiResult.Failure -> {
                mutableState.update { state ->
                    state.copy(pending = state.pending - job.edit, failure = EditFailure(job.edit.id, result.error))
                }
                runFetch()
            }
        }
    }
}
