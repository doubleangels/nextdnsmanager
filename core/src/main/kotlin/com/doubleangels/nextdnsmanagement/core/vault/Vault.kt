package com.doubleangels.nextdnsmanagement.core.vault

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.util.Base64

/** An account as stored in the vault. Its label and key are both encrypted. */
public data class StoredAccount(val id: AccountId, val label: String, val apiKey: ApiKey)

/** One row of the profile index the widget and shortcuts read while the app is closed. */
public data class ProfileIndexEntry(val account: AccountId, val profile: ProfileId, val name: String)

public data class VaultContents(
    val appLock: Boolean,
    val accounts: List<StoredAccount>,
    val index: List<ProfileIndexEntry>,
    /** Accounts whose entry failed authentication. They stay in the file until removed. */
    val damaged: List<AccountId>,
)

/** What the widget may read: the profile index of stored accounts, and whether app lock is on. */
public data class IndexView(val appLock: Boolean, val index: List<ProfileIndexEntry>)

public sealed interface VaultResult<out T> {
    public data class Ok<out T>(val value: T) : VaultResult<T>
    public data class Failed(val failure: VaultFailure) : VaultResult<Nothing>
}

/**
 * The encrypted store for API keys, account labels and the profile index.
 *
 * File format, version 1, as JSON:
 * ```
 * {"version":1, "appLock":false,
 *  "accounts":[{"id":"<account id>", "sealed":"<base64 iv||ciphertext>"}],
 *  "index":"<base64 iv||ciphertext>" or null}
 * ```
 * Each sealed value binds its account ID and the app lock flag as associated
 * data. Moving an entry to another account, or flipping `appLock` in the file,
 * makes it fail authentication instead of loading.
 *
 * There is no plaintext path. If the cipher fails, the caller gets a
 * [VaultFailure] and runs in session-only mode.
 */
public class Vault(private val storage: VaultStorage, private val cipher: VaultCipher) {

    private val lock = Any()

    public fun load(): VaultResult<VaultContents> = locked { doc ->
        val accounts = mutableListOf<StoredAccount>()
        val damaged = mutableListOf<AccountId>()
        for (entry in doc.accounts) {
            when (val opened = openAccount(entry, doc.appLock)) {
                null -> damaged += entry.id
                else -> accounts += opened
            }
        }
        val index = doc.index?.let { openIndex(it, doc.appLock) } ?: emptyList()
        VaultResult.Ok(VaultContents(doc.appLock, accounts, index.filter { e -> accounts.any { it.id == e.account } }, damaged))
    }

    /**
     * Only the profile index and the app lock flag, for the widget, which runs
     * while the app is closed. No API key is decrypted.
     */
    public fun readIndex(): VaultResult<IndexView> = locked { doc ->
        val ids = doc.accounts.map { it.id }.toSet()
        val index = doc.index?.let { openIndex(it, doc.appLock) } ?: emptyList()
        VaultResult.Ok(IndexView(doc.appLock, index.filter { it.account in ids }))
    }

    public fun addAccount(label: String, apiKey: ApiKey, id: AccountId = AccountId.generate()): VaultResult<StoredAccount> =
        mutate { doc ->
            val account = StoredAccount(id, label, apiKey)
            doc.copy(accounts = doc.accounts + RawAccount(id, sealAccount(account, doc.appLock))) to account
        }

    public fun rename(id: AccountId, label: String): VaultResult<StoredAccount> = update(id) { it.copy(label = label) }

    /** Replaces the key in place, so rotating a key keeps the account, its label and its shortcuts. */
    public fun replaceKey(id: AccountId, apiKey: ApiKey): VaultResult<StoredAccount> = update(id) { it.copy(apiKey = apiKey) }

    /** Removes the account and its index rows. Removing the last account deletes the file and the key. */
    public fun removeAccount(id: AccountId): VaultResult<Unit> = synchronized(lock) {
        val doc = when (val r = readDoc()) {
            is VaultResult.Failed -> return r
            is VaultResult.Ok -> r.value
        }
        if (doc.accounts.none { it.id == id }) return VaultResult.Failed(VaultFailure.NotFound)
        val remaining = doc.accounts.filter { it.id != id }
        if (remaining.isEmpty()) return wipe()
        guarded {
            val index = doc.index?.let { openIndex(it, doc.appLock) }?.filter { it.account != id }
            writeDoc(doc.copy(accounts = remaining, index = index?.let { sealIndex(it, doc.appLock) }))
            VaultResult.Ok(Unit)
        }
    }

    /** Turns app lock on or off. Every entry is sealed again, because the flag is bound into each one. */
    public fun setAppLock(enabled: Boolean): VaultResult<Unit> = mutate { doc ->
        if (doc.appLock == enabled) return@mutate doc to Unit
        val accounts = doc.accounts.map { raw ->
            val opened = openAccount(raw, doc.appLock) ?: throw VaultCryptoException(VaultFailure.Corrupt)
            RawAccount(raw.id, sealAccount(opened, enabled))
        }
        val index = doc.index?.let { openIndex(it, doc.appLock) ?: throw VaultCryptoException(VaultFailure.Corrupt) }
        doc.copy(appLock = enabled, accounts = accounts, index = index?.let { sealIndex(it, enabled) }) to Unit
    }

    /** Replaces one account's rows in the profile index. */
    public fun writeIndex(account: AccountId, entries: List<ProfileIndexEntry>): VaultResult<Unit> = mutate { doc ->
        if (doc.accounts.none { it.id == account }) throw VaultCryptoException(VaultFailure.NotFound)
        require(entries.all { it.account == account }) { "Index rows must belong to $account" }
        val current = doc.index?.let { openIndex(it, doc.appLock) } ?: emptyList()
        val next = current.filter { it.account != account } + entries
        doc.copy(index = sealIndex(next, doc.appLock)) to Unit
    }

    /** Deletes everything: the file and the key. The recovery path, never a bypass. */
    public fun wipe(): VaultResult<Unit> = synchronized(lock) {
        storage.delete()
        runCatching { cipher.destroyKey() }
        VaultResult.Ok(Unit)
    }

    // ---- Internals ----

    private data class RawAccount(val id: AccountId, val sealed: ByteArray) {
        override fun equals(other: Any?): Boolean = other is RawAccount && other.id == id && other.sealed.contentEquals(sealed)
        override fun hashCode(): Int = id.hashCode() * 31 + sealed.contentHashCode()
    }

    private data class Doc(val appLock: Boolean, val accounts: List<RawAccount>, val index: ByteArray?) {
        override fun equals(other: Any?): Boolean =
            other is Doc && other.appLock == appLock && other.accounts == accounts && sameIndex(other.index)

        private fun sameIndex(other: ByteArray?): Boolean =
            if (index == null || other == null) index == null && other == null else index.contentEquals(other)
        override fun hashCode(): Int = (appLock.hashCode() * 31 + accounts.hashCode()) * 31 + (index?.contentHashCode() ?: 0)
    }

    private fun update(id: AccountId, change: (StoredAccount) -> StoredAccount): VaultResult<StoredAccount> = mutate { doc ->
        val raw = doc.accounts.firstOrNull { it.id == id } ?: throw VaultCryptoException(VaultFailure.NotFound)
        val opened = openAccount(raw, doc.appLock) ?: throw VaultCryptoException(VaultFailure.Corrupt)
        val changed = change(opened)
        val sealed = RawAccount(id, sealAccount(changed, doc.appLock))
        doc.copy(accounts = doc.accounts.map { if (it.id == id) sealed else it }) to changed
    }

    private fun <T> locked(block: (Doc) -> VaultResult<T>): VaultResult<T> = synchronized(lock) {
        when (val r = readDoc()) {
            is VaultResult.Failed -> r
            is VaultResult.Ok -> guarded { block(r.value) }
        }
    }

    private fun <T> mutate(block: (Doc) -> Pair<Doc, T>): VaultResult<T> = locked { doc ->
        val (next, value) = block(doc)
        if (next != doc) writeDoc(next)
        VaultResult.Ok(value)
    }

    private inline fun <T> guarded(block: () -> VaultResult<T>): VaultResult<T> = try {
        block()
    } catch (e: VaultCryptoException) {
        VaultResult.Failed(e.failure)
    }

    private fun readDoc(): VaultResult<Doc> {
        val bytes = storage.read() ?: return VaultResult.Ok(Doc(appLock = false, accounts = emptyList(), index = null))
        return try {
            val root = Json.parseToJsonElement(bytes.toString(Charsets.UTF_8)) as? JsonObject
                ?: return VaultResult.Failed(VaultFailure.Corrupt)
            if ((root["version"] as? JsonPrimitive)?.intOrNull != VERSION) return VaultResult.Failed(VaultFailure.Corrupt)
            val appLock = (root["appLock"] as? JsonPrimitive)?.booleanOrNull ?: return VaultResult.Failed(VaultFailure.Corrupt)
            val accounts = (root["accounts"] as? JsonArray ?: return VaultResult.Failed(VaultFailure.Corrupt)).map { item ->
                val obj = item as? JsonObject ?: return VaultResult.Failed(VaultFailure.Corrupt)
                val id = (obj["id"] as? JsonPrimitive)?.content?.let(AccountId::parse) as? Validation.Valid
                    ?: return VaultResult.Failed(VaultFailure.Corrupt)
                RawAccount(id.value, decode(obj["sealed"]) ?: return VaultResult.Failed(VaultFailure.Corrupt))
            }
            if (accounts.map { it.id }.toSet().size != accounts.size) return VaultResult.Failed(VaultFailure.Corrupt)
            val index = root["index"]?.let { if (it is JsonPrimitive && it.isString) decode(it) else null }
            VaultResult.Ok(Doc(appLock, accounts, index))
        } catch (_: SerializationException) {
            VaultResult.Failed(VaultFailure.Corrupt)
        } catch (_: IllegalArgumentException) {
            VaultResult.Failed(VaultFailure.Corrupt)
        }
    }

    private fun writeDoc(doc: Doc) {
        val json = buildJsonObject {
            put("version", VERSION)
            put("appLock", doc.appLock)
            put("accounts", buildJsonArray {
                for (a in doc.accounts) add(buildJsonObject {
                    put("id", a.id.value)
                    put("sealed", encode(a.sealed))
                })
            })
            if (doc.index != null) put("index", encode(doc.index)) else put("index", null as String?)
        }
        storage.write(json.toString().toByteArray(Charsets.UTF_8))
    }

    private fun sealAccount(account: StoredAccount, appLock: Boolean): ByteArray {
        val plain = buildJsonObject {
            put("label", account.label)
            put("apiKey", account.apiKey.reveal())
        }.toString().toByteArray(Charsets.UTF_8)
        return cipher.seal(plain, accountAad(account.id, appLock))
    }

    /** Returns null when the entry fails authentication or does not parse. Other failures propagate. */
    private fun openAccount(raw: RawAccount, appLock: Boolean): StoredAccount? {
        val plain = try {
            cipher.open(raw.sealed, accountAad(raw.id, appLock))
        } catch (e: VaultCryptoException) {
            if (e.failure == VaultFailure.Corrupt) return null else throw e
        }
        val obj = runCatching { Json.parseToJsonElement(plain.toString(Charsets.UTF_8)) as? JsonObject }.getOrNull() ?: return null
        val label = (obj["label"] as? JsonPrimitive)?.content ?: return null
        val key = (obj["apiKey"] as? JsonPrimitive)?.content?.let(ApiKey::parse) as? Validation.Valid ?: return null
        return StoredAccount(raw.id, label, key.value)
    }

    private fun sealIndex(entries: List<ProfileIndexEntry>, appLock: Boolean): ByteArray {
        val plain = buildJsonArray {
            for (e in entries) add(buildJsonObject {
                put("account", e.account.value)
                put("profile", e.profile.value)
                put("name", e.name)
            })
        }.toString().toByteArray(Charsets.UTF_8)
        return cipher.seal(plain, indexAad(appLock))
    }

    /** A damaged index is dropped, not fatal: the app rebuilds it on the next profile load. */
    private fun openIndex(sealed: ByteArray, appLock: Boolean): List<ProfileIndexEntry>? {
        val plain = try {
            cipher.open(sealed, indexAad(appLock))
        } catch (e: VaultCryptoException) {
            if (e.failure == VaultFailure.Corrupt) return null else throw e
        }
        val array = runCatching { Json.parseToJsonElement(plain.toString(Charsets.UTF_8)) as? JsonArray }.getOrNull() ?: return null
        return array.mapNotNull { item ->
            val o = item as? JsonObject ?: return@mapNotNull null
            val account = (o["account"] as? JsonPrimitive)?.content?.let(AccountId::parse) as? Validation.Valid ?: return@mapNotNull null
            val profile = (o["profile"] as? JsonPrimitive)?.content?.let(ProfileId::parse) as? Validation.Valid ?: return@mapNotNull null
            val name = (o["name"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            ProfileIndexEntry(account.value, profile.value, name)
        }
    }

    private fun accountAad(id: AccountId, appLock: Boolean): ByteArray = "$AAD_PREFIX/account/${id.value}/lock=$appLock".toByteArray()

    private fun indexAad(appLock: Boolean): ByteArray = "$AAD_PREFIX/index/lock=$appLock".toByteArray()

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun decode(element: JsonElement?): ByteArray? {
        val text = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        return Base64.getDecoder().decode(text)
    }

    private companion object {
        const val VERSION = 1
        const val AAD_PREFIX = "nextdnsmanager/vault/v1"
    }
}
