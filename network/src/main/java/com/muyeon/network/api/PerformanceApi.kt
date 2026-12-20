package com.muyeon.network.api

import com.muyeon.network.dto.common.CursorPageDto
import com.muyeon.network.dto.common.SearchCountDto
import com.muyeon.network.dto.common.SearchPageDto
import com.muyeon.network.dto.performance.PerformanceDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/** 출처: performances.controller.ts. */
interface PerformanceApi {
    @GET(ApiEndpoints.Performances.PAGE)
    suspend fun page(
        @Query("genre") genre: String? = null,
        @Query("subGenre") subGenre: String? = null,
        @Query("tag") tag: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int,
    ): Response<CursorPageDto<PerformanceDto>>

    /** ★ 2026-12-19 날짜 · 지역 거르기(dev-1219-api 5절) — from · to 한국 날짜, sidos 2자리 코드, gu 이름. */
    @GET(ApiEndpoints.Performances.PAGE)
    suspend fun pageFiltered(
        @Query("genre") genre: String? = null,
        @Query("subGenre") subGenre: String? = null,
        @Query("tag") tag: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("sidos") sidos: String? = null,
        @Query("gu") gu: String? = null,
    ): Response<CursorPageDto<PerformanceDto>>

    /** ★ 2026-12-19 지역 시트 — GET /performances/regions. ★ 12-20 목록과 같은 장르 · 세부 · 날짜로 센다(지역은 빼고). */
    @GET("${ApiEndpoints.API}/performances/regions")
    suspend fun regions(
        @Query("genre") genre: String? = null,
        @Query("subGenre") subGenre: String? = null,
        @Query("tag") tag: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): Response<com.muyeon.network.dto.performance.PerformanceRegionsDto>

    @GET(ApiEndpoints.Performances.DETAIL)
    suspend fun detail(@Path("id") id: Long): Response<PerformanceDto>

    /** 검색 — [params] 는 q·statuses·genres·regions·sort(빈 값 없음). */
    @GET(ApiEndpoints.Performances.SEARCH)
    suspend fun search(
        @QueryMap params: Map<String, String>,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int,
    ): Response<SearchPageDto<PerformanceDto>>

    @GET(ApiEndpoints.Performances.SEARCH_COUNT)
    suspend fun searchCount(@QueryMap params: Map<String, String>): Response<SearchCountDto>
}
