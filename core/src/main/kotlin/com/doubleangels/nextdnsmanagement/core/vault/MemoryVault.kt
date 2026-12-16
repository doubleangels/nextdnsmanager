package com.doubleangels.nextdnsmanagement.core.vault

import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * A vault that never touches disk, for session-only mode on a device whose
 * secure storage does not work. Keys live in this process only and are gone
 * when it ends. The entries are still sealed with a random in-memory key, so the
 * same code paths run and nothing is ever stored as plaintext bytes.
 */
public object MemoryVault {
    public fun create(): Vault {
        var key: SecretKey? = null
        val storage = object : VaultStorage {
            private var bytes: ByteArray? = null
            override fun read(): ByteArray? = bytes?.copyOf()
            override fun write(bytes: ByteArray) {
                this.bytes = bytes.copyOf()
            }

            override fun delete() {
                bytes = null
            }
        }
        val cipher = AesGcmVaultCipher(
            key = { key ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { key = it } },
            onDestroy = { key = null },
        )
        return Vault(storage, cipher)
    }
}
