package com.doubleangels.nextdnsmanagement.platform.vault

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.ProfileIndexEntry
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore

/** Runs against the real Android Keystore and a real file. */
@RunWith(AndroidJUnit4::class)
class KeystoreVaultTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val alias = "test_vault_${System.nanoTime()}"
    private lateinit var file: File
    private lateinit var key: KeystoreVaultKey
    private lateinit var vault: Vault

    private val keyA = ApiKey.parse("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").valueOrNull()!!
    private val keyB = ApiKey.parse("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb").valueOrNull()!!

    private fun <T> VaultResult<T>.ok(): T = (this as? VaultResult.Ok)?.value ?: error("Expected Ok but was $this")

    @Before
    fun setUp() {
        file = File(context.noBackupFilesDir, "$alias.json")
        key = KeystoreVaultKey(context, alias)
        vault = Vaults.create(context, file, key)
    }

    @After
    fun tearDown() {
        file.delete()
        key.delete()
    }

    private fun keystoreHasAlias() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(alias)

    @Test
    fun roundTripAcrossInstances() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        vault.writeIndex(a.id, listOf(ProfileIndexEntry(a.id, ProfileId.parse("abc123").valueOrNull()!!, "Kids"))).ok()
        val reloaded = Vaults.create(context, file, KeystoreVaultKey(context, alias)).load().ok()
        assertEquals(listOf(a, b), reloaded.accounts)
        assertEquals(1, reloaded.index.size)
        assertTrue(keystoreHasAlias())
    }

    @Test
    fun fileLivesOutsideBackupsAndHoldsNoPlaintext() {
        val default = File(context.noBackupFilesDir, Vaults.FILE_NAME)
        assertTrue(default.path.contains("no_backup"))
        vault.addAccount("Secret label", keyA).ok()
        val text = file.readText()
        assertFalse(text.contains(keyA.reveal()))
        assertFalse(text.contains("Secret label"))
    }

    @Test
    fun corruptFileIsReportedNotReset() {
        vault.addAccount("Home", keyA).ok()
        file.writeText("{garbage")
        assertEquals(VaultResult.Failed(VaultFailure.Corrupt), vault.load())
        assertEquals("the file is left for the user to decide", "{garbage", file.readText())
    }

    @Test
    fun lostKeystoreKeyNeverYieldsData() {
        // Stands in for an invalidated key: the entry was sealed with a key that no longer exists.
        val a = vault.addAccount("Home", keyA).ok()
        key.delete()
        val loaded = vault.load().ok()
        assertTrue(loaded.accounts.isEmpty())
        assertEquals(listOf(a.id), loaded.damaged)
    }

    @Test
    fun swappedEntriesFailAuthentication() {
        val a = vault.addAccount("Home", keyA).ok()
        val b = vault.addAccount("Work", keyB).ok()
        val text = file.readText()
        val sealed = Regex("\"sealed\":\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList()
        val swapped = text.replace(sealed[0], "#A#").replace(sealed[1], sealed[0]).replace("#A#", sealed[1])
        file.writeText(swapped)
        val loaded = vault.load().ok()
        assertTrue(loaded.accounts.isEmpty())
        assertEquals(listOf(a.id, b.id), loaded.damaged)
    }

    @Test
    fun removingLastAccountDeletesFileAndKeystoreKey() {
        val a = vault.addAccount("Home", keyA).ok()
        assertTrue(keystoreHasAlias())
        vault.removeAccount(a.id).ok()
        assertFalse(file.exists())
        assertFalse(keystoreHasAlias())
        assertNull(AtomicFileVaultStorage(file).read())
    }
}
