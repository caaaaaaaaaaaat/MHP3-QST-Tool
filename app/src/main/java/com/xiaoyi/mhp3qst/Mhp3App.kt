package com.xiaoyi.mhp3qst

import android.app.Application
import com.xiaoyi.mhp3qst.util.LocaleHelper

/**
 * Application entry point.
 *
 * Locale persistence is handled automatically by AppCompat via the
 * AppLocalesMetadataHolderService (autoStoreLocales=true) declared in the
 * manifest. On first launch we apply the system-default locale so resource
 * resolution matches our fallback rule (zh-CN when system is unsupported).
 */
class Mhp3App : Application() {
    override fun onCreate() {
        super.onCreate()
        LocaleHelper.ensureInitialLocale(this)
    }
}
