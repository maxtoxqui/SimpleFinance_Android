package com.simpleopen.finance.simpleopen.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

enum class AppLanguage(val languageTag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    SPANISH("es"),
    ;

    companion object {
        fun fromLanguageTag(tag: String?): AppLanguage {
            val normalized = tag.orEmpty().lowercase()
            return when {
                normalized.startsWith("es") -> SPANISH
                normalized.startsWith("en") -> ENGLISH
                else -> SYSTEM
            }
        }
    }
}

object LocaleManager {
    fun applyLanguage(language: AppLanguage) {
        applyLanguageTag(language.languageTag)
    }

    fun applyLanguageTag(languageTag: String) {
        val locales = if (languageTag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun getCurrentLanguage(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        val firstTag = if (!locales.isEmpty) locales[0]?.toLanguageTag() else null
        return AppLanguage.fromLanguageTag(firstTag)
    }
}
