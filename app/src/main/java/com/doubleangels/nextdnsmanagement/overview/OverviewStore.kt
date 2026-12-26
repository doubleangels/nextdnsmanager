package com.doubleangels.nextdnsmanagement.overview

import android.content.Context
import com.doubleangels.nextdnsmanagement.core.analytics.CachedOverview
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewCache
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import java.io.File
import java.security.MessageDigest
import java.time.Instant

/**
 * The last Overview of each profile, on this device only, so the screen shows numbers
 * at once and refreshes after. It is kept out of backups, is written only while app
 * lock is off, and goes with sign out and wipe.
 */
class OverviewStore(context: Context) {
    private val dir = File(context.noBackupFilesDir, "overview")

    fun read(account: AccountId, profile: ProfileId): CachedOverview? =
        runCatching { file(account, profile).takeIf(File::isFile)?.readText() }.getOrNull()?.let(OverviewCache::decode)

    fun write(account: AccountId, profile: ProfileId, overview: Overview, at: Instant = Instant.now()) {
        runCatching {
            dir.mkdirs()
            val target = file(account, profile)
            val temp = File(dir, target.name + ".tmp")
            temp.writeText(OverviewCache.encode(overview, at))
            temp.renameTo(target)
        }
    }

    fun clear() {
        dir.deleteRecursively()
    }

    /** The name is a hash, so the folder does not list profile IDs. */
    private fun file(account: AccountId, profile: ProfileId): File {
        val digest = MessageDigest.getInstance("SHA-256").digest("${account.value}/${profile.value}".toByteArray())
        return File(dir, digest.joinToString("") { "%02x".format(it) }.take(32) + ".json")
    }
}
