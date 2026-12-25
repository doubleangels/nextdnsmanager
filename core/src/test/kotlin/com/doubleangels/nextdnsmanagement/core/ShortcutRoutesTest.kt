package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutCleanup
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoutes
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.IndexView
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutRoutesTest {
    private val a = AccountId.parse("account-a").valueOrNull()!!
    private val b = AccountId.parse("account-b").valueOrNull()!!
    private fun p(id: String) = ProfileId.parse(id).valueOrNull()!!

    @Test
    fun routesRoundTripThroughTheirId() {
        val route = ShortcutRoutes.parse("account-a", "abc123", "Logs")!!
        assertEquals("account-a/abc123/Logs", route.id)
        assertEquals(route, ShortcutRoutes.fromId(route.id))
    }

    @Test
    fun tamperedPartsAreRefused() {
        assertNull("No destination", ShortcutRoutes.parse("account-a", "abc123", null))
        assertNull("Destination with a separator", ShortcutRoutes.parse("account-a", "abc123", "Logs/x"))
        assertNull("Destination too long", ShortcutRoutes.parse("account-a", "abc123", "L".repeat(33)))
        assertNull("Short account", ShortcutRoutes.parse("acc", "abc123", "Logs"))
        assertNull("Account with a separator", ShortcutRoutes.parse("account/a", "abc123", "Logs"))
        assertNull("Bad profile", ShortcutRoutes.parse("account-a", "ABC 123", "Logs"))
        assertNull(ShortcutRoutes.parse(null, "abc123", "Logs"))
        assertNull(ShortcutRoutes.parse("account-a", null, "Logs"))
        assertNull(ShortcutRoutes.fromId("account-a/abc123"))
        assertNull(ShortcutRoutes.fromId("account-a/abc123/Logs/extra"))
    }

    @Test
    fun cleanupDisablesGoneProfilesAndRenamesTheRest() {
        val view = IndexView(false, listOf(ProfileIndexEntry(a, p("abc123"), "Home"), ProfileIndexEntry(b, p("def456"), "Kids 2")))
        val shortcuts = mapOf(
            "account-a/abc123/Logs" to "Home",
            "account-a/zzz999/Logs" to "Old",
            "account-b/def456/Overview" to "Kids",
            "account-c/abc123/Logs" to "Home",
            "something-else" to null,
        )
        assertEquals(
            ShortcutCleanup(
                disable = listOf("account-a/zzz999/Logs", "account-c/abc123/Logs"),
                renamed = mapOf("account-b/def456/Overview" to "Kids 2"),
            ),
            ShortcutRoutes.cleanup(shortcuts, view),
        )
    }

    @Test
    fun recentShortcutsFollowTheWidgetNameRule() {
        assertTrue(ShortcutRoutes.mayPublishRecent(appLock = false, showNamesWhenLocked = false))
        assertFalse(ShortcutRoutes.mayPublishRecent(appLock = true, showNamesWhenLocked = false))
        assertTrue(ShortcutRoutes.mayPublishRecent(appLock = true, showNamesWhenLocked = true))
    }
}
