package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitClaim
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.StyleViewConfirm
import com.muyeon.domain.model.points.AttendanceResult
import com.muyeon.domain.model.points.DrawResult
import com.muyeon.domain.model.points.MissionClaim
import com.muyeon.domain.model.points.PointCosts
import com.muyeon.domain.model.points.SnsProofResult

/** ★ 2026-12-08 포인트 혜택(/benefits 아래 경로 · 스타일 글 보기 확인, 로그인 필수). */
interface BenefitsRepository {
    suspend fun benefits(): ApiResult<BenefitsInfo>
    /** 400 POINT_EVENT_INELIGIBLE · 404 는 실패가 아니라 [BenefitConsentResult] 로 돌려준다. */
    suspend fun consent(code: String): ApiResult<BenefitConsentResult>
    suspend fun claim(code: String): ApiResult<BenefitClaim>
    suspend fun confirmStyleView(postId: Long): ApiResult<StyleViewConfirm>

    // ★ 2026-12-16 포인트 2차 — 출석 · 뽑기 · 미션 받기 · SNS 인증 · 기능 쓰기 비용
    suspend fun attendance(): ApiResult<AttendanceResult>
    suspend fun draw(): ApiResult<DrawResult>
    suspend fun claimMission(code: String): ApiResult<MissionClaim>
    suspend fun snsProof(code: String, imageUrl: String): ApiResult<SnsProofResult>
    suspend fun costs(): ApiResult<PointCosts>
}
