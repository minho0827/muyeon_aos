package com.muyeon.network.api

import com.muyeon.network.dto.common.CursorPageDto
import com.muyeon.network.dto.community.LikeResultDto
import com.muyeon.network.dto.style.StyleArchiveResultDto
import com.muyeon.network.dto.style.StyleBrandsDto
import com.muyeon.network.dto.style.StyleLinkCheckBody
import com.muyeon.network.dto.style.StyleLinkCheckDto
import com.muyeon.network.dto.style.StyleCardDto
import com.muyeon.network.dto.style.StyleChipsDto
import com.muyeon.network.dto.style.StyleFeedPageDto
import com.muyeon.network.dto.style.StyleUserPageDto
import com.muyeon.network.dto.style.StyleCommentBody
import com.muyeon.network.dto.style.StyleCommentDto
import com.muyeon.network.dto.style.StyleCommentEditBody
import com.muyeon.network.dto.style.StyleMyInsightsDto
import com.muyeon.network.dto.style.StylePostBody
import com.muyeon.network.dto.style.StylePostDto
import com.muyeon.network.dto.style.StylePostInsightsDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** ★ 2026-12-05 출처: style.controller.ts. 관심(스크랩)은 ScrapApi(segment = style/posts). */
interface StyleApi {
    @GET(ApiEndpoints.Style.POSTS)
    suspend fun posts(
        @Query("sort") sort: String?,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
        @Query("authorId") authorId: Long?,
        @Query("excludeId") excludeId: Long?,
        @Query("scope") scope: String?,
        @Query("brand") brand: String? = null, // ★ 12-05 BRAND 칩
        @Query("keyword") keyword: String? = null, // ★ 12-05 KEYWORD 칩
        @Query("category") category: String? = null, // ★ 12-05 3차 CATEGORY 칩
        @Query("q") q: String? = null, // ★ 12-05 3차 검색
    ): Response<CursorPageDto<StyleCardDto>>

    /**
     * ★ 2026-12-08 스타일 탭 칩 목록 — [posts] 와 같은 주소·값. 첫 쪽(cursor 없음) 응답의 `firstPostReward: { amount } | null` 까지 읽는다
     *   (첫 스타일 올리기 500P 카드). 다른 목록(내 글·검색 등)은 [posts] 그대로.
     */
    @GET(ApiEndpoints.Style.POSTS)
    suspend fun feed(
        @Query("sort") sort: String?,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
        @Query("brand") brand: String? = null,
        @Query("keyword") keyword: String? = null,
        @Query("category") category: String? = null,
    ): Response<StyleFeedPageDto>

    @GET(ApiEndpoints.Style.POST)
    suspend fun post(@Path("id") id: Long): Response<StylePostDto>

    @POST(ApiEndpoints.Style.POSTS)
    suspend fun create(@Body body: StylePostBody): Response<StylePostDto>

    @PATCH(ApiEndpoints.Style.POST)
    suspend fun update(@Path("id") id: Long, @Body body: StylePostBody): Response<StylePostDto>

    @DELETE(ApiEndpoints.Style.POST)
    suspend fun delete(@Path("id") id: Long): Response<ResponseBody>

    @POST(ApiEndpoints.Style.POST_LIKE)
    suspend fun like(@Path("id") id: Long): Response<LikeResultDto>

    @POST(ApiEndpoints.Style.POST_ARCHIVE)
    suspend fun archive(@Path("id") id: Long): Response<StyleArchiveResultDto>

    @DELETE(ApiEndpoints.Style.POST_ARCHIVE)
    suspend fun unarchive(@Path("id") id: Long): Response<StyleArchiveResultDto>

    @POST(ApiEndpoints.Style.LINK_CHECK)
    suspend fun linkCheck(@Body body: StyleLinkCheckBody): Response<StyleLinkCheckDto>

    @GET(ApiEndpoints.Style.COMMENTS)
    suspend fun comments(@Path("id") postId: Long, @Query("cursor") cursor: String?, @Query("limit") limit: Int): Response<CursorPageDto<StyleCommentDto>>

    @GET(ApiEndpoints.Style.REPLIES)
    suspend fun replies(@Path("id") postId: Long, @Path("parentId") parentId: Long, @Query("cursor") cursor: String?): Response<CursorPageDto<StyleCommentDto>>

    @POST(ApiEndpoints.Style.COMMENTS)
    // ★ 12-05 댓글 시트 — 서버는 만든 댓글을 돌려준다. 몸은 저장소가 직접 읽는다(못 읽어도 성공 — iOS 와 같다).
    suspend fun addComment(@Path("id") postId: Long, @Body body: StyleCommentBody): Response<ResponseBody>

    @PATCH(ApiEndpoints.Style.COMMENT)
    suspend fun updateComment(@Path("commentId") commentId: Long, @Body body: StyleCommentEditBody): Response<ResponseBody>

    @DELETE(ApiEndpoints.Style.COMMENT)
    suspend fun deleteComment(@Path("commentId") commentId: Long): Response<ResponseBody>

    @POST(ApiEndpoints.Style.COMMENT_LIKE)
    suspend fun likeComment(@Path("commentId") commentId: Long): Response<LikeResultDto>

    @POST(ApiEndpoints.Style.TAG_CLICK)
    suspend fun tagClick(@Path("tagId") tagId: Long): Response<ResponseBody>

    // ★ 12-05 댓글 태그 사람 찾기(로그인) — q 1글자부터, postId 가 있으면 그 글 관계자 먼저.
    @GET(ApiEndpoints.Style.MENTION_SEARCH)
    suspend fun mentionSearch(@Query("q") q: String, @Query("postId") postId: Long?): Response<com.muyeon.network.dto.style.StyleMentionSearchDto>

    @GET(ApiEndpoints.Style.BRANDS)
    suspend fun brands(@Query("q") q: String?, @Query("limit") limit: Int): Response<StyleBrandsDto>

    @GET(ApiEndpoints.Style.POST_INSIGHTS)
    suspend fun postInsights(@Path("id") id: Long): Response<StylePostInsightsDto>

    @GET(ApiEndpoints.Style.MY_INSIGHTS)
    suspend fun myInsights(): Response<StyleMyInsightsDto>

    // ── ★ 12-05 3차 무용복 종류 · 인기 검색어 ──
    @GET(ApiEndpoints.Style.CATEGORIES)
    suspend fun categories(): Response<com.muyeon.network.dto.style.StyleCategoriesDto>

    @GET(ApiEndpoints.Style.SEARCH_POPULAR)
    suspend fun popularSearches(): Response<com.muyeon.network.dto.style.StylePopularSearchesDto>

    // ── ★ 12-05 칩 · 상대 스타일 페이지 ──
    @GET(ApiEndpoints.Style.CHIPS)
    suspend fun chips(): Response<StyleChipsDto>

    @GET(ApiEndpoints.Style.USER)
    suspend fun user(@Path("id") userId: Long): Response<StyleUserPageDto>

    @GET(ApiEndpoints.Style.USER_PRODUCTS)
    suspend fun userProducts(
        @Path("id") userId: Long,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
        @Query("category") category: String? = null,
    ): Response<com.muyeon.network.dto.style.StyleUserProductsDto>

    // ── ★ 12-06 올리기 흐름 — 유형·스타일 목록 · 내 체형 정보 ──
    @GET(ApiEndpoints.Style.COMPOSE_OPTIONS)
    suspend fun composeOptions(): Response<com.muyeon.network.dto.style.StyleComposeOptionsDto>

    @GET(ApiEndpoints.Style.ME_BODY)
    suspend fun myBody(): Response<com.muyeon.network.dto.style.StyleBodyDto>

    @retrofit2.http.PUT(ApiEndpoints.Style.ME_BODY)
    suspend fun saveMyBody(@Body body: com.muyeon.network.dto.style.StyleBodyDto): Response<com.muyeon.network.dto.style.StyleBodyDto>

    // ── ★ 12-06 하단 [스타일] 칸 새 글 점 ──
    @GET(ApiEndpoints.Style.HAS_NEW)
    suspend fun hasNew(@Query("since") since: String?): Response<com.muyeon.network.dto.style.StyleHasNewDto>
}
