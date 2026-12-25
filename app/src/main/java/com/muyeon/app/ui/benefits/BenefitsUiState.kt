package com.muyeon.app.ui.benefits

import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.BenefitsInfo

/**
 * ★ 2026-12-08 혜택 화면 상태 하나 — 4상태는 포인트 화면과 같은 [PointsUiState]
 *   (불러오는 중 · 내용 · 빈 화면 = 포인트 서비스 준비 중 · 오류+다시 시도).
 * ★ 2026-12-16 2차 — 출석 · 뽑기 · 미션 받기 · SNS 인증 · 동전 움직임 · 모으기 목표(포인트 부족에서 온 경우).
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
    /** 출석 보내는 중. */
    val attending: Boolean = false,
    /** 뽑기 보내는 중. */
    val drawing: Boolean = false,
    /** 뽑기 결과 시트 — null 이면 닫힘. */
    val drawSheet: DrawSheetUi? = null,
    /** 받는 중인 미션 코드. */
    val missionBusy: String? = null,
    /** SNS 인증 시트에 띄운 미션. */
    val sns: BenefitMission? = null,
    /** 인증 사진 올리는 중. */
    val snsUploading: Boolean = false,
    /** ★ 12-18 1안 — 고른 캡처(content uri). 있으면 시트가 미리 보기로 바뀌고 [확인] 을 눌러야 올린다. */
    val snsPicked: String? = null,
    /** 동전 날아가는 움직임 하나 — 화면이 다 그리면 [BenefitsViewModel.rewardShown]. */
    val reward: RewardFly? = null,
    /** 화면에 보이는 잔액 — 동전이 도착해야 오른다(그 전까지 이전 값). */
    val shownBalance: Long? = null,
    /** 포인트 부족에서 왔을 때 — 모을 목표. */
    val goal: CollectGoal? = null,
    /** 목표를 채웠다 → "진행 중이던 ○○로 이동할까요?" 팝업. */
    val continuePrompt: Boolean = false,
    /** 막 출석했다 — 오늘 도장 튀어 오름. */
    val stampPop: Boolean = false,
    /** ★ 12-17 비트 키우기 — 보내는 중인 동작(water|nutrient|harvest). */
    val beetBusy: String? = null,
    /** 비트 자라는 움직임 하나 — [BeetAnim.id] 가 바뀌면 새로 돈다. */
    val beetAnim: BeetAnim? = null,
    /** ★ 12-25 비트 키우기 — 고르기 · 도감 · 장면. */
    val beetGrow: com.muyeon.app.ui.earnloop.beet.grow.BeetGrowUi = com.muyeon.app.ui.earnloop.beet.grow.BeetGrowUi(),
    /** ★ 12-17 줍기 보내는 중. */
    val pickupBusy: Boolean = false,
    /** 줍기 결과 시트 — null 이면 닫힘. */
    val pickupSheet: PickupSheetUi? = null,
    /** 결과 [확인] 뒤 "내일 nP · 최대 nP" + [알림 받기]/[직접 올게요] 줄. */
    val pickupAsk: Boolean = false,
    /** 알림 받기 보내는 중. */
    val reminderBusy: Boolean = false,
)

/** ★ 12-17 비트 움직임 — kind = water|nutrient|harvest|mood, [amount] = 수확 포인트. ★ 12-25 [act] 비트의 몸짓, [snack] 먹는 간식. */
data class BeetAnim(
    val id: Long, val kind: String, val amount: Long = 0,
    val act: com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct? = null, val snack: String? = null,
)

/** ★ 12-17 줍기 결과 — 금액 · 보너스 · 내일 · 최대. */
data class PickupSheetUi(val amount: Long, val base: Long, val bonus: Long, val tomorrow: Long, val max: Long, val balance: Long?)

/** 뽑기 결과 시트 — 숫자가 0 → [amount] 로 굴러간다. */
data class DrawSheetUi(val amount: Long, val multiplier: Int, val balance: Long?)

/** 동전 움직임 — [from] = 출발 자리 이름([RewardAnchor]). [id] 가 바뀌면 새로 돈다. */
data class RewardFly(val id: Long, val amount: Long, val from: String, val target: Long)

/** 동전이 출발하는 자리 이름. */
object RewardAnchor {
    const val ATTENDANCE = "attendance"
    const val DRAW = "draw"
    const val BEET = "beet"
    const val PICKUP = "pickup"
    /** ★ 12-25 하트 줄 — 하트가 동전 대신 날아간다. */
    const val HEARTS = "beet.hearts"
    fun mission(code: String) = "mission.$code"
    fun event(code: String) = "event.$code"
}

/** 포인트 부족에서 온 모으기 목표 — [label] = 하던 일 이름(예: 견적 보내기). */
data class CollectGoal(val required: Long, val label: String)

/** 한 번만 처리할 일. */
sealed interface BenefitsEvent {
    data class Toast(val toast: BenefitsToast) : BenefitsEvent
    /** 동의 뒤 스타일 탭으로. */
    data object OpenStyle : BenefitsEvent
    /** ★ 12-25 비트 스토어로. */
    data object OpenBeetStore : BenefitsEvent
}

/** 아래 알림 문구 — 화면이 문구 자원으로 바꾼다. */
sealed interface BenefitsToast {
    data class Claimed(val amount: Long) : BenefitsToast
    data object BudgetOut : BenefitsToast
    data class Ineligible(val reason: BenefitIneligibleReason) : BenefitsToast
    data object Closed : BenefitsToast
    data class Failed(val message: String) : BenefitsToast
    /** ★ 12-16 SNS 인증 사진을 보냈다 — 운영 확인 후 지급. */
    data object ProofSent : BenefitsToast
    /** ★ 12-17 문구 자원 하나(인자 하나까지). */
    data class Res(val res: Int, val arg: String? = null) : BenefitsToast
    /** ★ 12-25 서버가 준 글 그대로. */
    data class Say(val text: String) : BenefitsToast
}
