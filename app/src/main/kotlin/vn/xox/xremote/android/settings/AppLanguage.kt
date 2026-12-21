package vn.xox.xremote.android.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** The interface language picked in Settings. SYSTEM follows the device language. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""), VIETNAMESE("vi"), ENGLISH("en");

    /** Applies the choice app-wide; AppCompat recreates the activity and remembers the choice. */
    fun apply() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    companion object {
        fun current(): AppLanguage {
            val locales = AppCompatDelegate.getApplicationLocales()
            if (locales.isEmpty) return SYSTEM
            val language = locales[0]?.language
            return entries.firstOrNull { it != SYSTEM && it.tag == language } ?: SYSTEM
        }
    }
}
