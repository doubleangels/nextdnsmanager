package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.ProfileCopy
import com.doubleangels.nextdnsmanagement.core.backup.ProfileBackup
import com.doubleangels.nextdnsmanagement.core.share.SharedText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareAndBackupTest {

    private fun shared(text: String?) = SharedText.candidates(text).map { it.ascii }

    @Test
    fun sharedLinksGiveTheHostAndItsParents() {
        assertEquals(listOf("ads.cdn.example.com", "cdn.example.com", "example.com"), shared("https://ads.cdn.example.com/x?y=1"))
        assertEquals(
            "A link inside a sentence wins over other words",
            listOf("www.example.org", "example.org"),
            shared("Look at this.page (https://www.example.org/a) it is great"),
        )
        assertEquals(listOf("example.net"), shared("example.net."))
        assertEquals("IDN hosts come out as punycode", listOf("xn--bcher-kva.example"), shared("bücher.example"))
        assertEquals("At most four", 4, shared("https://a.b.c.d.e.example.com").size)
    }

    @Test
    fun sharedTextWithoutADomainGivesNothing() {
        assertEquals(emptyList<String>(), shared(null))
        assertEquals(emptyList<String>(), shared("   "))
        assertEquals(emptyList<String>(), shared("Hello there. How are you"))
        assertEquals("An IP is not a domain", emptyList<String>(), shared("http://192.0.2.1/x"))
        assertEquals("Only the first 4 KiB is read", emptyList<String>(), shared("a ".repeat(3000) + "example.com"))
    }

    private val configuration = Json.parseToJsonElement(
        """{"id":"abc123","fingerprint":"fp","name":"Home",
           "setup":{"linkedIp":{"updateToken":"secret"}},
           "privacy":{"disguisedTrackers":true,"blocklists":[{"id":"oisd","name":"OISD","entries":5}]},
           "security":{"tlds":[{"id":"zip","spamhaus":3}]},
           "parentalControl":{"services":[{"id":"tiktok","active":true,"recreation":false,"website":"x"}]},
           "denylist":[{"id":"ads.example","active":true}],
           "rewrites":[{"id":"r1","name":"nas.home.arpa","type":"A","content":"192.168.1.10"}]}""",
    ).jsonObject

    @Test
    fun backupRoundTrip() {
        val copy = ProfileCopy.of(configuration)
        val text = ProfileBackup.encode(copy)
        assertFalse("No update token in a backup", "secret" in text)
        assertFalse("abc123" in text)
        val decoded = ProfileBackup.decode(text.encodeToByteArray()) as ProfileBackup.Decoded.Ok
        assertEquals(copy, decoded.copy)
        assertEquals("Home", decoded.name)
        assertEquals(listOf(ProfileCopy.PendingRewrite("nas.home.arpa", "192.168.1.10")), decoded.copy.rewrites)
        assertEquals(setOf("id"), decoded.copy.body["privacy"]!!.jsonObject["blocklists"]!!.jsonArray[0].jsonObject.keys)
    }

    @Test
    fun handEditedFilesAreReducedAgain() {
        val text = """{"format":"nextdns-manager-profile","version":1,
            "profile":{"id":"zzz","name":"X","setup":{},"privacy":{"natives":[{"id":"apple","name":"Apple"}]}}}"""
        val decoded = ProfileBackup.decode(text.encodeToByteArray()) as ProfileBackup.Decoded.Ok
        assertFalse(decoded.copy.body.containsKey("id"))
        assertFalse(decoded.copy.body.containsKey("setup"))
        assertEquals(setOf("id"), decoded.copy.body["privacy"]!!.jsonObject["natives"]!!.jsonArray[0].jsonObject.keys)
        assertTrue(decoded.copy.rewrites.isEmpty())
    }

    @Test
    fun badFilesAreRefused() {
        fun problem(text: String) = (ProfileBackup.decode(text.encodeToByteArray()) as ProfileBackup.Decoded.Failed).problem
        assertEquals(ProfileBackup.Problem.NotJson, problem("not json"))
        assertEquals(ProfileBackup.Problem.NotJson, problem("[1,2]"))
        assertEquals(ProfileBackup.Problem.NotABackup, problem("""{"data":{}}"""))
        assertEquals(ProfileBackup.Problem.NotABackup, problem("""{"format":"nextdns-manager-profile","version":1}"""))
        assertEquals(ProfileBackup.Problem.NotABackup, problem("""{"format":"nextdns-manager-profile","profile":{}}"""))
        assertEquals(ProfileBackup.Problem.NewerVersion(2), problem("""{"format":"nextdns-manager-profile","version":2,"profile":{}}"""))
        val big = ByteArray(ProfileBackup.MAX_BYTES + 1) { ' '.code.toByte() }
        assertEquals(ProfileBackup.Problem.TooLarge, (ProfileBackup.decode(big) as ProfileBackup.Decoded.Failed).problem)
        assertTrue(ProfileBackup.decode("""{"format":"nextdns-manager-profile","version":1,"profile":{}}""".encodeToByteArray()) is ProfileBackup.Decoded.Ok)
    }
}
