package com.doubleangels.nextdnsmanagement.core.diagnostics

/**
 * The local diagnostics export for bug reports (section 7.5). It holds counts
 * and states, never names, IDs or keys, and the last crash is scrubbed again.
 */
public data class Diagnostics(
    val appVersion: String,
    val versionCode: Int,
    val androidSdk: Int,
    val device: String,
    val locale: String,
    val accounts: Int,
    val damagedAccounts: Int,
    val profiles: Int?,
    val sessionState: String,
    val appLock: Boolean,
    val sessionOnly: Boolean,
    val online: Boolean,
    val privateDns: String,
    val crashReports: Boolean,
    val lastCrash: String?,
) {
    public fun render(scrubber: Scrubber): String = buildString {
        appendLine("NextDNS Manager diagnostics")
        appendLine("App: $appVersion ($versionCode)")
        appendLine("Android: SDK $androidSdk")
        appendLine("Device: ${scrubber.scrub(device)}")
        appendLine("Locale: $locale")
        appendLine("Accounts: $accounts ($damagedAccounts damaged)")
        appendLine("Profiles in the active account: ${profiles ?: "not loaded"}")
        appendLine("Session: $sessionState")
        appendLine("App lock: ${onOff(appLock)}")
        appendLine("Session-only storage: ${onOff(sessionOnly)}")
        appendLine("Network: ${if (online) "online" else "offline"}")
        appendLine("Private DNS: $privateDns")
        appendLine("Crash reports: ${onOff(crashReports)}")
        appendLine()
        appendLine("Last crash:")
        append(lastCrash?.let(scrubber::scrub)?.take(CrashRecorder.MAX_CHARS) ?: "none")
        appendLine()
    }

    private fun onOff(value: Boolean) = if (value) "on" else "off"
}
