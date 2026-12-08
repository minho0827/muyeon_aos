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
}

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
