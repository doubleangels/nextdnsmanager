package com.doubleangels.nextdnsmanagement.platform.legacy

import android.content.Context
import java.io.File
import java.security.KeyStore

/**
 * Removes what the legacy app (5.x) left behind. Decision D2: settings are reset, not
 * migrated, so the old encrypted preferences, their Keystore master key and the
 * Sentry and Firebase caches are deleted once on the first start of the new app.
 */
public object LegacyData {
    private const val PREFERENCES = "MyAppPreferences"
    private const val MASTER_KEY_ALIAS = "_androidx_security_master_key_"
    private val CACHE_DIRS = listOf("sentry")
    private val FILE_PREFIXES = listOf("com.google.firebase", "FirebaseHeartBeat", "generatefid", "PersistedInstallation")

    /** Returns true if the legacy app had stored settings, which means this is an upgrade. */
    public fun remove(context: Context): Boolean {
        val upgraded = File(context.dataDir, "shared_prefs/$PREFERENCES.xml").exists()
        context.deleteSharedPreferences(PREFERENCES)
        File(context.dataDir, "shared_prefs").listFiles()
            ?.filter { file -> FILE_PREFIXES.any { file.name.startsWith(it) } }
            ?.forEach { it.delete() }
        context.filesDir.listFiles()
            ?.filter { file -> FILE_PREFIXES.any { file.name.startsWith(it) } }
            ?.forEach { it.deleteRecursively() }
        CACHE_DIRS.forEach { File(context.cacheDir, it).deleteRecursively() }
        runCatching {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(MASTER_KEY_ALIAS)) store.deleteEntry(MASTER_KEY_ALIAS)
        }
        return upgraded
    }
}
