package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.IndexView
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import com.doubleangels.nextdnsmanagement.core.widget.WidgetRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRowsTest {
    private val a = AccountId.parse("account-a").valueOrNull()!!
    private val b = AccountId.parse("account-b").valueOrNull()!!
    private fun p(id: String) = ProfileId.parse(id).valueOrNull()!!
    private val index = listOf(
        ProfileIndexEntry(a, p("abc123"), "Home"),
        ProfileIndexEntry(a, p("def456"), "Kids"),
        ProfileIndexEntry(b, p("fed789"), "Work"),
    )

    @Test
    fun rowsForTheActiveAccountWithTheOneInUse() {
        val rows = WidgetRows.build(IndexView(false, index), a, "phone-def456.dns.nextdns.io.", showNamesWhenLocked = false)
        assertEquals(listOf("Home", "Kids"), rows.map { it.name })
        assertEquals(listOf(false, true), rows.map { it.inUse })
        assertEquals("abc123.dns.nextdns.io", rows[0].hostname)
        assertEquals(listOf(1, 2), rows.map { it.number })
    }

    @Test
    fun fallsBackToTheFirstAccountAndHidesNamesUnderAppLock() {
        val unknown = AccountId.parse("account-gone").valueOrNull()!!
        val rows = WidgetRows.build(IndexView(true, index), unknown, null, showNamesWhenLocked = false)
        assertEquals(listOf(a, a), rows.map { it.account })
        assertEquals(listOf(null, null), rows.map { it.name })
        assertTrue(rows.none { it.inUse })
        assertEquals("Allowed by the setting", "Home", WidgetRows.build(IndexView(true, index), a, null, showNamesWhenLocked = true)[0].name)
        assertEquals(emptyList<Any>(), WidgetRows.build(IndexView(false, emptyList()), a, null, false))
    }

    @Test
    fun tapsAreCheckedAgainstTheIndex() {
        val view = IndexView(false, index)
        assertEquals("fed789.dns.nextdns.io", WidgetRows.hostnameFor(view, "account-b", "fed789"))
        assertNull("Profile of another account", WidgetRows.hostnameFor(view, "account-a", "fed789"))
        assertNull(WidgetRows.hostnameFor(view, "account-a", "zzz999"))
        assertNull(WidgetRows.hostnameFor(view, null, null))
    }
}
