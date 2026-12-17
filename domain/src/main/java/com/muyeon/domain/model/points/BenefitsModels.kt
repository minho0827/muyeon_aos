package com.muyeon.domain.model.points

/**
 * ★ 2026-12-08 포인트 2단계 혜택 — 서버 GET /benefits · POST /benefits/:code/consent · claim · POST /style/posts/:id/view-confirm.
 *   서버 스위치가 꺼져 있으면 [BenefitsInfo.enabled] = false(혜택 진입점을 모두 숨긴다).
 */
data class BenefitsInfo(
    val enabled: Boolean,
    val earn: Boolean = false,
    val spend: Boolean = false,
    val balance: Long = 0,
    val events: List<BenefitEvent> = emptyList(),
    /** ★ 2026-12-16 2차 — 미션 목록(서버가 안 주면 빈 목록 = 1차 화면 그대로). */
    val missions: List<BenefitMission> = emptyList(),
    val attendance: BenefitAttendance? = null,
    val draw: BenefitDraw? = null,
    /** ★ 2026-12-17 포인트 계속 모으기 A안 — 비트 키우기(스위치 꺼짐 = null). */
    val beet: BenefitBeet? = null,
    /** ★ 2026-12-17 떨어진 포인트 줍기(스위치 꺼짐 = null). */
    val pickup: BenefitPickup? = null,
    /** ★ 2026-12-18 '포인트 쓰는 곳' 줄 스위치 — 서버가 true 를 줄 때만 보인다(없거나 false = 줄 숨김). */
    val showSpend: Boolean = false,
)

/** 이벤트 한 줄. 시각은 서버 ISO(UTC) 문자열 그대로. */
data class BenefitEvent(
    val code: String,
    val title: String,
    val subtitle: String?,
    /** 1회 지급 포인트. */
    val amount: Long,
    val state: BenefitState,
    /** [state] 가 UNAVAILABLE 일 때만. */
    val ineligibleReason: BenefitIneligibleReason?,
    /** 지금 받을 수 있는 포인트. */
    val claimable: Long,
    val claimByIso: String?,
    val todayTotal: Long,
    val dailyCap: Long,
    val total: Long,
    val userCap: Long,
    val endsAtIso: String?,
) {
    companion object {
        /** 스타일 글 보기 이벤트 코드. */
        const val CODE_STYLE_VIEW = "style_view"
    }
}

/** 이벤트 상태 — 모르는 값은 PROGRESS(보러가기). */
enum class BenefitState(val code: String) {
    CONSENT("consent"), CLAIM("claim"), PROGRESS("progress"), DONE("done"), UNAVAILABLE("unavailable");

    companion object {
        fun from(code: String?): BenefitState = entries.firstOrNull { it.code == code } ?: PROGRESS
    }
}

/** 참여 못 하는 까닭 — 모르는 값은 EXCLUDED(참여 대상 아님). */
enum class BenefitIneligibleReason(val code: String) {
    IDENTITY("identity"), AGE("age"), STATUS("status"), EXCLUDED("excluded");

    companion object {
        fun from(code: String?): BenefitIneligibleReason? =
            if (code.isNullOrBlank()) null else entries.firstOrNull { it.code == code } ?: EXCLUDED
    }
}

/** 참여 동의 결과 — 동의됨 · 참여 대상 아님(400 POINT_EVENT_INELIGIBLE) · 이벤트 종료(404). */
sealed interface BenefitConsentResult {
    data object Agreed : BenefitConsentResult
    data class Ineligible(val reason: BenefitIneligibleReason) : BenefitConsentResult
    data object Closed : BenefitConsentResult
}

/** 받기 결과 — [claimed] 0 이고 [budgetOut] 이면 예산 소진. [balance] 는 받은 뒤 잔액. */
data class BenefitClaim(val claimed: Long, val count: Int, val budgetOut: Boolean, val balance: Long?)

/** 스타일 글 5초 보기 확인 결과 — PENDING 일 때만 [amount](받을 포인트)를 알린다. 나머지는 조용히. */
data class StyleViewConfirm(val status: StyleViewConfirmStatus, val amount: Long?)

enum class StyleViewConfirmStatus(val code: String) {
    PENDING("pending"), OFF("off"), BUDGET("budget"), CONSENT("consent"), INELIGIBLE("ineligible"),
    NOT_OPENED("not_opened"), EARLY("early"), STALE("stale"), ALREADY("already"), DAILY_CAP("daily_cap"), USER_CAP("user_cap"),
    UNKNOWN("");

    companion object {
        fun from(code: String?): StyleViewConfirmStatus = entries.firstOrNull { it.code == code && it != UNKNOWN } ?: UNKNOWN
    }
}
