package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The public catalogs, cached in memory for the session (section 6.3). A
 * failed fetch is not cached, so the next caller tries again. Concurrent
 * callers wait for one request instead of sending their own.
 */
public class Catalogs(private val api: CatalogApi) {

    private class Slot<T> {
        val mutex = Mutex()
        @Volatile var value: T? = null
    }

    private val blocklists = HashMap<String, Slot<List<BlocklistRef>>>()
    private val natives = Slot<List<CatalogItem>>()
    private val services = Slot<List<CatalogItem>>()
    private val categories = Slot<List<CatalogItem>>()
    private val tlds = Slot<List<Tld>>()
    private val trackers = HashMap<String, Slot<Tracker>>()

    public suspend fun blocklists(locale: String): ApiResult<List<BlocklistRef>> =
        load(synchronized(blocklists) { blocklists.getOrPut(locale) { Slot() } }) { api.blocklists(locale) }

    public suspend fun natives(): ApiResult<List<CatalogItem>> = load(natives) { api.natives() }

    public suspend fun services(): ApiResult<List<CatalogItem>> = load(services) { api.services() }

    public suspend fun categories(): ApiResult<List<CatalogItem>> = load(categories) { api.categories() }

    public suspend fun tlds(): ApiResult<List<Tld>> = load(tlds) { api.tlds() }

    /** What NextDNS knows about a tracker, for log insights. */
    public suspend fun tracker(id: String): ApiResult<Tracker> =
        load(synchronized(trackers) { trackers.getOrPut(id) { Slot() } }) { api.tracker(id) }

    /** Drops everything, for example when the app language changes. */
    public fun clear() {
        synchronized(blocklists) { blocklists.clear() }
        synchronized(trackers) { trackers.clear() }
        natives.value = null
        services.value = null
        categories.value = null
        tlds.value = null
    }

    private suspend fun <T> load(slot: Slot<T>, fetch: suspend () -> ApiResult<T>): ApiResult<T> = slot.mutex.withLock {
        slot.value?.let { return ApiResult.Success(it) }
        fetch().also { if (it is ApiResult.Success) slot.value = it.value }
    }
}
