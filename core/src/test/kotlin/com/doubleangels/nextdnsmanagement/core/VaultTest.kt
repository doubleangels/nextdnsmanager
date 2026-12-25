package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.AesGcmVaultCipher
import com.doubleangels.nextdnsmanagement.core.vault.IndexView
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import com.doubleangels.nextdnsmanagement.core.vault.StoredAccount
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import com.doubleangels.nextdnsmanagement.core.vault.VaultContents
import com.doubleangels.nextdnsmanagement.core.vault.VaultCryptoException
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.core.vault.VaultStorage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.InvalidKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class VaultTest {

    private class MemoryStorage : VaultStorage {
        var bytes: ByteArray? = null
        override fun read(): ByteArray? = bytes
        override fun write(bytes: ByteArray) { this.bytes = bytes.copyOf() }
        override fun delete() { bytes = null }
        val text: String get() = bytes!!.toString(Charsets.UTF_8)
    }

    private val storage = MemoryStorage()
    private var secret: SecretKey? = null
    private var destroyed = 0
    private var failWith: Exception? = null
    private val cipher = AesGcmVaultCipher(
        key = {
            failWith?.let { throw it }
            secret ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { secret = it }
        },
        onDestroy = { secret = null; destroyed++ },
        classify = { if (it is InvalidKeyException) VaultFailure.KeyInvalidated else null },
    )
    private val vault = Vault(storage, cipher)

    private val keyA = ApiKey.parse("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").valueOrNull()!!
    private val keyB = ApiKey.parse("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb").valueOrNull()!!
    private val p1 = ProfileId.parse("abc123").valueOrNull()!!
    private val p2 = ProfileId.parse("def456").valueOrNull()!!

    private fun <T> VaultResult<T>.ok(): T = (this as? VaultResult.Ok)?.value ?: error("Expected Ok but was $this")
    private fun contents(): VaultContents = vault.load().ok()

    @Test
    fun emptyVaultLoads() {
        assertEquals(VaultContents(false, emptyList(), emptyList(), emptyList()), contents())
    }

    @Test
    fun addRenameReplaceAndReload() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        assertEquals(listOf(a, b), contents().accounts)
        vault.rename(a.id, "Family").ok()
        vault.replaceKey(b.id, keyA).ok()
        // A new Vault on the same storage and key sees the same data.
        val reloaded = Vault(storage, cipher).load().ok()
        assertEquals(listOf(StoredAccount(a.id, "Family", keyA), StoredAccount(b.id, "Work", keyA)), reloaded.accounts)
    }

    @Test
    fun noPlaintextOnDisk() {
        vault.addAccount("My secret label", keyA).ok()
        vault.writeIndex(contents().accounts[0].id, listOf(ProfileIndexEntry(contents().accounts[0].id, p1, "Kids profile"))).ok()
        val text = storage.text
        for (secretText in listOf(keyA.reveal(), "My secret label", "Kids profile", "abc123")) {
            assertFalse("'$secretText' found in the vault file", text.contains(secretText))
        }
    }

    @Test
    fun noPlaintextFallbackWhenKeystoreUnavailable() {
        failWith = java.security.KeyStoreException("no keystore")
        assertEquals(VaultResult.Failed(VaultFailure.Unavailable), vault.addAccount("Home", keyA))
        assertNull("nothing written", storage.bytes)
    }

    @Test
    fun invalidatedKeyIsReported() {
        vault.addAccount("Home", keyA).ok()
        failWith = InvalidKeyException("Key permanently invalidated")
        assertEquals(VaultResult.Failed(VaultFailure.KeyInvalidated), vault.load())
        failWith = null
        assertEquals(VaultResult.Ok(Unit), vault.wipe())
        assertNull(storage.bytes)
        assertEquals(1, destroyed)
    }

    @Test
    fun wrongKeyMarksAccountsDamagedNotPlaintext() {
        val a = vault.addAccount("Home", keyA).ok()
        secret = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val loaded = contents()
        assertEquals(emptyList<StoredAccount>(), loaded.accounts)
        assertEquals(listOf(a.id), loaded.damaged)
    }

    @Test
    fun corruptFiles() {
        val cases = listOf(
            "not json",
            "[]",
            """{"version":2,"appLock":false,"accounts":[],"index":null}""",
            """{"version":1,"accounts":[],"index":null}""",
            """{"version":1,"appLock":false,"index":null}""",
            """{"version":1,"appLock":false,"accounts":[{"id":"../../x","sealed":"AAAA"}],"index":null}""",
            """{"version":1,"appLock":false,"accounts":[{"id":"0123456789abcdef","sealed":"%%%"}],"index":null}""",
            """{"version":1,"appLock":false,"accounts":[{"id":"0123456789abcdef","sealed":"AAAA"},{"id":"0123456789abcdef","sealed":"AAAA"}],"index":null}""",
        )
        for (c in cases) {
            storage.bytes = c.toByteArray()
            assertEquals("for $c", VaultResult.Failed(VaultFailure.Corrupt), vault.load())
        }
    }

    @Test
    fun truncatedEntryIsDamagedNotFatal() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        val root = Json.parseToJsonElement(storage.text).jsonObject
        val accounts = root["accounts"]!!.jsonArray.map { item ->
            val o = item.jsonObject
            if ((o["id"] as JsonPrimitive).content == a.id.value) JsonObject(o + ("sealed" to JsonPrimitive("AAAAAAAA"))) else o
        }
        storage.bytes = JsonObject(root + ("accounts" to JsonArray(accounts))).toString().toByteArray()
        val loaded = contents()
        assertEquals(listOf(b), loaded.accounts)
        assertEquals(listOf(a.id), loaded.damaged)
        // The damaged account can still be removed.
        assertEquals(VaultResult.Ok(Unit), vault.removeAccount(a.id))
        assertEquals(listOf(b), contents().accounts)
        assertEquals(emptyList<AccountId>(), contents().damaged)
    }

    @Test
    fun perAccountIsolationSwappedEntriesFail() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        val root = Json.parseToJsonElement(storage.text).jsonObject
        val arr = root["accounts"]!!.jsonArray
        val sealedA = arr[0].jsonObject["sealed"]!!
        val sealedB = arr[1].jsonObject["sealed"]!!
        val swapped = JsonArray(listOf(
            JsonObject(arr[0].jsonObject + ("sealed" to sealedB)),
            JsonObject(arr[1].jsonObject + ("sealed" to sealedA)),
        ))
        storage.bytes = JsonObject(root + ("accounts" to swapped)).toString().toByteArray()
        val loaded = contents()
        assertTrue("a key must never load under another account's ID", loaded.accounts.isEmpty())
        assertEquals(listOf(a.id, b.id), loaded.damaged)
    }

    @Test
    fun appLockFlagCannotBeFlippedInTheFile() {
        val a = vault.addAccount("Home", keyA).ok()
        vault.setAppLock(true).ok()
        assertTrue(contents().appLock)
        assertEquals(listOf(a), contents().accounts)
        storage.bytes = storage.text.replace("\"appLock\":true", "\"appLock\":false").toByteArray()
        val loaded = contents()
        assertTrue("turning app lock off in the file must not unlock the keys", loaded.accounts.isEmpty())
        assertEquals(listOf(a.id), loaded.damaged)
    }

    @Test
    fun appLockToggleKeepsData() {
        val a = vault.addAccount("Home", keyA).ok()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(a.id, p1, "Home profile"))).ok()
        vault.setAppLock(true).ok()
        vault.setAppLock(false).ok()
        val loaded = contents()
        assertFalse(loaded.appLock)
        assertEquals(listOf(a), loaded.accounts)
        assertEquals(listOf(ProfileIndexEntry(a.id, p1, "Home profile")), loaded.index)
    }

    @Test
    fun indexViewReadsOnlyTheIndexOfStoredAccounts() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(a.id, p1, "A1"))).ok()
        vault.writeIndex(b.id, listOf(ProfileIndexEntry(b.id, p2, "B1"))).ok()
        vault.setAppLock(true).ok()
        vault.removeAccount(a.id).ok()
        assertEquals(VaultResult.Ok(IndexView(true, listOf(ProfileIndexEntry(b.id, p2, "B1")))), vault.readIndex())
        vault.removeAccount(b.id).ok()
        assertEquals("Removing the last account wipes the index", VaultResult.Ok(IndexView(false, emptyList())), vault.readIndex())
    }

    @Test
    fun profileIndexPerAccount() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(a.id, p1, "A1"), ProfileIndexEntry(a.id, p2, "A2"))).ok()
        vault.writeIndex(b.id, listOf(ProfileIndexEntry(b.id, p1, "B1"))).ok()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(a.id, p2, "A2 renamed"))).ok()
        assertEquals(
            listOf(ProfileIndexEntry(b.id, p1, "B1"), ProfileIndexEntry(a.id, p2, "A2 renamed")),
            contents().index,
        )
        vault.removeAccount(b.id).ok()
        assertEquals(listOf(ProfileIndexEntry(a.id, p2, "A2 renamed")), contents().index)
    }

    @Test(expected = IllegalArgumentException::class)
    fun indexRowsMustBelongToTheAccount() {
        val a = vault.addAccount("Home", keyA).ok()
        val other = AccountId.generate()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(other, p1, "x")))
    }

    @Test
    fun removingTheLastAccountDeletesFileAndKey() {
        val a = vault.addAccount("Home", keyA).ok()
        assertEquals(VaultResult.Ok(Unit), vault.removeAccount(a.id))
        assertNull(storage.bytes)
        assertEquals(1, destroyed)
        assertEquals(VaultResult.Failed(VaultFailure.NotFound), vault.removeAccount(a.id))
    }

    @Test
    fun unknownAccounts() {
        val ghost = AccountId.generate()
        assertEquals(VaultResult.Failed(VaultFailure.NotFound), vault.rename(ghost, "x"))
        assertEquals(VaultResult.Failed(VaultFailure.NotFound), vault.writeIndex(ghost, emptyList()))
    }

    @Test
    fun shortSealedValueIsCorrupt() {
        try {
            cipher.open(ByteArray(5), ByteArray(0))
            error("should throw")
        } catch (e: VaultCryptoException) {
            assertEquals(VaultFailure.Corrupt, e.failure)
        }
    }
}
