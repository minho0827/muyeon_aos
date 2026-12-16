package com.muyeon.app.ui.benefits

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.points.BenefitClaim
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.model.points.StyleViewConfirm
import com.muyeon.domain.model.points.StyleViewConfirmStatus
import com.muyeon.domain.repository.BenefitsRepository
import com.muyeon.domain.repository.PointsRepository

internal fun event(code: String = BenefitEvent.CODE_STYLE_VIEW, state: BenefitState = BenefitState.PROGRESS, claimable: Long = 0) = BenefitEvent(
    code = code, title = "스타일 글 보기", subtitle = null, amount = 10, state = state, ineligibleReason = null,
    claimable = claimable, claimByIso = null, todayTotal = 30, dailyCap = 100, total = 30, userCap = 3000, endsAtIso = null,
)

internal class FakeBenefitsRepo : BenefitsRepository {
    var info: ApiResult<BenefitsInfo> = ApiResult.Success(BenefitsInfo(true, earn = true, balance = 1240, events = listOf(event())))
    var claimResult: ApiResult<BenefitClaim> = ApiResult.Success(BenefitClaim(30, 3, false, 1270))
    var consentResult: ApiResult<BenefitConsentResult> = ApiResult.Success(BenefitConsentResult.Agreed)
    var confirm: ApiResult<StyleViewConfirm> = ApiResult.Success(StyleViewConfirm(StyleViewConfirmStatus.PENDING, 10))
    var benefitsCalls = 0
    var claimCalls = 0
    var consentCalls = 0
    var confirmCalls = 0

    override suspend fun benefits(): ApiResult<BenefitsInfo> { benefitsCalls++; return info }
    override suspend fun consent(code: String): ApiResult<BenefitConsentResult> { consentCalls++; return consentResult }
    override suspend fun claim(code: String): ApiResult<BenefitClaim> { claimCalls++; return claimResult }
    override suspend fun confirmStyleView(postId: Long): ApiResult<StyleViewConfirm> { confirmCalls++; return confirm }

    // ★ 2026-12-16 2차
    var attendanceResult: ApiResult<com.muyeon.domain.model.points.AttendanceResult> = ApiResult.Success(com.muyeon.domain.model.points.AttendanceResult(10, 1, 1250))
    var drawResult: ApiResult<com.muyeon.domain.model.points.DrawResult> = ApiResult.Success(com.muyeon.domain.model.points.DrawResult(110, 1350))
    var missionResult: ApiResult<com.muyeon.domain.model.points.MissionClaim> = ApiResult.Success(com.muyeon.domain.model.points.MissionClaim(100, 1340))
    var proofResult: ApiResult<com.muyeon.domain.model.points.SnsProofResult> = ApiResult.Success(com.muyeon.domain.model.points.SnsProofResult("2026-12-17T03:00:00.000Z"))
    var attendanceCalls = 0
    var drawCalls = 0
    var missionCalls = 0
    var proofCalls = 0
    override suspend fun attendance() = attendanceResult.also { attendanceCalls++ }
    override suspend fun draw() = drawResult.also { drawCalls++ }
    override suspend fun claimMission(code: String) = missionResult.also { missionCalls++ }
    override suspend fun snsProof(code: String, imageUrl: String) = proofResult.also { proofCalls++ }
    override suspend fun costs(): ApiResult<com.muyeon.domain.model.points.PointCosts> = ApiResult.Success(com.muyeon.domain.model.points.PointCosts(false, emptyMap()))
}

internal fun mission(code: String = "comment", state: com.muyeon.domain.model.points.MissionState = com.muyeon.domain.model.points.MissionState.CLAIM, group: com.muyeon.domain.model.points.MissionGroup = com.muyeon.domain.model.points.MissionGroup.ACTIVITY) =
    com.muyeon.domain.model.points.BenefitMission(
        code = code, group = group, title = "스타일 댓글 쓰기", subtitle = null, amount = 100, amountText = null, state = state,
        progress = null, claimable = if (state == com.muyeon.domain.model.points.MissionState.CLAIM) 100 else 0, waitingUntilIso = null,
        go = com.muyeon.domain.model.points.MissionGo("StyleFeed", emptyMap(), "/style"), note = null,
    )

internal class FakePointsRepo(var summary: ApiResult<PointsSummary> = ApiResult.Success(PointsSummary(true, earn = true, balance = 1240))) : PointsRepository {
    var meCalls = 0
    override suspend fun me(): ApiResult<PointsSummary> { meCalls++; return summary }
    override suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage> =
        ApiResult.Success(PointsHistoryPage(true, emptyList(), null))
    override suspend fun rules(): ApiResult<PointsRules> = ApiResult.Success(PointsRules(true))
}

internal class FakeTokens(var token: String? = "t", var id: Long? = 7) : TokenStore {
    override fun accessToken(): String? = token
    override fun myUserId(): Long? = id
}
