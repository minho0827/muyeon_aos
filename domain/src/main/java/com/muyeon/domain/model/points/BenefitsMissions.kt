package com.muyeon.domain.model.points

/**
 * ★ 2026-12-16 포인트 2차 — 혜택 화면 미션 · 출석 · 뽑기 · 기능 쓰기 비용 · 포인트 부족(402).
 *   서버 약속: muyeon-backend docs/plans/points-phase2-plan.md "2. 서버 API".
 */
data class BenefitMission(
    val code: String,
    val group: MissionGroup,
    val title: String,
    val subtitle: String?,
    val amount: Long,
    /** "최대 200P" 같은 서버 글자. 없으면 앱이 amount 로 만든다. */
    val amountText: String?,
    val state: MissionState,
    val progress: MissionProgress?,
    /** 지금 받을 수 있는 포인트(state = CLAIM). */
    val claimable: Long,
    val waitingUntilIso: String?,
    val go: MissionGo?,
    val note: String?,
) {
    /** SNS 인증 미션(스크린샷 올리기) — code 가 sns 묶음. */
    val isSns: Boolean get() = group == MissionGroup.SNS
}

/** 미션 묶음 — 화면 순서도 이 순서. 모르는 값은 ACTIVITY. */
enum class MissionGroup(val code: String) {
    DAILY("daily"), ACTIVITY("activity"), LESSON("lesson"), REVIEW("review"), PROFILE("profile"), SNS("sns"), INVITE("invite");

    companion object {
        fun from(code: String?): MissionGroup = entries.firstOrNull { it.code == code } ?: ACTIVITY
    }
}

/** 미션 상태 — 참여(이동) · 받기 · 확인 중 · 완료 · 참여 불가. 모르는 값은 GO. */
enum class MissionState(val code: String) {
    GO("go"), CLAIM("claim"), WAITING("waiting"), DONE("done"), UNAVAILABLE("unavailable");

    companion object {
        fun from(code: String?): MissionState = entries.firstOrNull { it.code == code } ?: GO
    }
}

data class MissionProgress(val cur: Int, val max: Int)

/** 참여 → 이동할 곳. [native] 가 앱 화면 이름, 없으면 [webPath](앱 경로 규칙으로 연다). */
data class MissionGo(val native: String?, val params: Map<String, String>, val webPath: String?)

/** 출석 — 오늘 했나 · 연속 일수 · 오늘 받는 포인트(3일 연속이면 2배). */
data class BenefitAttendance(val checkedToday: Boolean, val streak: Int, val todayAmount: Long)

/** 오늘의 포인트 뽑기 — 뽑았나 · 뽑은 포인트 · 미션 배수. */
data class BenefitDraw(val drawnToday: Boolean, val amount: Long?, val multiplier: Int)

/** POST /benefits/attendance. */
data class AttendanceResult(val amount: Long, val streak: Int, val balance: Long?)

/** POST /benefits/draw. */
data class DrawResult(val amount: Long, val balance: Long?)

/** POST /benefits/missions/:code/claim. */
data class MissionClaim(val claimed: Long, val balance: Long?)

/** POST /benefits/sns/:code/proof — 확인 중으로 바뀐다. */
data class SnsProofResult(val waitingUntilIso: String?)

/** GET /points/costs — enabled = points_features 스위치. */
data class PointCosts(val enabled: Boolean, val costs: Map<String, Long>)

/**
 * 기능 쓰기 실패 402 POINT_INSUFFICIENT { feature, required, balance, shortfall, quick:[{ code, title, amount }] }.
 *   앱은 "모으기 먼저" 시트를 띄운다.
 */
data class PointShortage(
    val feature: String?,
    val required: Long,
    val balance: Long,
    val shortfall: Long,
    val quick: List<QuickMission>,
    /** 서버가 준 기능 이름(예: 견적 보내기). 없으면 앱이 [feature] 로 고른다. */
    val label: String? = null,
) {
    /** 빠른 미션 합계(+nP). */
    val quickTotal: Long get() = quick.sumOf { it.amount }

    companion object {
        const val CODE = "POINT_INSUFFICIENT"
    }
}

data class QuickMission(val code: String, val title: String, val amount: Long)
