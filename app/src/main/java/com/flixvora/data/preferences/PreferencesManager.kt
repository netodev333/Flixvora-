package com.flixvora.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.flixvora.core.sfx.HapticStrength
import com.flixvora.core.sfx.SfxGroup
import com.flixvora.core.sfx.SfxSettings

class PreferencesManager(context: Context) {
    val context: Context = context.applicationContext
    private val prefs: SharedPreferences = context.getSharedPreferences("flixvora_prefs", Context.MODE_PRIVATE)

    /** Per-install identifier; never a shared hard-coded fingerprint. */
    val deviceId: String
        get() = prefs.getString("device_id", null)?.takeIf { it.isNotBlank() }
            ?: java.util.UUID.randomUUID().toString().replace("-", "").also {
                prefs.edit().putString("device_id", it).apply()
            }

    companion object {
        const val PROVIDER_MOVIEBOX = "moviebox"
        const val PROVIDER_ANIFAM = "anifam"
        const val KEY_ACTIVE_PROVIDER = "active_provider"
        const val KEY_SP_CODE = "sp_code"
        const val KEY_LOCAL_ISO = "custom_local_iso"
        const val KEY_LOCAL_COUNTRY = "custom_local_country"
        const val KEY_COUNTRY_CODE = "custom_country_code"
        const val KEY_TV_COUNTRY_ISO = "tv_country_iso"
        const val KEY_TV_PAGE_LIMIT = "tv_channel_page_limit"
        const val KEY_IS_DEVELOPER = "is_developer"
        const val KEY_MOCK_HOST = "mock_host_key"
        const val KEY_SESSION_ID_COOKIE = "session_id_cookie"
        const val KEY_SESSION_ID_COOKIE_ENCRYPTED = "session_id_cookie_encrypted"
        const val KEY_ANIFAM_AUTH_TOKEN = "anifam_auth_token"
        const val KEY_ANIFAM_USER_INFO = "anifam_user_info"
        const val KEY_LAST_UPDATE_DISMISSED = "last_update_dismissed_timestamp"
        const val KEY_ADULT_CONTENT = "adult_content_enabled"
        const val KEY_SUBTITLE_LANGUAGE = "subtitle_language"
        const val KEY_PARENTAL_PIN_HASH = "parental_pin_hash"
        const val KEY_AUTOPLAY_NEXT = "autoplay_next"
        const val KEY_DATA_SAVER = "data_saver"
        const val KEY_SUBTITLE_SIZE = "subtitle_size_sp"
        const val KEY_ACCENT_THEME = "accent_theme_id"
    private const val KEY_OLED_BLACK = "oled_black"
        const val KEY_LAST_PROFILE = "last_profile"
        const val KEY_PROFILE_UNLOCKS = "profile_unlocks"
        const val KEY_RECENT_SEARCHES = "recent_searches"
        const val KEY_TV_STREAMS = "tv_stream_urls"
        const val KEY_API_HOST = "api_host_override"
        const val KEY_RESTRICTED_IDS = "restricted_title_ids"
        const val KEY_MEDIA_HOST = "media_host_override"
        const val KEY_STORAGE_WIFI_ONLY = "storage_wifi_only"
        const val KEY_STORAGE_AUTO_DELETE = "storage_auto_delete"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_LAST_NOTIFIED_MESSAGE = "last_notified_message"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_INTRO_SEEN = "intro_seen"
        const val KEY_SFX_SOUND = "sfx_sound_enabled"
        const val KEY_SFX_VOLUME = "sfx_volume"
        const val KEY_SFX_RESPECT_SILENT = "sfx_respect_silent"
        const val KEY_SFX_HAPTICS = "sfx_haptics_enabled"
        const val KEY_SFX_HAPTIC_STRENGTH = "sfx_haptic_strength"
        const val KEY_SFX_MUTED_GROUPS = "sfx_muted_groups"
        const val KEY_PLAYER_GRADIENT = "player_gradient"
        const val KEY_PLAYER_STAGE_MODE = "player_stage_mode"
        const val KEY_BAR_GRADIENT = "bar_gradient"
        /** Version the user chose "Later" for, so the full-screen prompt waits for the next one. */
        const val KEY_SKIPPED_UPDATE = "skipped_update_version"
    }

    // Both catalogues are merged into one feed, so there is no provider to
    // choose between any more. The setter stays so existing callers compile,
    // but the stored value is ignored: a user who last picked AniFam must not
    // be stuck on that catalogue with no switch left to get back.
    var activeProvider: String
        get() = PROVIDER_MOVIEBOX
        set(value) = prefs.edit().putString(KEY_ACTIVE_PROVIDER, PROVIDER_MOVIEBOX).apply()

    /**
     * Always false: there is one merged catalogue, so nothing may be routed by
     * provider. Per-subject routing uses the `anifam_` id prefix instead
     * (`MovieRepository.isAniFamSubject`), which is the single source of truth.
     */
    val isAniFam: Boolean
        get() = false

    fun getActiveCategories(provider: String = activeProvider): String? {
        val key = "active_categories_$provider"
        return prefs.getString(key, null) ?: if (provider == PROVIDER_MOVIEBOX) prefs.getString("active_categories", null) else null
    }

    fun setActiveCategories(categories: String?, provider: String = activeProvider) {
        val key = "active_categories_$provider"
        prefs.edit().putString(key, categories).apply()
        if (provider == PROVIDER_MOVIEBOX) {
            prefs.edit().putString("active_categories", categories).apply()
        }
    }

    var anifamAuthToken: String?
        get() = prefs.getString(KEY_ANIFAM_AUTH_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_ANIFAM_AUTH_TOKEN, value).apply()

    var anifamUserInfoJson: String?
        get() = prefs.getString(KEY_ANIFAM_USER_INFO, null)
        set(value) = prefs.edit().putString(KEY_ANIFAM_USER_INFO, value).apply()

    var spCode: String
        get() = prefs.getString(KEY_SP_CODE, "40401") ?: "40401"
        set(value) = prefs.edit().putString(KEY_SP_CODE, value).apply()

    var localIso: String
        get() = prefs.getString(KEY_LOCAL_ISO, "in") ?: "in"
        set(value) = prefs.edit().putString(KEY_LOCAL_ISO, value).apply()

    var localCountry: String
        get() = prefs.getString(KEY_LOCAL_COUNTRY, "India") ?: "India"
        set(value) = prefs.edit().putString(KEY_LOCAL_COUNTRY, value).apply()
        

    var countryCode: String
        get() = prefs.getString(KEY_COUNTRY_CODE, "91") ?: "91"
        set(value) = prefs.edit().putString(KEY_COUNTRY_CODE, value).apply()

    var tvCountryIso: String
        get() = prefs.getString(KEY_TV_COUNTRY_ISO, "IN") ?: "IN"
        set(value) = prefs.edit().putString(KEY_TV_COUNTRY_ISO, value).apply()

    /**
     * How many result pages of live channels to pull per country. The provider
     * paginates at ~30 channels per page; the old hardcoded 6 cut the lineup off
     * at roughly 180 channels and skipped real ones further down the list.
     */
    var tvChannelPageLimit: Int
        get() = prefs.getInt(KEY_TV_PAGE_LIMIT, 12).coerceIn(1, 100)
        set(value) = prefs.edit().putInt(KEY_TV_PAGE_LIMIT, value.coerceIn(1, 100)).apply()

    var isDeveloper: Boolean
        get() = prefs.getBoolean(KEY_IS_DEVELOPER, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_DEVELOPER, value).apply()

    var mockHost: String
        get() {
            val saved = prefs.getString(KEY_MOCK_HOST, "http://127.0.0.1:3000") ?: "http://127.0.0.1:3000"
            return if (saved.contains("asia-southeast1.run.app") || saved.contains("ais-dev-") || saved.isEmpty()) {
                "http://127.0.0.1:3000"
            } else {
                saved
            }
        }
        set(value) = prefs.edit().putString(KEY_MOCK_HOST, value).apply()

    var sessionIdCookie: String
        get() {
            val encrypted = prefs.getString(KEY_SESSION_ID_COOKIE_ENCRYPTED, null)
            if (!encrypted.isNullOrEmpty()) {
                return com.flixvora.core.SecureStore.decrypt(encrypted).orEmpty()
            }
            // Migrate a cookie written by an older build, then drop the plaintext copy.
            val legacy = prefs.getString(KEY_SESSION_ID_COOKIE, "") ?: ""
            if (legacy.isNotEmpty()) {
                val upgraded = com.flixvora.core.SecureStore.encrypt(legacy)
                if (upgraded != null) {
                    prefs.edit()
                        .putString(KEY_SESSION_ID_COOKIE_ENCRYPTED, upgraded)
                        .remove(KEY_SESSION_ID_COOKIE)
                        .apply()
                }
            }
            return legacy
        }
        set(value) {
            val encrypted = if (value.isEmpty()) null else com.flixvora.core.SecureStore.encrypt(value)
            prefs.edit().apply {
                if (encrypted != null) putString(KEY_SESSION_ID_COOKIE_ENCRYPTED, encrypted)
                else remove(KEY_SESSION_ID_COOKIE_ENCRYPTED)
                // A plaintext copy must never survive a write.
                remove(KEY_SESSION_ID_COOKIE)
            }.apply()
        }

    var lastUpdateDismissedMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_DISMISSED, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_DISMISSED, value).apply()

    /**
     * Adult (18+) catalogue visibility. Off by default: a user who never asked
     * for it must never be shown adult rows. When on, adult rows are interleaved
     * into the normal feed by the repository rather than shown as a section.
     */
    var adultContentEnabled: Boolean
        get() = prefs.getBoolean(KEY_ADULT_CONTENT, false)
        set(value) = prefs.edit().putBoolean(KEY_ADULT_CONTENT, value).apply()

    var subtitleLanguage: String
        get() = prefs.getString(KEY_SUBTITLE_LANGUAGE, "English") ?: "English"
        set(value) = prefs.edit().putString(KEY_SUBTITLE_LANGUAGE, value).apply()

    var defaultStreamQuality: String
        get() = prefs.getString("default_stream_quality", "1080p") ?: "1080p"
        set(value) = prefs.edit().putString("default_stream_quality", value).apply()

    var defaultDownloadQuality: String
        get() = prefs.getString("default_download_quality", "Highest") ?: "Highest"
        set(value) = prefs.edit().putString("default_download_quality", value).apply()

    var parentalPinHash: String?
        get() = prefs.getString(KEY_PARENTAL_PIN_HASH, null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove(KEY_PARENTAL_PIN_HASH) else editor.putString(KEY_PARENTAL_PIN_HASH, value)
            editor.apply()
        }

    var autoplayNext: Boolean
        get() = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, value).apply()

    var dataSaver: Boolean
        get() = prefs.getBoolean(KEY_DATA_SAVER, false)
        set(value) = prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    /** Poster light on both edges of the player. */
    var playerGradient: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_GRADIENT, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAYER_GRADIENT, value).apply()

    /** True when the player opens as the portrait stage rather than fullscreen. */
    var playerStageMode: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_STAGE_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAYER_STAGE_MODE, value).apply()

    /** Poster light behind the category chips and the bottom bar. */
    var barGradient: Boolean
        get() = prefs.getBoolean(KEY_BAR_GRADIENT, true)
        set(value) = prefs.edit().putBoolean(KEY_BAR_GRADIENT, value).apply()

    var skippedUpdateVersion: String?
        get() = prefs.getString(KEY_SKIPPED_UPDATE, null)
        set(value) = prefs.edit().putString(KEY_SKIPPED_UPDATE, value).apply()

    /** The build the user skipped, so a re-published APK with the same name still prompts. */
    var skippedUpdateVersionCode: Int
        get() = prefs.getInt("skipped_update_code", 0)
        set(value) = prefs.edit().putInt("skipped_update_code", value).apply()

    var pinFailureCount: Int
        get() = prefs.getInt("pin_failure_count", 0)
        set(value) = prefs.edit().putInt("pin_failure_count", value.coerceAtLeast(0)).apply()

    var pinLockedUntilMs: Long
        get() = prefs.getLong("pin_locked_until_ms", 0L)
        set(value) = prefs.edit().putLong("pin_locked_until_ms", value.coerceAtLeast(0L)).apply()

    var backgroundAudioEnabled: Boolean
        get() = prefs.getBoolean("background_audio_enabled", true)
        set(value) = prefs.edit().putBoolean("background_audio_enabled", value).apply()

    var remindedReleases: Set<String>
        get() = prefs.getStringSet("reminded_releases", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("reminded_releases", value).apply()

    /** Newest inbox message already announced, so older unread rows are not notified again. */
    var lastNotifiedMessageTime: Long
        get() = prefs.getLong("last_notified_message_time", 0L)
        set(value) = prefs.edit().putLong("last_notified_message_time", value).apply()

    var subtitleSizeSp: Int
        get() = prefs.getInt(KEY_SUBTITLE_SIZE, 16)
        set(value) = prefs.edit().putInt(KEY_SUBTITLE_SIZE, value.coerceIn(12, 28)).apply()

    var accentThemeId: String
        get() = prefs.getString(KEY_ACCENT_THEME, "mono-void") ?: "mono-void"
        set(value) = prefs.edit().putString(KEY_ACCENT_THEME, value).apply()

    /** Pure black surfaces on top of whichever theme is selected. */
    var oledBlack: Boolean
        get() = prefs.getBoolean(KEY_OLED_BLACK, false)
        set(value) = prefs.edit().putBoolean(KEY_OLED_BLACK, value).apply()

    var lastProfileId: String
        get() = prefs.getString(KEY_LAST_PROFILE, "main") ?: "main"
        set(value) = prefs.edit().putString(KEY_LAST_PROFILE, value).apply()

    /** Profiles the user has already unlocked with the parental PIN this session. */
    var unlockedProfiles: MutableSet<String>
        get() = prefs.getStringSet(KEY_PROFILE_UNLOCKS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set(value) = prefs.edit().putStringSet(KEY_PROFILE_UNLOCKS, value).apply()

    /**
     * Off by default: with `true` every download started on mobile data was claimed and parked
     * as "Waiting for Wi-Fi" with no progress, which read as "downloads do not work at all".
     * The gate is still available in Settings for users who want it.
     */
    var storageWifiOnly: Boolean
        get() = prefs.getBoolean(KEY_STORAGE_WIFI_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_STORAGE_WIFI_ONLY, value).apply()

    var storageAutoDeleteWatched: Boolean
        get() = prefs.getBoolean(KEY_STORAGE_AUTO_DELETE, false)
        set(value) = prefs.edit().putBoolean(KEY_STORAGE_AUTO_DELETE, value).apply()

    /** False until the first-launch introduction has been left once. */
    var introSeen: Boolean
        get() = prefs.getBoolean(KEY_INTRO_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_INTRO_SEEN, value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, value).apply()

    var lastNotifiedMessageId: String
        get() = prefs.getString(KEY_LAST_NOTIFIED_MESSAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LAST_NOTIFIED_MESSAGE, value).apply()

    /** Empty means "follow the device locale". */
    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

    /**
     * Sound and haptics. Stored field by field rather than as a blob so a future key can be added
     * without invalidating what a user already chose.
     */
    var sfxSettings: SfxSettings
        get() = SfxSettings(
            soundEnabled = prefs.getBoolean(KEY_SFX_SOUND, true),
            volume = SfxSettings.sanitizeVolume(prefs.getFloat(KEY_SFX_VOLUME, SfxSettings.DEFAULT.volume)),
            respectSilent = prefs.getBoolean(KEY_SFX_RESPECT_SILENT, true),
            hapticsEnabled = prefs.getBoolean(KEY_SFX_HAPTICS, true),
            hapticStrength = HapticStrength.parse(prefs.getString(KEY_SFX_HAPTIC_STRENGTH, null)),
            mutedGroups = SfxSettings.parseGroups(prefs.getString(KEY_SFX_MUTED_GROUPS, null)),
        )
        set(value) {
            prefs.edit()
                .putBoolean(KEY_SFX_SOUND, value.soundEnabled)
                .putFloat(KEY_SFX_VOLUME, SfxSettings.sanitizeVolume(value.volume))
                .putBoolean(KEY_SFX_RESPECT_SILENT, value.respectSilent)
                .putBoolean(KEY_SFX_HAPTICS, value.hapticsEnabled)
                .putString(KEY_SFX_HAPTIC_STRENGTH, value.hapticStrength.name)
                .putString(KEY_SFX_MUTED_GROUPS, SfxSettings.encodeGroups(value.mutedGroups))
                .apply()
        }

    fun setSfxGroupEnabled(group: SfxGroup, enabled: Boolean) {
        sfxSettings = sfxSettings.withGroup(group, enabled)
    }

    /** Empty means "use the built-in host". */
    var apiHostOverride: String
        get() = prefs.getString(KEY_API_HOST, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_API_HOST, value.trim()).apply()

    var mediaHostOverride: String
        get() = prefs.getString(KEY_MEDIA_HOST, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_MEDIA_HOST, value.trim()).apply()

    /**
     * Ids the catalogue has ever flagged as adult. Kept across launches so the
     * watchlist, history and downloads stay filtered for a Kids profile even
     * when the title is no longer in the loaded feed.
     */
    var restrictedTitleIds: Set<String>
        get() = prefs.getStringSet(KEY_RESTRICTED_IDS, emptySet()).orEmpty()
        set(value) = prefs.edit().putStringSet(KEY_RESTRICTED_IDS, value).apply()

    /** channelId -> resolved stream URL, so tuning survives a process restart. */
    var tvStreamUrls: Map<String, String>
        get() = prefs.getString(KEY_TV_STREAMS, "")
            .orEmpty()
            .split("\n")
            .mapNotNull { line ->
                val cut = line.indexOf('=')
                if (cut <= 0) null else line.substring(0, cut) to line.substring(cut + 1)
            }
            .toMap()
        set(value) = prefs.edit()
            .putString(KEY_TV_STREAMS, value.entries.take(120).joinToString("\n") { "${it.key}=${it.value}" })
            .apply()

    var recentSearches: List<String>
        get() = prefs.getString(KEY_RECENT_SEARCHES, "")?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
        set(value) = prefs.edit().putString(KEY_RECENT_SEARCHES, value.take(8).joinToString("|")).apply()

    fun clearDeveloperBypass() {
        prefs.edit()
            .remove(KEY_SP_CODE)
            .remove(KEY_LOCAL_ISO)
            .remove(KEY_LOCAL_COUNTRY)
            .remove(KEY_COUNTRY_CODE)
            .putBoolean(KEY_IS_DEVELOPER, false)
            .apply()
    }

    fun applyDeveloperBypass() {
        prefs.edit()
            .putString(KEY_SP_CODE, "40401")
            .putString(KEY_LOCAL_ISO, "in")
            .putString(KEY_LOCAL_COUNTRY, "India")
            .putString(KEY_COUNTRY_CODE, "91")
            .putBoolean(KEY_IS_DEVELOPER, true)
            .apply()
    }
}
