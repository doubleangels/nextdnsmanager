package com.doubleangels.nextdnsmanagement.platform.vault

import android.content.Context
import com.doubleangels.nextdnsmanagement.core.vault.AesGcmVaultCipher
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import java.io.File

/** Builds the app's vault: Keystore key, file in `noBackupFilesDir`. */
public object Vaults {
    public const val FILE_NAME: String = "vault.json"

    public fun create(
        context: Context,
        file: File = File(context.noBackupFilesDir, FILE_NAME),
        key: KeystoreVaultKey = KeystoreVaultKey(context),
    ): Vault = Vault(
        storage = AtomicFileVaultStorage(file),
        cipher = AesGcmVaultCipher(key = key::getOrCreate, onDestroy = key::delete, classify = KeystoreVaultKey::classify),
    )
}
