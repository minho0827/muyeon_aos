package com.muyeon.network.dto.points

import com.muyeon.domain.model.points.PointEntry
import com.muyeon.domain.model.points.PointsExpiring
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.squareup.moshi.JsonClass

/**
 * ★ 2026-12-08 GET /points/me — 칸은 전부 `?`.
 *   ★ 2026-12-18 enabled·earn·spend 는 받지 않는다(포인트 상시). 숫자 칸은 [Any] 로 받아 숫자 · 글자 · true/false 어느 모양이 와도
 *   읽기가 실패하지 않게 한다(debt 가 true/false 로 와서 화면 전체가 비었던 일).
 */
@JsonClass(generateAdapter = true)
data class PointsMeDto(
    val balance: Any? = null,
    val totalEarned: Any? = null,
    val totalSpent: Any? = null,
    val totalExpired: Any? = null,
    val debt: Any? = null,
    val expiringSoon: Any? = null,
) {
    fun toDomain(): PointsSummary = PointsSummary(
        balance = looseLong(balance),
        totalEarned = looseLong(totalEarned),
        totalSpent = looseLong(totalSpent),
        totalExpired = looseLong(totalExpired),
        debt = looseLong(debt).coerceAtLeast(0),
        expiringSoon = (expiringSoon as? Map<*, *>)?.let { m ->
            PointsExpiringDto(amount = looseLong(m["amount"]).takeIf { m["amount"] != null }, date = m["date"] as? String).toDomain()
        },
    )
}

/** 숫자 · 숫자 글자 → Long. true/false · 그 밖은 0(★ 12-18 debt true/false 로 /points/me 읽기 실패 막기). */
internal fun looseLong(v: Any?): Long = when (v) {
    is Number -> v.toLong()
    is String -> v.trim().toDoubleOrNull()?.toLong() ?: 0L
    else -> 0L
}

@JsonClass(generateAdapter = true)
data class PointsExpiringDto(val amount: Long? = null, val date: String? = null) {
    /** 금액이 0 이하이거나 날짜가 없으면 보이지 않는다. */
    fun toDomain(): PointsExpiring? {
        val a = amount ?: return null
        val d = date?.takeIf { it.isNotBlank() } ?: return null
        return if (a > 0) PointsExpiring(a, d) else null
    }
}

/** GET /points/history. */
@JsonClass(generateAdapter = true)
data class PointsHistoryDto(
    val items: List<PointEntryDto>? = null,
    val nextCursor: Long? = null,
) {
    fun toDomain(): PointsHistoryPage = PointsHistoryPage(
        items = items.orEmpty().mapNotNull { it.toDomain() },
        nextCursor = nextCursor?.toString(),
    )
}

@JsonClass(generateAdapter = true)
data class PointEntryDto(
    val id: Long? = null,
    val amount: Long? = null,
    val reason: String? = null,
    val balanceAfter: Long? = null,
    val expiresAt: String? = null,
    val createdAt: String? = null,
) {
    /** id·시각이 없는 줄은 버린다. */
    fun toDomain(): PointEntry? {
        val i = id ?: return null
        val at = createdAt?.takeIf { it.isNotBlank() } ?: return null
        return PointEntry(i, amount ?: 0, reason.orEmpty(), balanceAfter ?: 0, expiresAt?.takeIf { it.isNotBlank() }, at)
    }
}

/** GET /points/rules. */
@JsonClass(generateAdapter = true)
data class PointsRulesDto(
    val expiryYears: Int? = null,
    val minBalance: Long? = null,
    val unit: Long? = null,
    val maxRate: Double? = null,
) {
    fun toDomain(): PointsRules = PointsRules(
        expiryYears = expiryYears ?: 1,
        minBalance = minBalance ?: 1000,
        unit = unit ?: 100,
        maxRate = maxRate ?: 0.5,
    )
}
