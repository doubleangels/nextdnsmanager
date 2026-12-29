package com.doubleangels.nextdnsmanagement.logs

import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReasonSectionTest {

    @Test
    fun reasonsOpenTheSectionThatHoldsTheirRule() {
        assertEquals(ProfileSection.Blocklists, reasonSection("blocklist:nextdns-recommended"))
        assertEquals(ProfileSection.Denylist, reasonSection("denylist"))
        assertEquals(ProfileSection.Allowlist, reasonSection("allowlist"))
        assertEquals(ProfileSection.Privacy, reasonSection("native:apple"))
        assertEquals(ProfileSection.Privacy, reasonSection("disguisedTrackers"))
        assertEquals(ProfileSection.Security, reasonSection("security:threat-intelligence-feeds"))
        assertEquals(ProfileSection.ParentalControl, reasonSection("parentalControl:services:tiktok"))
    }

    @Test
    fun unknownReasonsLinkNowhere() {
        assertNull(reasonSection("something-new"))
    }
}
