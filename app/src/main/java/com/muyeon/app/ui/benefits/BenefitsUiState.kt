package com.muyeon.app.ui.benefits

import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitsInfo

/**
 * ★ 2026-12-08 혜택 화면 상태 하나 — 4상태는 포인트 화면과 같은 [PointsUiState]
 *   (불러오는 중 · 내용 · 오류+다시 시도). 이벤트가 없어도 내용(내 포인트 · 쓰는 곳 두 줄)이라 빈 화면은 없다.
 */
data class BenefitsScreenUi(
    val content: PointsUiState<BenefitsInfo> = PointsUiState.Loading,
    /** 당겨서 새로 고치는 중. */
    val refreshing: Boolean = false,
    /** 받는 중인 이벤트 코드 — 그동안 받기 칸은 누르지 않는다. */
    val claiming: String? = null,
    /** 참여 동의 시트에 띄운 이벤트. null 이면 닫힘. */
    val consent: BenefitEvent? = null,
    /** 동의 보내는 중 — 시트 버튼을 막는다. */
    val consenting: Boolean = false,
)

/** 한 번만 처리할 일. */
sealed interface BenefitsEvent {
    data class Toast(val toast: BenefitsToast) : BenefitsEvent
    /** 동의 뒤 스타일 탭으로. */
    data object OpenStyle : BenefitsEvent
}

/** 아래 알림 문구 — 화면이 문구 자원으로 바꾼다. */
sealed interface BenefitsToast {
    data class Claimed(val amount: Long) : BenefitsToast
    data object BudgetOut : BenefitsToast
    data class Ineligible(val reason: BenefitIneligibleReason) : BenefitsToast
    data object Closed : BenefitsToast
    data class Failed(val message: String) : BenefitsToast
}
