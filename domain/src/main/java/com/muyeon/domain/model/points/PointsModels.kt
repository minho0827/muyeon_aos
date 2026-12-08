package com.muyeon.domain.model.points

/**
 * ★ 2026-12-08 포인트 1단계 — 서버 /points/me · /points/history · /points/rules 의 앱 모델.
 *   서버 스위치가 꺼져 있으면 [enabled] = false 이고 나머지 값은 0·null 이다(화면은 '준비 중').
 */
data class PointsSummary(
    val enabled: Boolean,
    val earn: Boolean = false,
    val spend: Boolean = false,
    val balance: Long = 0,
    val totalEarned: Long = 0,
    val totalSpent: Long = 0,
    val totalExpired: Long = 0,
    /** 갚을 포인트(회수로 생긴 빚). 0 이면 없음. */
    val debt: Long = 0,
    val expiringSoon: PointsExpiring? = null,
)

/** 곧 소멸될 포인트 — [dateIso] 는 서버 ISO(UTC) 문자열 그대로. */
data class PointsExpiring(val amount: Long, val dateIso: String)

/** 내역 한 줄. [amount] 는 + 적립 / − 사용·소멸. 시각은 서버 ISO(UTC) 문자열 그대로. */
data class PointEntry(
    val id: Long,
    val amount: Long,
    val reason: String,
    val balanceAfter: Long,
    val expiresAtIso: String?,
    val createdAtIso: String,
)

/** 내역 한 쪽 — 서버가 꺼져 있으면 [enabled] = false. */
data class PointsHistoryPage(val enabled: Boolean, val items: List<PointEntry>, val nextCursor: String?)

/** 이용 안내 숫자표. [maxRate] 는 0~1(결제 금액 중 쓸 수 있는 비율). */
data class PointsRules(
    val enabled: Boolean,
    val earn: Boolean = false,
    val spend: Boolean = false,
    val expiryYears: Int = 0,
    val minBalance: Long = 0,
    val unit: Long = 0,
    val maxRate: Double = 0.0,
)

/** 내역 칩 — [code] 는 서버 type 값(전체는 보내지 않음). */
enum class PointsHistoryType(val code: String?) {
    ALL(null), EARN("earn"), SPEND("spend"), EXPIRE("expire");

    companion object {
        fun fromName(name: String?): PointsHistoryType = entries.firstOrNull { it.name == name } ?: ALL
    }
}
