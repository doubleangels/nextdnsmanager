package com.doubleangels.nextdnsmanagement.design.components

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle

/**
 * Copies [text]. When [sensitive] is true the system hides it from the copy
 * preview and the clipboard history (section 7.2). Android shows its own
 * confirmation, so no extra message is needed.
 */
fun Context.copyText(label: String, text: String, sensitive: Boolean) {
    val clip = ClipData.newPlainText(label, text)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
