package com.muyeon.network.api

import com.muyeon.network.dto.points.BenefitClaimDto
import com.muyeon.network.dto.points.BenefitConsentDto
import com.muyeon.network.dto.points.BenefitsDto
import com.muyeon.network.dto.points.StyleViewConfirmDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** ★ 2026-12-08 포인트 2단계 혜택 — 로그인 필수(공통 토큰 인터셉터). */
interface BenefitsApi {
    @GET(ApiEndpoints.Benefits.LIST)
    suspend fun benefits(): Response<BenefitsDto>

    @POST(ApiEndpoints.Benefits.CONSENT)
    suspend fun consent(@Path("code") code: String): Response<BenefitConsentDto>

    @POST(ApiEndpoints.Benefits.CLAIM)
    suspend fun claim(@Path("code") code: String): Response<BenefitClaimDto>

    @POST(ApiEndpoints.Benefits.STYLE_VIEW_CONFIRM)
    suspend fun confirmStyleView(@Path("id") postId: Long): Response<StyleViewConfirmDto>
}
