package com.flixvora.data.model

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.ToJson

/**
 * Single source of truth for "is this subject adult?".
 *
 * The official catalogue marks adult rows three different ways and none of them
 * is complete on its own: `restrictKid=1` is set on 91 of the 130 subjects in the
 * 18+ tab, the rest carry a bland genre, and genre strings arrive with stray tabs.
 * Any one signal is enough to treat a row as adult.
 */
object AdultContentRules {
    private val GENRE_MARKERS = setOf(
        "adult", "erotic", "aiadult", "hentai", "18+", "xxx", "porn", "ullu", "vivamax"
    )

    private val TITLE_MARKERS = setOf(
        "ullu", "vivamax", "hotshots", "primeplay", "kooku", "rabbit", "hunters"
    )

    fun isAdultGenre(genre: String?): Boolean {
        if (genre.isNullOrBlank()) return false
        return genre.split(',', '/', '|', ';')
            .map { it.trim().lowercase() }
            .any { token -> GENRE_MARKERS.any { marker -> token.contains(marker) } }
    }

    fun isAdultTitle(title: String?): Boolean {
        if (title.isNullOrBlank()) return false
        val lower = title.lowercase()
        return TITLE_MARKERS.any { lower.contains(it) }
    }

    fun isAdult(
        genres: List<String>,
        restrictKid: Int?,
        explicitFlag: Boolean = false,
        title: String? = null
    ): Boolean {
        if (explicitFlag) return true
        if (restrictKid == 1) return true
        if (genres.any { isAdultGenre(it) }) return true
        if (isAdultTitle(title)) return true
        return false
    }
}

@JsonClass(generateAdapter = true)
data class SeasonInfo(
    val season: Int,
    val episodeList: List<EpisodeInfo> = emptyList(),
    val resolutions: List<Int> = emptyList(),
    val resolutionEpCounts: Map<String, Int> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class EpisodeInfo(
    val episode: Int,
    val title: String = "",
    val duration: String = "",
    val stillPath: String = ""
)

@JsonClass(generateAdapter = true)
data class CastMember(
    val name: String,
    val role: String = "",
    val avatar: String = ""
)

@JsonClass(generateAdapter = true)
data class MovieSubject(
    val id: String,
    val name: String,
    val poster: String,
    val description: String = "",
    val rating: String? = null,
    val year: String? = null,
    val genres: List<String> = emptyList(),
    val isTvShow: Boolean = false,
    val totalSeasons: Int = 1,
    val duration: String? = null,
    val cast: List<CastMember> = emptyList(),
    val dubs: List<String> = emptyList(),
    val seasonList: List<SeasonInfo> = emptyList(),
    val resourceDetectors: List<ResourceDetector> = emptyList(),
    val blurHash: String? = null,
    val averageHue: String? = null,
    val backdrop: String? = null,
    val releaseDate: String? = null,
    val isAdult: Boolean = false,
    /** 1 = film, 2 = series, 5 = kids song/cartoon clip. */
    val subjectType: Int = 1
)

@JsonClass(generateAdapter = true)
data class Episode(
    val episodeId: String,
    val title: String,
    val episodeNumber: Int,
    val seasonNumber: Int,
    val duration: String = "45 min",
    val stillPath: String = ""
)

@JsonClass(generateAdapter = true)
data class ResourceResolution(
    val resolution: Int = 0,
    val resourceLink: String = "",
    val downloadUrl: String = "",
    val se: Int = 0,
    val ep: Int = 0,
    val size: String = "",
    val codecName: String = "",
    val resourceId: String = "",
    val title: String = ""
)

@JsonClass(generateAdapter = true)
data class ResourceDetector(
    val resourceId: String,
    val name: String,
    /** Direct signed media URL when the detail payload already carries one. */
    val downloadUrl: String = "",
    val resourceLink: String = "",
    val resolutionList: List<ResourceResolution> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlayInfo(
    val streamList: List<StreamItem> = emptyList(),
    val subTitleList: List<SubtitleItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StreamItem(
    // Defaulted so a stream that only states its ladder still parses instead of failing the whole
    // play-info answer with a missing-field exception.
    val quality: String = "", // 720p, 1080p, 4K
    val url: String = "",
    /**
     * Human size label, e.g. "1.2 GB", when a source states one in words.
     *
     * Deliberately NOT mapped to `size`: that key carries the byte count on this API, and two
     * properties cannot claim it — the codegen rejected the pair.
     */
    @Json(name = "sizeLabel") val sizeLabel: String = "",
    val cookie: String = "",
    /** "Dub" or "Sub" when the source carries a specific audio track. */
    val track: String = "",
    /**
     * Raw `resolutions` field from the catalogue, e.g. "480,720,1080".
     *
     * The API does not hand out one URL per tier: it returns one stream and lists the heights its
     * ladder contains. That is why the download sheet could only ever offer one entry — the app was
     * waiting for tiers that never arrive as separate streams. [heights] turns this into numbers
     * and the sheet builds its rows from them.
     */
    @Json(name = "resolutions") val resolutionsRaw: String = "",
    /**
     * Raw advertised stream size, in bytes, when the catalogue states one. The API sends
     * `"size": "824720"`, so this is the same key the old `size` field read as text.
     */
    @Json(name = "size") val sizeRaw: String = ""
) {
    /**
     * Heights this URL can serve, best first. Falls back to the label the catalogue put on the
     * stream, so a stream with no `resolutions` list still yields its own tier instead of nothing.
     */
    val heights: List<Int>
        get() {
            val parsed = resolutionsRaw
                .split(',', ' ', 'x', 'X', '|', ';')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it > 0 }
                .distinct()
                .sortedDescending()
            if (parsed.isNotEmpty()) return parsed
            val fromLabel = Regex("""(\d{3,4})""").find(quality)?.groupValues?.get(1)?.toIntOrNull()
            return listOfNotNull(fromLabel).filter { it > 0 }
        }

    /** Advertised size in bytes, 0 when absent or unparsable. */
    val sizeBytes: Long
        get() = sizeRaw.trim().toLongOrNull()
            ?: Regex("""([\d.]+)\s*([KMG])B""", RegexOption.IGNORE_CASE).find(sizeLabel)?.let { m ->
                val value = m.groupValues[1].toDoubleOrNull() ?: return@let 0L
                val unit = when (m.groupValues[2].uppercase()) {
                    "K" -> 1024L
                    "M" -> 1024L * 1024
                    "G" -> 1024L * 1024 * 1024
                    else -> 1L
                }
                (value * unit).toLong()
            }
            ?: 0L
}

@JsonClass(generateAdapter = true)
data class SubtitleItem(
    val language: String,
    val url: String,
    val format: String = "vtt"
)

@JsonClass(generateAdapter = true)
data class SubjectDetailResponse(
    val code: Int = 200,
    val message: String = "success",
    val data: MovieSubject? = null,
    val resourceDetectors: List<ResourceDetector> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SearchData(
    val list: List<MovieSubject> = emptyList(),
    val items: List<MovieSubject> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SearchResponse(
    val code: Int = 200,
    val data: SearchData? = null
)

@JsonClass(generateAdapter = true)
data class CategorySection(
    val title: String = "",
    val type: String = "SUBJECTS_MOVIE",
    val items: List<MovieSubject> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HomeListData(
    val list: List<MovieSubject> = emptyList(),
    val items: List<MovieSubject> = emptyList(),
    val sections: List<CategorySection> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HomeListResponse(
    val code: Int = 200,
    val data: HomeListData? = null
)

@JsonClass(generateAdapter = true)
data class LoginApiRequest(
    val account: String,
    val password: String,
    val authType: Int = 1
)

@JsonClass(generateAdapter = true)
data class RegisterApiRequest(
    val account: String,
    val password: String,
    val otp: String,
    val authType: Int = 1
)

@JsonClass(generateAdapter = true)
data class OtpApiRequest(
    val account: String,
    val authType: Int = 1,
    val type: Int = 1
)

@JsonClass(generateAdapter = true)
data class UserProfile(
    val username: String = "",
    val nickname: String = "",
    val avatar: String = "",
    val email: String = "",
    val userId: String = "",
    val wantToSeeCount: Int = 0,
    val haveSeenCount: Int = 0,
    val favoriteCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val status: String = "success",
    val message: String = "",
    val token: String? = null,
    val user: UserProfile? = null
)

@JsonClass(generateAdapter = true)
data class UserInfoResponse(
    val logged_in: Boolean = false,
    val mode: String = "Guest Access",
    val user: UserProfile? = null,
    val session_id: String? = null
)

class MovieSubjectAdapter {
    @FromJson
    fun fromJson(map: Map<String, Any?>): MovieSubject {
        val item = (map["subject"] as? Map<String, Any?>) ?: map

        val id = (item["subjectId"] ?: item["id"] ?: "").toString()
        
        val name = (
            item["title"] ?: 
            item["name"] ?: 
            item["subjectName"] ?: 
            item["subject_name"] ?: 
            item["categoryName"] ?: 
            item["content"] ?: 
            item["keyword"] ?: 
            item["keywordName"] ?: 
            item["itemName"] ?: 
            item["show_name"] ?: 
            item["showTitle"] ?: 
            item["titleName"] ?: 
            item["title_en"] ?: 
            item["tag"] ?: 
            item["label"] ?: 
            map["title"] ?:
            map["name"] ?:
            ""
        ).toString()

        var posterUrl = ""
        val poster = item["poster"]
        if (poster is Map<*, *>) {
            posterUrl = poster["url"]?.toString() ?: poster["webpUrl"]?.toString() ?: poster["thumbUrl"]?.toString() ?: ""
        } else if (poster is String) {
            posterUrl = poster
        }
        if (posterUrl.isEmpty()) {
            val cover = item["cover"]
            if (cover is Map<*, *>) {
                posterUrl = cover["url"]?.toString() ?: cover["webpUrl"]?.toString() ?: cover["thumbUrl"]?.toString() ?: ""
            } else if (cover is String) {
                posterUrl = cover
            }
        }
        if (posterUrl.isEmpty()) {
            val hp = item["horizontalPoster"] ?: item["horizontalCover"]
            if (hp is Map<*, *>) {
                posterUrl = hp["url"]?.toString() ?: hp["webpUrl"]?.toString() ?: hp["thumbUrl"]?.toString() ?: ""
            } else if (hp is String) {
                posterUrl = hp
            }
        }
        if (posterUrl.startsWith("//")) {
            posterUrl = "https:$posterUrl"
        }

        var backdropUrl: String? = null
        val hpMap = item["horizontalPoster"] ?: item["horizontalCover"] ?: item["banner"]
        if (hpMap is Map<*, *>) {
            backdropUrl = hpMap["url"]?.toString() ?: hpMap["webpUrl"]?.toString() ?: hpMap["thumbUrl"]?.toString()
        } else if (hpMap is String && hpMap.isNotBlank()) {
            backdropUrl = hpMap
        }
        if (backdropUrl.isNullOrBlank()) {
            val coverMap = item["cover"] ?: item["poster"]
            if (coverMap is Map<*, *>) {
                backdropUrl = coverMap["url"]?.toString() ?: coverMap["webpUrl"]?.toString()
            }
        }
        if (backdropUrl != null && backdropUrl.startsWith("//")) {
            backdropUrl = "https:$backdropUrl"
        }

        var blurHash: String? = null
        var averageHue: String? = null

        val coverMaps = listOfNotNull(
            item["cover"] as? Map<*, *>,
            item["poster"] as? Map<*, *>,
            item["horizontalPoster"] as? Map<*, *>,
            item["horizontalCover"] as? Map<*, *>
        )
        for (cm in coverMaps) {
            if (blurHash == null) {
                blurHash = (cm["thumbnail"] ?: cm["blurHash"])?.toString()
            }
            if (averageHue == null) {
                averageHue = (cm["averageHueDark"] ?: cm["averageHueLight"] ?: cm["averageHue"])?.toString()
            }
        }
        if (blurHash == null) {
            blurHash = (item["blurHash"] ?: item["thumbnail"] ?: map["blurHash"])?.toString()
        }
        if (averageHue == null) {
            averageHue = (item["averageHue"] ?: item["averageHueDark"] ?: map["averageHue"])?.toString()
        }

        val ratingRaw = (item["imdbRatingValue"] ?: item["imdbRate"] ?: item["starRating"] ?: item["score"] ?: map["rating"])?.toString()?.trim()
        val rating = if (ratingRaw.isNullOrEmpty() || ratingRaw.equals("null", ignoreCase = true) || ratingRaw == "0" || ratingRaw == "0.0") null else ratingRaw
        
        val releaseDateRaw = (item["releaseDate"] ?: item["releaseTime"] ?: item["year"] ?: map["year"])?.toString()?.trim()
        val year = when {
            releaseDateRaw.isNullOrEmpty() || releaseDateRaw.equals("null", ignoreCase = true) -> null
            releaseDateRaw.length >= 4 -> releaseDateRaw.substring(0, 4)
            else -> releaseDateRaw
        }

        val subjectTypeVal = (item["subjectType"] ?: item["type"] ?: item["subject_type"])
        val subjectType = when (subjectTypeVal) {
            is Number -> subjectTypeVal.toInt()
            is String -> subjectTypeVal.toIntOrNull() ?: 1
            else -> 1
        }
        // subjectType is authoritative when the payload states one. A stray
        // episodeCount on a film used to turn the film into a series.
        val hasEpisodeMetadata = item["episodeCount"] != null || item["seasonCount"] != null
        val isTvShow = subjectType == 2 || (subjectType != 1 && hasEpisodeMetadata)

        val seasonListRaw = item["seasonList"] ?: map["seasonList"]
        val totalSeasonsVal = (item["seasonCount"] ?: map["seasonCount"] ?: 1)
        var totalSeasons = when (totalSeasonsVal) {
            is Number -> totalSeasonsVal.toInt()
            is String -> totalSeasonsVal.toIntOrNull() ?: 1
            else -> 1
        }
        if (seasonListRaw is List<*>) {
            if (seasonListRaw.size > totalSeasons) {
                totalSeasons = seasonListRaw.size
            }
        }

        val durationVal = item["duration"] ?: item["runtime"] ?: item["minute"] ?: map["duration"]
        val duration = when {
            durationVal == null || durationVal.toString().isBlank() || durationVal.toString().equals("null", ignoreCase = true) || durationVal == 0 || durationVal == "0" -> null
            durationVal is Number -> if (durationVal.toInt() > 0) "${durationVal.toInt()} min" else null
            else -> {
                val str = durationVal.toString().trim()
                if (str.all { it.isDigit() }) "$str min" else str
            }
        }

        val description = (item["description"] ?: map["description"] ?: "").toString()

        // Cast mapping
        val castList = mutableListOf<CastMember>()
        val seenNames = mutableSetOf<String>()
        val staffList = item["cast"] ?: item["staffList"] ?: item["actorList"]
        if (staffList is List<*>) {
            for (staff in staffList) {
                if (staff is Map<*, *>) {
                    val staffName = (staff["name"] ?: staff["actorName"] ?: "").toString().trim()
                    if (staffName.isNotEmpty() && !seenNames.contains(staffName)) {
                        seenNames.add(staffName)
                        val role = (staff["character"] ?: staff["role"] ?: "Cast").toString()
                        val avatar = (staff["avatarUrl"] ?: staff["avatar"] ?: staff["photo"] ?: staff["poster"] ?: "").toString()
                        castList.add(CastMember(name = staffName, role = role, avatar = avatar))
                    }
                } else if (staff is String) {
                    val staffName = staff.trim()
                    if (staffName.isNotEmpty() && !seenNames.contains(staffName)) {
                        seenNames.add(staffName)
                        castList.add(CastMember(name = staffName))
                    }
                }
            }
        }

        // Genres mapping. The API sends both `genre` (comma string) and
        // `genres`/`cats` (list or comma string), and values often carry stray
        // tabs and blank entries — split on every separator we have seen.
        val genresList = mutableListOf<String>()
        val genresRaw = item["genres"] ?: item["genre"] ?: item["cats"] ?: item["category"] ?: map["genres"]
        if (genresRaw is List<*>) {
            for (g in genresRaw) {
                if (g != null) {
                    g.toString().split(',', '/', '|')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .let { genresList.addAll(it) }
                }
            }
        } else if (genresRaw is String) {
            genresList.addAll(
                genresRaw.split(',', '/', '|').map { it.trim() }.filter { it.isNotEmpty() }
            )
        }

        // Resource Detectors mapping
        val detectorsList = mutableListOf<ResourceDetector>()
        val detectorsRaw = item["resourceDetectors"] ?: map["resourceDetectors"]
        if (detectorsRaw is List<*>) {
            for (det in detectorsRaw) {
                if (det is Map<*, *>) {
                    val resourceId = (det["resourceId"] ?: "").toString()
                    val detName = (det["name"] ?: "").toString()
                    if (resourceId.isNotEmpty()) {
                        val resolutions = mutableListOf<ResourceResolution>()
                        val resolutionRaw = det["resolutionList"] ?: det["resolutions"]
                        if (resolutionRaw is List<*>) {
                            for (r in resolutionRaw) {
                                if (r !is Map<*, *>) continue
                                resolutions.add(
                                    ResourceResolution(
                                        resolution = (r["resolution"] as? Number)?.toInt()
                                            ?: r["resolution"]?.toString()?.toIntOrNull() ?: 0,
                                        resourceLink = (r["resourceLink"] ?: r["url"] ?: "").toString(),
                                        downloadUrl = (r["downloadUrl"] ?: "").toString(),
                                        se = (r["se"] as? Number)?.toInt()
                                            ?: r["se"]?.toString()?.toIntOrNull() ?: 0,
                                        ep = (r["ep"] as? Number)?.toInt()
                                            ?: r["ep"]?.toString()?.toIntOrNull() ?: 0,
                                        size = (r["size"] ?: "").toString(),
                                        codecName = (r["codecName"] ?: "").toString(),
                                        resourceId = (r["resourceId"] ?: "").toString(),
                                        title = (r["title"] ?: "").toString()
                                    )
                                )
                            }
                        }
                        detectorsList.add(
                            ResourceDetector(
                                resourceId = resourceId,
                                name = detName,
                                downloadUrl = (det["downloadUrl"] ?: "").toString(),
                                resourceLink = (det["resourceLink"] ?: "").toString(),
                                resolutionList = resolutions
                            )
                        )
                    }
                }
            }
        }

        // Season List mapping
        val seasonList = mutableListOf<SeasonInfo>()
        if (seasonListRaw is List<*>) {
            for (s in seasonListRaw) {
                if (s is Map<*, *>) {
                    val seasonNum = (s["season"] ?: s["seasonNumber"] ?: s["se"] ?: 1).toString().toDoubleOrNull()?.toInt() ?: 1
                    val epsList = mutableListOf<EpisodeInfo>()
                    val episodeListRaw = s["episodeList"] ?: s["episodes"] ?: s["list"] ?: s["items"]
                    if (episodeListRaw is List<*>) {
                        for (ep in episodeListRaw) {
                            if (ep is Map<*, *>) {
                                val epNum = (ep["episode"] ?: ep["episodeNumber"] ?: ep["ep"] ?: 1).toString().toDoubleOrNull()?.toInt() ?: 1
                                val epTitle = (ep["title"] ?: ep["name"] ?: "Episode $epNum").toString()
                                val epDuration = (ep["duration"] ?: ep["runtime"] ?: "").toString()
                                val epStill = (ep["stillPath"] ?: ep["poster"] ?: "").toString()
                                epsList.add(EpisodeInfo(episode = epNum, title = epTitle, duration = epDuration, stillPath = epStill))
                            }
                        }
                    }
                    val resEpCounts = mutableMapOf<String, Int>()
                    val resList = (s["resolutions"] as? List<*>)?.mapNotNull { r ->
                        if (r is Map<*, *>) {
                            val resVal = (r["resolution"] as? Number)?.toInt() ?: r["resolution"]?.toString()?.toIntOrNull()
                            val epVal = (r["epNum"] as? Number)?.toInt() ?: r["epNum"]?.toString()?.toIntOrNull() ?: 0
                            if (resVal != null) {
                                resEpCounts[resVal.toString()] = epVal
                                resVal
                            } else null
                        } else if (r is Number) {
                            r.toInt()
                        } else {
                            r?.toString()?.toIntOrNull()
                        }
                    } ?: emptyList()
                    val existingCounts = (s["resolutionEpCounts"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                        val key = k?.toString() ?: return@mapNotNull null
                        val count = (v as? Number)?.toInt() ?: v?.toString()?.toIntOrNull() ?: 0
                        key to count
                    }?.toMap() ?: emptyMap()
                    resEpCounts.putAll(existingCounts)

                    seasonList.add(SeasonInfo(season = seasonNum, episodeList = epsList, resolutions = resList, resolutionEpCounts = resEpCounts))
                }
            }
        }

        // Dubs mapping
        val dubsList = mutableListOf<String>()
        val dubsRaw = item["dubs"] ?: item["audioList"] ?: item["languages"] ?: item["audio"] ?: map["dubs"]
        if (dubsRaw is List<*>) {
            for (d in dubsRaw) {
                if (d is Map<*, *>) {
                    val lanName = (d["lanName"] ?: d["name"] ?: d["language"] ?: "").toString().trim()
                    if (lanName.isNotEmpty()) dubsList.add(lanName)
                } else if (d != null && d.toString().isNotBlank()) {
                    dubsList.add(d.toString().trim())
                }
            }
        } else if (dubsRaw is String && dubsRaw.isNotBlank()) {
            dubsList.addAll(dubsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() })
        }

        return MovieSubject(
            id = id,
            name = name,
            poster = posterUrl,
            description = description,
            rating = rating,
            year = year,
            genres = genresList,
            isTvShow = isTvShow,
            totalSeasons = totalSeasons,
            duration = duration,
            cast = castList,
            dubs = dubsList,
            seasonList = seasonList,
            resourceDetectors = detectorsList,
            blurHash = blurHash,
            averageHue = averageHue,
            backdrop = backdropUrl,
            releaseDate = releaseDateRaw,
            isAdult = AdultContentRules.isAdult(
                genres = genresList,
                restrictKid = (item["restrictKid"] ?: map["restrictKid"])?.toString()?.toIntOrNull(),
                explicitFlag = (item["isAdult"] ?: map["isAdult"])?.toString()?.toBoolean() == true,
                title = name
            ),
            subjectType = subjectType
        )
    }

    @ToJson
    fun toJson(subject: MovieSubject): Map<String, Any?> {
        return mapOf(
            "id" to subject.id,
            "name" to subject.name,
            "poster" to subject.poster,
            "subjectType" to subject.subjectType,
            "description" to subject.description,
            "rating" to subject.rating,
            "year" to subject.year,
            "genres" to subject.genres,
            "isTvShow" to subject.isTvShow,
            "totalSeasons" to subject.totalSeasons,
            "duration" to subject.duration,
            "cast" to subject.cast,
            "dubs" to subject.dubs,
            "blurHash" to subject.blurHash,
            "averageHue" to subject.averageHue,
            "backdrop" to subject.backdrop,
            "releaseDate" to subject.releaseDate,
            "isAdult" to subject.isAdult,
            "seasonList" to subject.seasonList.map { s ->
                mapOf(
                    "season" to s.season,
                    "resolutions" to s.resolutions,
                    "resolutionEpCounts" to s.resolutionEpCounts,
                    "episodeList" to s.episodeList.map { ep ->
                        mapOf(
                            "episode" to ep.episode,
                            "title" to ep.title,
                            "duration" to ep.duration,
                            "stillPath" to ep.stillPath
                        )
                    }
                )
            },
            "resourceDetectors" to subject.resourceDetectors.map { det ->
                mapOf(
                    "resourceId" to det.resourceId,
                    "name" to det.name,
                    "downloadUrl" to det.downloadUrl,
                    "resourceLink" to det.resourceLink,
                    "resolutionList" to det.resolutionList.map { r ->
                        mapOf(
                            "resolution" to r.resolution,
                            "resourceLink" to r.resourceLink,
                            "downloadUrl" to r.downloadUrl,
                            "se" to r.se,
                            "ep" to r.ep,
                            "size" to r.size,
                            "codecName" to r.codecName,
                            "resourceId" to r.resourceId,
                            "title" to r.title
                        )
                    }
                )
            }
        )
    }
}

@JsonClass(generateAdapter = true)
data class WatchlistItemSubject(
    val subjectId: String = "",
    val subjectType: Int = 1,
    val title: String = "",
    val cover: Map<String, String>? = null,
    val imdbRatingValue: String = "",
    val releaseDate: String = ""
)

@JsonClass(generateAdapter = true)
data class WatchlistItem(
    val type: Int = 0,
    val subject: WatchlistItemSubject? = null
)

@JsonClass(generateAdapter = true)
data class WatchlistData(
    val items: List<WatchlistItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WatchlistResponse(
    val code: Int = 0,
    val message: String = "",
    val data: WatchlistData? = null
)

@JsonClass(generateAdapter = true)
data class WantToSeeRequest(
    val subjectId: String,
    val action: Int,
    val subjectType: Int
)

@JsonClass(generateAdapter = true)
data class CommonResponse(
    val code: Int = 0,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class SearchSuggestionsResponse(
    val code: Int = 0,
    val data: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CommentItem(
    val id: String = "",
    val content: String = "",
    val userName: String = "",
    val avatar: String = "",
    val createTime: String = "",
    val likeCount: Int = 0,
    val replyCount: Int = 0,
    val hasSpoiler: Boolean = false
)

class CommentItemAdapter {
    @FromJson
    fun fromJson(map: Map<String, Any?>): CommentItem {
        val user = map["user"] as? Map<*, *>
        val stat = map["stat"] as? Map<*, *>
        val cover = map["cover"] as? Map<*, *>
        val content = (map["content"] ?: map["text"] ?: map["title"] ?: "").toString()
        val spoilerFlag = listOf("isSpoiler", "hasSpoiler", "spoiler")
            .any { key -> map[key].toString().equals("true", ignoreCase = true) || map[key] == 1 }
        return CommentItem(
            id = (map["commentId"] ?: map["id"] ?: map["postId"] ?: "").toString(),
            content = content,
            userName = (
                user?.get("nickname") ?: user?.get("username") ?: user?.get("name")
                    ?: map["nickname"] ?: map["userName"] ?: ""
            ).toString(),
            avatar = (user?.get("avatar") ?: map["avatar"] ?: cover?.get("url") ?: "").toString(),
            createTime = (map["createdAt"] ?: map["createTime"] ?: "").toString(),
            likeCount = (stat?.get("likeCount") ?: map["likeCount"] ?: 0).toString().toDoubleOrNull()?.toInt() ?: 0,
            replyCount = (stat?.get("commentCount") ?: map["replyCount"] ?: 0).toString().toDoubleOrNull()?.toInt() ?: 0,
            hasSpoiler = spoilerFlag ||
                content.contains("[spoiler]", ignoreCase = true) ||
                content.startsWith("spoiler:", ignoreCase = true)
        )
    }
}

@JsonClass(generateAdapter = true)
data class CommentData(
    @Json(name = "commentList") val commentList: List<CommentItem> = emptyList(),
    @Json(name = "list") val list: List<CommentItem> = emptyList(),
    @Json(name = "total") val total: Int = 0,
    @Json(name = "hasMore") val hasMore: Boolean = false
) {
    val all: List<CommentItem> get() = if (commentList.isNotEmpty()) commentList else list
}

@JsonClass(generateAdapter = true)
data class CommentListResponse(
    val code: Int = 0,
    val message: String = "",
    val data: CommentData? = null
)
