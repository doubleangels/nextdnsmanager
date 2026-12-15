package com.doubleangels.nextdnsmanagement.platform.vault

import android.util.AtomicFile
import com.doubleangels.nextdnsmanagement.core.vault.VaultStorage
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Stores the vault in `noBackupFilesDir`, so it is never part of a cloud backup
 * or device transfer. Writes are atomic: a crash mid-write leaves the old file.
 */
public class AtomicFileVaultStorage(file: File) : VaultStorage {

    private val atomic = AtomicFile(file)

    override fun read(): ByteArray? = try {
        atomic.readFully()
    } catch (_: FileNotFoundException) {
        null
    }

    override fun write(bytes: ByteArray) {
        val stream = atomic.startWrite()
        try {
            stream.write(bytes)
            atomic.finishWrite(stream)
        } catch (e: IOException) {
            atomic.failWrite(stream)
            throw e
        }
    }

    override fun delete() {
        atomic.delete()
    }
}
