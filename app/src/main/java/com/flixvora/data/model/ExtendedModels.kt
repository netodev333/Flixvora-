package com.flixvora.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// Models for the extended official-API surfaces reached through the local
// proxy passthrough. Field names mirror the live API exactly.

@JsonClass(generateAdapter = true)
data class RankingCategory(
    @Json(name = "name") val name: String = "",
    @Json(name = "type") val type: String = ""
)

@JsonClass(generateAdapter = true)
data class RankingData(
    @Json(name = "categoryList") val categoryList: List<RankingCategory> = emptyList(),
    @Json(name = "subjects") val subjects: List<MovieSubject> = emptyList(),
    @Json(name = "currentCategoryType") val currentCategoryType: String? = null,
    @Json(name = "title") val title: String? = null
)

@JsonClass(generateAdapter = true)
data class RankingResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "message") val message: String = "",
    @Json(name = "data") val data: RankingData? = null
)

@JsonClass(generateAdapter = true)
data class FilterOption(
    @Json(name = "filterType") val filterType: String = "",
    @Json(name = "filterVals") val filterVals: List<String> = emptyList(),
    @Json(name = "title") val title: String = ""
)

@JsonClass(generateAdapter = true)
data class FilterOptionGroup(
    @Json(name = "subjectType") val subjectType: Int = 1,
    @Json(name = "items") val items: List<FilterOption> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FilterItemsData(
    @Json(name = "typeList") val typeList: List<FilterOptionGroup> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FilterItemsResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "data") val data: FilterItemsData? = null
)

@JsonClass(generateAdapter = true)
data class GenreTopData(
    @Json(name = "desc") val desc: String = "",
    @Json(name = "list") val list: List<MovieSubject> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GenreTopResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "data") val data: GenreTopData? = null
)

// ---- tab-operating (used for Games and Shorts hubs) ----

@JsonClass(generateAdapter = true)
data class TabImage(
    @Json(name = "url") val url: String = "",
    @Json(name = "thumbnail") val blurHash: String? = null
)

@JsonClass(generateAdapter = true)
data class TabCustomItem(
    @Json(name = "image") val image: TabImage? = null,
    @Json(name = "content") val content: String = "",
    @Json(name = "subjectId") val subjectId: String? = null,
    @Json(name = "deepLink") val deepLink: String? = null,
    @Json(name = "subject") val subject: MovieSubject? = null
)

@JsonClass(generateAdapter = true)
data class TabCustomData(
    @Json(name = "rowCount") val rowCount: Int = 1,
    @Json(name = "items") val items: List<TabCustomItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TabOperatingItem(
    @Json(name = "type") val type: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "subjects") val subjects: List<MovieSubject> = emptyList(),
    @Json(name = "customData") val customData: TabCustomData? = null,
    @Json(name = "deepLink") val deepLink: String? = null
)

@JsonClass(generateAdapter = true)
data class TabOperatingData(
    @Json(name = "tabId") val tabId: Int = 0,
    @Json(name = "items") val items: List<TabOperatingItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TabOperatingResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "data") val data: TabOperatingData? = null
)

// ---- Community posts (Shorts feed) ----

@JsonClass(generateAdapter = true)
data class UnreadCounts(
    @Json(name = "interactiveCnt") val interactiveCnt: Int = 0,
    @Json(name = "systemCnt") val systemCnt: Int = 0,
    @Json(name = "likeCnt") val likeCnt: Int = 0,
    @Json(name = "commentCnt") val commentCnt: Int = 0,
    @Json(name = "newFollowerCnt") val newFollowerCnt: Int = 0,
    @Json(name = "dmUnreadCnt") val dmUnreadCnt: Int = 0
)

@JsonClass(generateAdapter = true)
data class UnreadCountsResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "data") val data: UnreadCounts? = null
)


// ---- System messages / inbox ----

@JsonClass(generateAdapter = true)
data class MessageItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "messageId") val messageId: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "content") val content: String = "",
    @Json(name = "body") val body: String = "",
    @Json(name = "cover") val cover: TabImage? = null,
    @Json(name = "image") val image: TabImage? = null,
    @Json(name = "createTime") val createTime: Long = 0L,
    @Json(name = "timeDesc") val timeDesc: String = "",
    @Json(name = "isRead") val isRead: Boolean = true,
    @Json(name = "jumpUrl") val jumpUrl: String = "",
    @Json(name = "redirectUrl") val redirectUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class MessageListData(
    @Json(name = "items") val items: List<MessageItem> = emptyList(),
    @Json(name = "list") val list: List<MessageItem> = emptyList()
) {
    val all: List<MessageItem> get() = if (items.isNotEmpty()) items else list
}

@JsonClass(generateAdapter = true)
data class MessageListResponse(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "data") val data: MessageListData? = null
)
