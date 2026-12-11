package com.flixvora.data

import androidx.compose.runtime.Immutable
import com.flixvora.data.model.SubtitleItem

enum class MediaCategory(val label: String) {
    MOVIE("Movies"),
    SERIES("Web Series"),
    ANIME("Anime")
}

/**
 * Two profiles only: Safe mode and Adult (18+). Safe mode is the default and is never
 * password protected; Adult mode is the only one that can be locked, and it is the only one
 * that ever shows restricted titles.
 */
enum class ProfileType(val id: String, val label: String) {
    SAFE("safe", "Safe mode"),
    ADULT("adult", "Adult (18+)");

    companion object {
        /** `main` and `kids` are the pre-15.10 ids; both mean Safe mode now. */
        fun fromId(id: String?): ProfileType = entries.firstOrNull { it.id == id } ?: SAFE
    }
}

enum class MainNavTab(val label: String) {
    HOME("Movies"),
    DOWNLOADS("Downloads"),
    ME("Me")
}

@Immutable
data class AudioTrackMetadata(
    val id: String,
    val language: String,
    /** ISO code when the catalogue states it; blank when the label is all we have. */
    val code: String,
    /**
     * Technical facts the catalogue actually published. Blank means "not stated" and is never
     * filled in with a guess: the player used to print "AAC · 2.0 Stereo" for every track.
     */
    val codec: String,
    val channels: String,
    val bitrate: String,
    val isDefault: Boolean = false,
    /**
     * Play-info resource id that switches the catalogue to this dub (e.g. `dub_900123`), blank
     * for the title's own audio. Downloads pass it to play-info so the file really carries the
     * language the user picked.
     */
    val dubResourceId: String = ""
) {
    /** "AAC · 2.0 Stereo" when the catalogue says so, null when it says nothing. */
    val techSummary: String?
        get() = listOf(codec, channels)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { null }
}

@Immutable
data class CastMember(
    val name: String,
    val role: String,
    val avatar: String = ""
)

@Immutable
data class EpisodeItem(
    val number: Int,
    val title: String,
    val duration: String,
    val synopsis: String,
    val sizeMb: Int
)

@Immutable
data class SeasonItem(
    val seasonNumber: Int,
    val label: String,
    val episodes: List<EpisodeItem>
)

@Immutable
data class MediaTitle(
    val id: String,
    val tmdbId: Int,
    val title: String,
    val editorialTagline: String,
    val category: MediaCategory,
    val year: Int,
    val duration: String,
    val rating: String,
    val ageRating: String,
    val quality: String,
    val genres: List<String>,
    val ottProvider: String,
    val synopsis: String,
    val posterUrl: String,
    val backdropUrl: String,
    val continueProgress: Int? = null,
    val continueEpisode: String? = null,
    val rank: Int? = null,
    val introEndSeconds: Int = 85,
    val isRestricted: Boolean = false,
    val cast: List<CastMember> = emptyList(),
    val seasons: List<SeasonItem> = emptyList(),
    val audioTracks: List<AudioTrackMetadata> = emptyList(),
    val releaseEpochMs: Long? = null
)

@Immutable
data class PersonalizedRecommendation(
    val item: MediaTitle,
    val matchPercent: Int,
    val reason: String
)

@Immutable
data class MoodCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val matchGenres: List<String>,
    val accentTag: String
)

@Immutable
data class DiagnosticRow(
    val label: String,
    val detail: String,
    val ok: Boolean,
)

@Immutable
data class ComingSoonRelease(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val releaseEpochMs: Long,
    val quality: String,
    val tagline: String,
    val backdropUrl: String,
    val genres: List<String>
)

@Immutable
data class EpgSlot(
    val timeWindow: String,
    val title: String,
    val isNow: Boolean = false
)

@Immutable
data class LiveChannel(
    val id: String,
    val number: String,
    val name: String,
    val category: String,
    val currentProgram: String,
    val nextProgram: String,
    val timeWindow: String,
    val streamFormat: String,
    val progressPercent: Int,
    val previewUrl: String,
    val epgSlots: List<EpgSlot>
)

enum class DownloadStatus { DOWNLOADING, PAUSED, COMPLETED, FAILED }

/** One clip of the vertical community feed (Shorts). */
@Immutable
data class ShortClip(
    val id: String,
    val title: String,
    val author: String,
    val authorAvatar: String,
    val coverUrl: String,
    val streamUrl: String,
    val likeCount: Int,
    val commentCount: Int,
    val shareCount: Int,
    val subjectId: String
) {
    val hasVideo: Boolean get() = streamUrl.isNotBlank()
    val linkedTitleId: String? get() = subjectId.takeIf { it.isNotBlank() && it != "0" }
}

/** One row of the in-app notification inbox. */
@Immutable
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String,
    val timeLabel: String,
    val unread: Boolean,
    val linkUrl: String?
)

@Immutable
data class DownloadChunk(
    val chunkIndex: Int,
    val startMb: Int,
    val endMb: Int,
    val downloadedMb: Int,
    val completed: Boolean,
    val speedMbps: Float
)

@Immutable
data class DownloadTask(
    val id: String,
    val titleId: String,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val sizeMb: Int,
    val progress: Int,
    val quality: String,
    val status: DownloadStatus,
    val chunks: List<DownloadChunk>,
    val failureReason: String? = null
)

@Immutable
data class StreamSource(
    val id: String,
    val name: String,
    val provider: String,
    val protocol: String,
    val quality: String,
    val pingMs: Int,
    val bitrateMbps: Float,
    val isPrimary: Boolean = false,
    val url: String = "",
    val headers: Map<String, String> = emptyMap()
)

@Immutable
data class CommentItem(
    val id: String,
    val author: String,
    val timestamp: String,
    val body: String,
    val hasSpoiler: Boolean,
    val likes: Int
)

@Immutable
data class SmartStorageConfig(
    val wifiOnly: Boolean = true,
    val autoDeleteWatched: Boolean = false,
    val watchMinutesTotal: Int = 0,
    val mediaBufferMb: Int = 0,
    val thumbCacheMb: Int = 0,
    val feedCacheMb: Int = 0,
    val dbCacheMb: Int = 0
) {
    val totalTempCacheMb: Int
        get() = mediaBufferMb + thumbCacheMb + feedCacheMb + dbCacheMb
}

@Immutable
data class PlayerSession(
    val title: String,
    val subtitle: String,
    val backdropUrl: String,
    val durationSeconds: Int,
    val tmdbId: Int,
    val audioTracks: List<AudioTrackMetadata>,
    val isLive: Boolean = false,
    val introEndSeconds: Int = 85,
    /** Resolved, playable media URL (HLS/DASH/MP4). Empty means unresolved. */
    val streamUrl: String = "",
    /** Primary track, kept for callers that only need one. */
    val subtitleUrl: String? = null,
    /** Every subtitle track the catalogue published, in API order. */
    val subtitleTracks: List<SubtitleItem> = emptyList(),
    /** Extra HTTP headers required by the CDN (Cookie, Referer, Origin...). */
    val headers: Map<String, String> = emptyMap(),
    val subjectId: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    /** Music/audio-first title: the player shows artwork and a track transport, not a video surface. */
    val audioOnly: Boolean = false,
    /** Position to resume from after a reload (audio-language switch keeps the user's place). */
    val startPositionMs: Long = 0L
)

/** One real, titled row of the home feed (e.g. "Trending Movies"). */
@Immutable
data class CatalogRail(
    val id: String,
    val title: String,
    val items: List<MediaTitle>
)

/** Real update state sourced from GitHub Releases. */
@Immutable
data class AppUpdateState(
    val currentVersion: String = "",
    val latestVersion: String? = null,
    val isChecking: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    val releaseUrl: String? = null,
    val apkUrl: String? = null,
    val notes: String? = null,
    val message: String? = null,
    /** SHA-256 of the published APK, from the manifest. Null when the source does not publish one. */
    val sha256: String? = null,
    val sizeBytes: Long = 0L,
    val latestVersionCode: Int = 0,
    val forceUpdate: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    /**
     * A verified APK for [latestVersion] is already on disk. The card then offers Install, so a
     * failed or cancelled installer never costs another download.
     */
    val readyToInstall: Boolean = false,
    /**
     * The published APK is signed with a different key than the installed build, so Android will
     * refuse the update. Only a one-time uninstall clears this.
     */
    val signatureConflict: Boolean = false
)
