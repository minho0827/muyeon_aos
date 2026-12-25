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
    /** ★ 12-18 SNS 인증 반려 — 서버는 state=go 에 rejected=true 를 붙인다(옛 서버는 없음 = false). */
    val rejected: Boolean = false,
    /** 반려 까닭(관리자 메모). 없으면 null. */
    val rejectedNote: String? = null,
) {
    /** SNS 인증 미션(스크린샷 올리기) — code 가 sns 묶음. */
    val isSns: Boolean get() = group == MissionGroup.SNS

    /** 반려되어 다시 올려야 하는 줄(참여 상태일 때만). */
    val isRejected: Boolean get() = rejected && state == MissionState.GO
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
    /** ★ 12-18 합계 풀이(예: "공고 200P + 파워 공고 300P ·") — 있으면 시트 둘째 줄에서 기능 이름 대신 쓴다. */
    val breakdown: String? = null,
) {
    /** 빠른 미션 합계(+nP). */
    val quickTotal: Long get() = quick.sumOf { it.amount }

    companion object {
        const val CODE = "POINT_INSUFFICIENT"
    }
}

data class QuickMission(val code: String, val title: String, val amount: Long)

/**
 * ★ 2026-12-17 비트 키우기(GET /benefits 의 beet · GET /benefits/beet). 서버: earn-loop.service beetView.
 *   [note] 가 있으면(본인 인증 전 등) 버튼은 막는다.
 */
data class BenefitBeet(
    val cells: Int,
    val goal: Int,
    val stage: Int,
    val harvestCount: Int,
    val wateredToday: Boolean,
    val nutrientToday: Boolean,
    val nutrientAvailable: Boolean,
    val canHarvest: Boolean,
    val harvestAmount: Long,
    val weekHarvests: Int,
    val weekMax: Int,
    val week: List<BeetDay>,
    val note: String?,
    /** ★ 2026-12-25 자라는 비트(2안) — 스위치 꺼짐 · 옛 서버면 null 이고 예전 카드 그대로. */
    val growth: BeetGrowth? = null,
)

/** 모습 하나. [stage] 1 알 · 2 방울 · 3 비트 · 4 메이트 · 5 마스터, [path] 는 3단계부터(PEACH|SKY|LAVENDER|MINT). [name] 은 서버가 정한 이름 그대로. */
data class BeetForm(val code: String, val stage: Int, val path: String?, val name: String)

/** 다음에 될 수 있는 모습 — 2단계에서는 길마다 하나, 그 밖에는 하나뿐. */
data class BeetChoice(val to: String, val name: String, val description: String?, val form: BeetForm)

/** 배운 감정. [hint] = 언제 나오나. */
data class BeetEmotion(val code: String, val name: String, val hint: String)

/** 마스터의 감정 — 못 배운 감정은 개수만 안다. */
data class BeetEmotions(val have: Int, val total: Int, val learned: List<BeetEmotion>, val canLearn: Boolean)

/** 가진 간식. [power] = 하나로 차는 하트(성장도 같은 수). */
data class BeetSnack(val code: String, val name: String, val count: Int, val power: Int = 1)
data class BeetSnacks(val total: Int, val items: List<BeetSnack>)

/** 하트가 다 찼는데 지금 포인트로 못 바꾸는 이유 — 이때도 간식은 줄 수 있다(성장만 는다). */
enum class BeetHarvestBlock { WEEK, MONTH }

/** ★ 2026-12-25 지금 키우는 비트. [waters]/[waterNeed] = 이 단계(마스터는 다음 감정)에서 준 간식 / 줘야 할 간식 — 더 할 것이 없으면 0. */
data class BeetGrowth(
    val form: BeetForm,
    /** 회원이 지은 이름(없으면 null). */
    val petName: String?,
    val waters: Int,
    val waterNeed: Int,
    val canEvolve: Boolean,
    val choices: List<BeetChoice>,
    /** 마스터만. */
    val emotions: BeetEmotions? = null,
    /** 비트가 부를 이름(없으면 null → 회원님). */
    val owner: String? = null,
    val dexHave: Int = 0,
    val dexTotal: Int = 0,
    /** null = 서버에 간식 표가 없음(그날 미션 뒤 한 번). */
    val snacks: BeetSnacks? = null,
    val harvestBlock: BeetHarvestBlock? = null,
)

/** 이번 주 하루(월~일) — 'yyyy-MM-dd'. */
data class BeetDay(val day: String, val watered: Boolean, val nutrient: Boolean, val harvested: Boolean)

/** ★ 2026-12-17 떨어진 포인트 줍기(GET /benefits 의 pickup). */
data class BenefitPickup(
    val pickedToday: Boolean,
    val todayAmount: Long,
    val bonus: Long,
    val bonusReady: Boolean,
    val tomorrowAmount: Long,
    val maxAmount: Long,
    val streak: Int,
    val reminder: Boolean,
    /** 광고 알림 수신 동의(없으면 true) — false 면 [알림 받기] 대신 "광고 알림 수신 동의 필요" + [알림 설정]. */
    val reminderConsent: Boolean = true,
    /** [알림 설정] 이 여는 앱 경로(서버가 준다). */
    val settingsPath: String = "/notificationSettings",
)
