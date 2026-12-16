package com.doubleangels.nextdnsmanagement.platform.locale

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import java.util.Locale

/** The app's language through the platform `LocaleManager` (API 33). The system keeps the choice. */
public class AppLocales(context: Context) {
    private val manager = context.getSystemService(LocaleManager::class.java)

    /** The chosen tag from [SUPPORTED], or null to follow the system. */
    public var current: String?
        get() {
            val chosen = manager.applicationLocales.takeIf { !it.isEmpty }?.get(0) ?: return null
            // "in" and "id" are the same language. Comparing parsed languages hides the alias.
            return SUPPORTED.firstOrNull { Locale.forLanguageTag(it).language == chosen.language }
        }
        set(value) {
            manager.applicationLocales = if (value == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(value)
        }

    public companion object {
        /** The languages the app ships, matching `locales_config.xml` and `localeFilters`. */
        public val SUPPORTED: List<String> =
            listOf("en", "de", "es", "fi", "fr", "in", "it", "ja", "nl", "pl", "pt", "sv", "tr", "zh")

        /** The language's own name, such as "Deutsch", for the picker. */
        public fun displayName(tag: String): String {
            val locale = Locale.forLanguageTag(tag)
            return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
        }
    }
}
