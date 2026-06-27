package com.xiaoyi.mhp3qst.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Per-app locale management.
 *
 * Supported languages: zh-CN, en, ja. The default follows the system locale;
 * if the system locale is none of the three supported, zh-CN is used.
 *
 * Persistence on API < 33 is handled by AppCompat via the
 * AppLocalesMetadataHolderService (autoStoreLocales=true) declared in the
 * manifest, so this helper only needs to map UI selection <-> API calls.
 */
object LocaleHelper {

    /** Supported language tags (BCP 47). */
    val SUPPORTED_TAGS = listOf("zh-CN", "en", "ja")

    /** Sentinel value meaning "follow the system locale". */
    const val SYSTEM_DEFAULT = "system"

    /**
     * The best-matching system locale tag from [SUPPORTED_TAGS], falling back
     * to "zh-CN" when the system locale is not one of the supported languages.
     */
    fun systemDefaultTag(): String {
        val systemLocales = LocaleListCompat.getAdjustedDefault()
        for (i in 0 until systemLocales.size()) {
            val locale = systemLocales.get(i) ?: continue
            val tag = locale.toLanguageTag()
            if (tag in SUPPORTED_TAGS) return tag
            val lang = locale.language
            val match = SUPPORTED_TAGS.firstOrNull { it.startsWith(lang) }
            if (match != null) return match
        }
        return "zh-CN"
    }

    /**
     * Returns the currently applied app locale tag, or [SYSTEM_DEFAULT] if
     * the app is following the system locale (empty locale list).
     */
    fun currentTag(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) SYSTEM_DEFAULT else locales.get(0)?.toLanguageTag() ?: SYSTEM_DEFAULT
    }

    /**
     * Apply a language selection. Pass [SYSTEM_DEFAULT] to reset to system.
     * The Activity will be recreated automatically by AppCompat.
     */
    fun applyLanguage(tag: String) {
        val locales = if (tag == SYSTEM_DEFAULT) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    /**
     * On first launch (no persisted locale), ensure the app starts with the
     * system-default locale applied so resource resolution matches our
     * fallback rule (zh-CN if system is unsupported).
     *
     * Called once from Mhp3App.onCreate.
     */
    fun ensureInitialLocale(@Suppress("UNUSED_PARAMETER") context: Context) {
        val current = AppCompatDelegate.getApplicationLocales()
        if (current.isEmpty) {
            val tag = systemDefaultTag()
            // If the system locale is one we support and not zh-CN, apply it
            // explicitly. Otherwise leave empty so the default values/ (zh-CN)
            // resources are used as the fallback.
            if (tag != "zh-CN") {
                applyLanguage(tag)
            }
        }
    }
}
