package com.flixvora

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.flixvora.data.preferences.PreferencesManager
import com.flixvora.notify.FlixNotifier
import com.flixvora.notify.NotificationSyncWorker

class FlixvoraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        FlixNotifier.ensureChannel(this)
        NotificationSyncWorker.schedule(this)
        applySavedLanguage()
    }

    /** Re-applies the language picked in Settings; no-op when it already matches. */
    private fun applySavedLanguage() {
        val tag = runCatching { PreferencesManager(this).appLanguage }.getOrDefault("")
        if (tag.isBlank()) return
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current == tag) return
        runCatching { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
    }
}
