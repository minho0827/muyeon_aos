package com.muyeon.network.api

import com.muyeon.network.dto.points.PointsHistoryDto
import com.muyeon.network.dto.points.PointsMeDto
import com.muyeon.network.dto.points.PointsRulesDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/** ★ 2026-12-08 포인트 1단계 — 로그인 필수(공통 토큰 인터셉터). */
interface PointsApi {
    @GET(ApiEndpoints.Points.ME)
    suspend fun me(): Response<PointsMeDto>

    /** [type] null = 전체, [cursor] null = 첫 쪽(Retrofit 은 null 쿼리를 빼고 보낸다). */
    @GET(ApiEndpoints.Points.HISTORY)
    suspend fun history(
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
        @Query("type") type: String?,
    ): Response<PointsHistoryDto>

    @GET(ApiEndpoints.Points.RULES)
    suspend fun rules(): Response<PointsRulesDto>
}
