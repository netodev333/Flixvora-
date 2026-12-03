package com.flixvora.data.network

import com.flixvora.data.model.*
import retrofit2.http.*

/**
 * Retrofit surface for official MovieBox endpoints reached through the local
 * proxy's generic `/api-proxy/` passthrough, which signs and forwards each
 * call. Every path and parameter set here was verified against the live API.
 */
interface ExtendedApi {

    // ---- Discovery & browse ----
    @GET("api-proxy/wefeed-mobile-bff/tab/ranking-list")
    suspend fun getRankingList(
        @Query("type") type: String? = null,
        @Query("page") page: Int = 1,
        @Query("perPage") perPage: Int = 30
    ): RankingResponse

    @GET("api-proxy/wefeed-mobile-bff/subject-api/filter-items")
    suspend fun getFilterOptions(
        @Query("categoryId") categoryId: Int = 2
    ): FilterItemsResponse

    @POST("api-proxy/wefeed-mobile-bff/subject-api/genre-top")
    suspend fun getGenreTop(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): GenreTopResponse

    @POST("api-proxy/wefeed-mobile-bff/subject-api/daily-movie-rec")
    suspend fun getDailyMovieRec(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): HomeListResponse

    @GET("api-proxy/wefeed-mobile-bff/tab-operating")
    suspend fun getTabOperating(
        @Query("tabId") tabId: Int,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): TabOperatingResponse

    // ---- Community posts (Shorts) ----
    @GET("api-proxy/wefeed-mobile-bff/post/list-trending/sport")
    suspend fun getShortsFeed(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): PostListResponse

    // ---- Live TV ----
    @GET("api-proxy/wefeed-mobile-bff/live/tv-country-list")
    suspend fun getTvCountries(): TvCountryResponse

    @GET("api-proxy/wefeed-mobile-bff/live/tv-channel-list-by-country")
    suspend fun getTvChannelsByCountry(
        @Query("countryCode") countryCode: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): TvChannelResponse

    @GET("api-proxy/wefeed-mobile-bff/live/tv-channel")
    suspend fun getTvChannel(
        @Query("channelId") channelId: String
    ): TvChannelDetailResponse

    /**
     * Same channel route, raw body. The typed model keeps only the streams; the
     * schedule (when a region publishes one) lives in untyped fields, so the
     * guide parser digs them out itself.
     */
    @GET("api-proxy/wefeed-mobile-bff/live/tv-channel")
    suspend fun getTvChannelRaw(
        @Query("channelId") channelId: String
    ): okhttp3.ResponseBody

    // ---- Sports ----
    @GET("api-proxy/wefeed-mobile-bff/sport/match-list")
    suspend fun getSportMatchList(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): SportMatchResponse

    @GET("api-proxy/wefeed-mobile-bff/sport/match-range-list")
    suspend fun getSportMatchRangeList(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): SportMatchResponse

    @GET("api-proxy/wefeed-mobile-bff/sport-news/trending")
    suspend fun getSportNewsTrending(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): SportNewsResponse

    // ---- Comments & social ----
    @GET("api-proxy/wefeed-mobile-bff/comment/list")
    suspend fun getComments(
        @Query("topicId") topicId: String,
        @Query("topicType") topicType: Int = 1,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): CommentListResponse

    @POST("api-proxy/wefeed-mobile-bff/comment")
    suspend fun postComment(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): CommonResponse

    @POST("api-proxy/wefeed-mobile-bff/interactive/post/like")
    suspend fun likeSubject(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): CommonResponse

    // ---- Notifications ----
    @GET("api-proxy/wefeed-mobile-bff/message/internal/list")
    suspend fun getNotifications(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): MessageListResponse

    @GET("api-proxy/wefeed-mobile-bff/message/internal/has-new")
    suspend fun getUnreadCounts(): UnreadCountsResponse

    // ---- Watchlist ----

    /** Cast & crew for a title. Verified live route (was missing from the client). */
    @GET("api-proxy/wefeed-mobile-bff/subject-api/staff-info")
    suspend fun getStaffInfo(@Query("subjectId") subjectId: String): okhttp3.ResponseBody

    /** Single fixture detail for the sports sheet. Verified live route. */
    @GET("api-proxy/wefeed-mobile-bff/sport/match-detail")
    suspend fun getMatchDetail(
        @Query("matchId") matchId: String,
        @Query("id") id: String = matchId,
    ): okhttp3.ResponseBody

    /** Per-title season metadata (episode counts/names per season). Verified live route. */
    @GET("api-proxy/wefeed-mobile-bff/subject-api/season-info")
    suspend fun getSeasonInfo(@Query("subjectId") subjectId: String): okhttp3.ResponseBody

    /**
     * VIP membership status. Verified live route (403 = region-gated, 404 = absent).
     * Untyped payload: the repository digs the fields out.
     */
    @GET("api-proxy/wefeed-mobile-bff/vip/member/detail")
    suspend fun getVipMemberDetail(): okhttp3.ResponseBody

    /** Marketing SKU promotions for the offers list. Verified live route, untyped payload. */
    @GET("api-proxy/wefeed-mobile-bff/activity/marketing/sku-promotion")
    suspend fun getSkuPromotions(): okhttp3.ResponseBody

    /** Catalogue tab declarations used to build the Home tab strip. Verified live route. */
    @GET("api-proxy/wefeed-mobile-bff/subject-api/bottom-tab")
    suspend fun getBottomTabs(): okhttp3.ResponseBody

    /** Operating page feed for a tab (`tab-operating` page variant). Verified live route. */
    @GET("api-proxy/wefeed-mobile-bff/tab-operating-page")
    suspend fun getTabOperatingPage(
        @Query("tabId") tabId: Int,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): okhttp3.ResponseBody

    @POST("api-proxy/wefeed-mobile-bff/subject-api/want-to-see")
    suspend fun wantToSee(
        @Body request: WantToSeeRequest
    ): CommonResponse
}
