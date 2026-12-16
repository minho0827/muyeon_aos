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

    // ★ 2026-12-16 포인트 2차
    @POST(ApiEndpoints.Benefits.ATTENDANCE)
    suspend fun attendance(): Response<com.muyeon.network.dto.points.AttendanceResultDto>

    @POST(ApiEndpoints.Benefits.DRAW)
    suspend fun draw(): Response<com.muyeon.network.dto.points.DrawResultDto>

    @POST(ApiEndpoints.Benefits.MISSION_CLAIM)
    suspend fun claimMission(@Path("code") code: String): Response<com.muyeon.network.dto.points.MissionClaimDto>

    @POST(ApiEndpoints.Benefits.SNS_PROOF)
    suspend fun snsProof(@Path("code") code: String, @retrofit2.http.Body body: com.muyeon.network.dto.points.SnsProofBody): Response<com.muyeon.network.dto.points.SnsProofDto>

    @GET(ApiEndpoints.Benefits.COSTS)
    suspend fun costs(): Response<com.muyeon.network.dto.points.PointCostsDto>
}
