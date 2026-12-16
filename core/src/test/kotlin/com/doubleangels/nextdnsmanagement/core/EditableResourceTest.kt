package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.edit.EditFailure
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.edit.EditableResource
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditableResourceTest {
    /** A server holding a list of strings, with calls that wait until the test lets them go. */
    private class Server(var value: List<String> = listOf("a")) {
        val fetches = ArrayDeque<CompletableDeferred<ApiResult<List<String>>>>()
        var fetchCount = 0

        suspend fun fetch(): ApiResult<List<String>> {
            fetchCount++
            val gate = fetches.removeFirstOrNull() ?: return ApiResult.Success(value)
            return gate.await()
        }
    }

    private fun <T> runTest(block: suspend CoroutineScope.(CoroutineScope) -> T) = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            withTimeout(5_000) { block(scope) }
        } finally {
            scope.cancel()
        }
    }

    private suspend fun <T> EditableResource<T>.until(check: (EditState<T>) -> Boolean) =
        state.first(check)

    @Test
    fun editsShowAtOnceAndAreSentOneAtATimeInOrder() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        assertNull("No edits before the first value", resource.edit({ it + "x" }) { ApiResult.Success(Unit) })
        resource.refresh()
        resource.until { it.base is Section.Ready }

        val first = CompletableDeferred<ApiResult<Unit>>()
        val second = CompletableDeferred<ApiResult<Unit>>()
        val order = mutableListOf<String>()
        val started = CompletableDeferred<Unit>()
        resource.edit({ it + "b" }) { order += "b"; started.complete(Unit); first.await() }
        resource.edit({ it + "c" }) { order += "c"; second.await() }

        assertEquals(Section.Ready(listOf("a", "b", "c")), resource.state.value.shown)
        started.await()
        assertEquals("The second edit waits for the first", listOf("b"), order)
        first.complete(ApiResult.Success(Unit))
        resource.until { it.pending.size == 1 }
        assertEquals(Section.Ready(listOf("a", "b")), resource.state.value.base)
        second.complete(ApiResult.Success(Unit))
        val done = resource.until { !it.busy }
        assertEquals(Section.Ready(listOf("a", "b", "c")), done.base)
        assertEquals("Accepted edits need no refetch", 1, server.fetchCount)
    }

    @Test
    fun aRefusedEditDropsOnlyItselfAndRefetches() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        resource.refresh()
        resource.until { it.base is Section.Ready }

        val gate = CompletableDeferred<ApiResult<Unit>>()
        val refused = resource.edit({ it + "bad" }) { gate.await() }!!
        resource.edit({ it + "good" }) { server.value = server.value + "good"; ApiResult.Success(Unit) }
        assertEquals(Section.Ready(listOf("a", "bad", "good")), resource.state.value.shown)

        gate.complete(ApiResult.Failure(AppError.Server(500)))
        val after = resource.until { !it.busy }
        assertEquals(Section.Ready(listOf("a", "good")), after.shown)
        assertEquals(refused, after.failure?.id)
        assertEquals(AppError.Server(500), after.failure?.error)
        assertEquals(2, server.fetchCount)

        resource.failureShown(refused)
        assertNull(resource.state.value.failure)
    }

    @Test
    fun aRefreshWaitsForEarlierEditsSoItNeverUndoesThem() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        resource.refresh()
        resource.until { it.base is Section.Ready }

        val gate = CompletableDeferred<ApiResult<Unit>>()
        resource.edit({ it + "b" }) { gate.await().also { server.value = listOf("a", "b") } }
        resource.refresh()
        gate.complete(ApiResult.Success(Unit))
        val done = resource.until { !it.busy && !it.refreshing && server.fetchCount == 2 }
        assertEquals(Section.Ready(listOf("a", "b")), done.base)
    }

    @Test
    fun aFirstLoadFailsVisiblyAndAFailedRefreshKeepsTheValue() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        server.fetches += CompletableDeferred(ApiResult.Failure(AppError.Offline))
        resource.refresh()
        assertEquals(Section.Failed(AppError.Offline), resource.until { it.base is Section.Failed }.base)
        assertNull(resource.state.value.failure)

        resource.refresh()
        resource.until { it.base is Section.Ready }
        val gate = CompletableDeferred<ApiResult<List<String>>>()
        server.fetches += gate
        resource.refresh()
        assertTrue(resource.until { it.refreshing }.refreshing)
        gate.complete(ApiResult.Failure(AppError.Offline))
        val after = resource.until { !it.refreshing }
        assertEquals(Section.Ready(listOf("a")), after.base)
        assertEquals(AppError.Offline, after.failure?.error)
        assertFalse(after.busy)
    }

    @Test
    fun anEditRefusedWhileTheRefetchAlsoFailsKeepsTheEditError() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        resource.refresh()
        resource.until { it.base is Section.Ready }
        server.fetches += CompletableDeferred(ApiResult.Failure(AppError.Offline))
        val id = resource.edit({ it + "b" }) { ApiResult.Failure(AppError.Server(400)) }
        val after = resource.until { !it.busy && !it.refreshing && server.fetchCount == 2 }
        assertEquals(EditFailure(id!!, AppError.Server(400)), after.failure)
        assertEquals(Section.Ready(listOf("a")), after.shown)
    }

    @Test
    fun closeStopsTheQueue() = runTest { scope ->
        val server = Server()
        val resource = EditableResource(scope) { server.fetch() }
        resource.close()
        resource.refresh()
        assertEquals(0, server.fetchCount)
    }
}
