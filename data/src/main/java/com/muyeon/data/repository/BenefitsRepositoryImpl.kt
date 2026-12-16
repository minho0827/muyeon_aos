package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitClaim
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.StyleViewConfirm
import com.muyeon.domain.repository.BenefitsRepository
import com.muyeon.network.api.BenefitsApi
import com.muyeon.network.dto.points.BenefitConsentDto
import com.muyeon.network.dto.points.BenefitIneligibleErrorDto
import com.squareup.moshi.Moshi
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/** ★ 2026-12-08 포인트 혜택 저장소 — DTO → 앱 모델만(캐시 없음). */
class BenefitsRepositoryImpl(
    private val api: BenefitsApi,
    private val moshi: Moshi,
) : BenefitsRepository {
    override suspend fun benefits(): ApiResult<BenefitsInfo> =
        safeApiCall(moshi) { api.benefits() }.map { it.toDomain() }

    /**
     * 참여 동의 — 400 POINT_EVENT_INELIGIBLE 는 까닭(reason)까지 읽어 [BenefitConsentResult.Ineligible], 404 는 [BenefitConsentResult.Closed].
     *   오류 본문은 한 번만 읽을 수 있어, 읽은 본문으로 같은 응답을 다시 만들어 공통 [safeApiCall] 에 넘긴다(그 밖 오류 문구 규칙은 그대로).
     */
    override suspend fun consent(code: String): ApiResult<BenefitConsentResult> {
        var reason: String? = null
        val r = safeApiCall(moshi) {
            val res = api.consent(code)
            if (res.isSuccessful) return@safeApiCall res
            val raw = res.errorBody()?.string().orEmpty()
            reason = parseReason(raw)
            Response.error<BenefitConsentDto>(raw.toResponseBody(res.errorBody()?.contentType()), res.raw())
        }
        return when {
            r is ApiResult.Success -> ApiResult.Success(BenefitConsentResult.Agreed)
            r is ApiResult.Error && r.code == CODE_INELIGIBLE ->
                ApiResult.Success(BenefitConsentResult.Ineligible(BenefitIneligibleReason.from(reason) ?: BenefitIneligibleReason.EXCLUDED))
            r is ApiResult.Error && r.statusCode == 404 -> ApiResult.Success(BenefitConsentResult.Closed)
            else -> r as ApiResult.Error
        }
    }

    override suspend fun claim(code: String): ApiResult<BenefitClaim> =
        safeApiCall(moshi) { api.claim(code) }.map { it.toDomain() }

    override suspend fun confirmStyleView(postId: Long): ApiResult<StyleViewConfirm> =
        safeApiCall(moshi) { api.confirmStyleView(postId) }.map { it.toDomain() }

    // ★ 2026-12-16 포인트 2차
    override suspend fun attendance(): ApiResult<com.muyeon.domain.model.points.AttendanceResult> =
        safeApiCall(moshi) { api.attendance() }.map { it.toDomain() }

    override suspend fun draw(): ApiResult<com.muyeon.domain.model.points.DrawResult> =
        safeApiCall(moshi) { api.draw() }.map { it.toDomain() }

    override suspend fun claimMission(code: String): ApiResult<com.muyeon.domain.model.points.MissionClaim> =
        safeApiCall(moshi) { api.claimMission(code) }.map { it.toDomain() }

    override suspend fun snsProof(code: String, imageUrl: String): ApiResult<com.muyeon.domain.model.points.SnsProofResult> =
        safeApiCall(moshi) { api.snsProof(code, com.muyeon.network.dto.points.SnsProofBody(imageUrl)) }.map { it.toDomain() }

    override suspend fun costs(): ApiResult<com.muyeon.domain.model.points.PointCosts> =
        safeApiCall(moshi) { api.costs() }.map { it.toDomain() }

    private fun parseReason(raw: String): String? =
        if (raw.isBlank()) null else runCatching { moshi.adapter(BenefitIneligibleErrorDto::class.java).fromJson(raw)?.reason }.getOrNull()

    companion object {
        const val CODE_INELIGIBLE = "POINT_EVENT_INELIGIBLE"
    }
}
