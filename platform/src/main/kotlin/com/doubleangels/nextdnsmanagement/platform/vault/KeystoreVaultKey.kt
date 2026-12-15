package com.doubleangels.nextdnsmanagement.platform.vault

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.security.keystore.UserNotAuthenticatedException
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * The vault's AES-256-GCM key in Android Keystore. StrongBox is used when the
 * device has it. The key never leaves secure hardware.
 *
 * When the device has a secure lock screen, the key also requires an unlocked
 * device, so a stolen locked phone cannot decrypt the vault. Without a lock
 * screen that requirement would make the key unusable, so it is left off.
 */
public class KeystoreVaultKey(context: Context, private val alias: String = DEFAULT_ALIAS) {

    private val appContext = context.applicationContext

    public fun getOrCreate(): SecretKey = synchronized(LOCK) {
        val store = keyStore()
        (store.getKey(alias, null) as? SecretKey) ?: generate()
    }

    public fun delete() {
        synchronized(LOCK) {
            val store = keyStore()
            if (store.containsAlias(alias)) store.deleteEntry(alias)
        }
    }

    private fun generate(): SecretKey {
        val strongBox = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        return try {
            generate(strongBox)
        } catch (_: StrongBoxUnavailableException) {
            generate(strongBox = false)
        }
    }

    private fun generate(strongBox: Boolean): SecretKey {
        val secureLock = appContext.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUnlockedDeviceRequired(secureLock)
            .setIsStrongBoxBacked(strongBox)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    public companion object {
        public const val DEFAULT_ALIAS: String = "nextdnsmanager_vault_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private val LOCK = Any()

        /** Maps Keystore exceptions to vault failures. */
        public fun classify(error: Throwable): VaultFailure? = when (error) {
            is KeyPermanentlyInvalidatedException -> VaultFailure.KeyInvalidated
            is UserNotAuthenticatedException -> VaultFailure.DeviceLocked
            else -> null
        }
    }
}
