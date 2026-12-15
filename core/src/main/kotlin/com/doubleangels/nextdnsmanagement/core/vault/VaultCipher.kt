package com.doubleangels.nextdnsmanagement.core.vault

import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Why the vault cannot be used. None of these ever falls back to plaintext storage. */
public enum class VaultFailure {
    /** The file is unreadable or an entry failed authentication. */
    Corrupt,

    /** The Keystore key was invalidated, for example when the screen lock was removed. */
    KeyInvalidated,

    /** The key needs an unlocked device and the device is locked. */
    DeviceLocked,

    /** No secure key storage on this device. The app runs in session-only mode. */
    Unavailable,

    NotFound,
}

public class VaultCryptoException(public val failure: VaultFailure, cause: Throwable? = null) : Exception(failure.name, cause)

/** Seals and opens vault entries. Output is `iv || ciphertext+tag`. */
public interface VaultCipher {
    public fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray
    public fun open(sealed: ByteArray, associatedData: ByteArray): ByteArray

    /** Deletes the key. Called when the last account is removed or on wipe. */
    public fun destroyKey()
}

/**
 * AES-256-GCM with a 128-bit tag. The cipher picks a fresh random IV for every
 * seal, which Android Keystore requires.
 *
 * @param key supplies the key, creating it if needed. On Android this is a Keystore key.
 * @param classify turns platform exceptions into a [VaultFailure].
 */
public class AesGcmVaultCipher(
    private val key: () -> SecretKey,
    private val onDestroy: () -> Unit = {},
    private val classify: (Throwable) -> VaultFailure? = { null },
) : VaultCipher {

    override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray = guard {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(associatedData)
        val iv = cipher.iv
        check(iv.size == IV_BYTES) { "Unexpected IV length ${iv.size}" }
        iv + cipher.doFinal(plaintext)
    }

    override fun open(sealed: ByteArray, associatedData: ByteArray): ByteArray = guard {
        if (sealed.size < IV_BYTES + TAG_BYTES) throw VaultCryptoException(VaultFailure.Corrupt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BYTES * 8, sealed, 0, IV_BYTES))
        cipher.updateAAD(associatedData)
        cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    override fun destroyKey(): Unit = onDestroy()

    private inline fun <T> guard(block: () -> T): T = try {
        block()
    } catch (e: VaultCryptoException) {
        throw e
    } catch (e: AEADBadTagException) {
        throw VaultCryptoException(classify(e) ?: VaultFailure.Corrupt, e)
    } catch (e: GeneralSecurityException) {
        throw VaultCryptoException(classify(e) ?: VaultFailure.Unavailable, e)
    } catch (e: IllegalStateException) {
        throw VaultCryptoException(classify(e) ?: VaultFailure.Unavailable, e)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
    }
}

/** Where the vault file lives. On Android, an `AtomicFile` in `noBackupFilesDir`. */
public interface VaultStorage {
    public fun read(): ByteArray?
    public fun write(bytes: ByteArray)
    public fun delete()
}
