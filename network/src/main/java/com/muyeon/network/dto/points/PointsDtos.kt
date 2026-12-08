package com.muyeon.network.dto.points

import com.muyeon.domain.model.points.PointEntry
import com.muyeon.domain.model.points.PointsExpiring
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.squareup.moshi.JsonClass

/** ★ 2026-12-08 GET /points/me — 꺼져 있으면 enabled·earn·spend 만 온다(나머지 칸은 전부 `?`). */
@JsonClass(generateAdapter = true)
data class PointsMeDto(
    val enabled: Boolean? = null,
    val earn: Boolean? = null,
    val spend: Boolean? = null,
    val balance: Long? = null,
    val totalEarned: Long? = null,
    val totalSpent: Long? = null,
    val totalExpired: Long? = null,
    val debt: Long? = null,
    val expiringSoon: PointsExpiringDto? = null,
) {
    fun toDomain(): PointsSummary = PointsSummary(
        enabled = enabled == true,
        earn = earn == true,
        spend = spend == true,
        balance = balance ?: 0,
        totalEarned = totalEarned ?: 0,
        totalSpent = totalSpent ?: 0,
        totalExpired = totalExpired ?: 0,
        debt = (debt ?: 0).coerceAtLeast(0),
        expiringSoon = expiringSoon?.toDomain(),
    )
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
    val enabled: Boolean? = null,
    val items: List<PointEntryDto>? = null,
    val nextCursor: Long? = null,
) {
    fun toDomain(): PointsHistoryPage = PointsHistoryPage(
        enabled = enabled == true,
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
    val enabled: Boolean? = null,
    val earn: Boolean? = null,
    val spend: Boolean? = null,
    val expiryYears: Int? = null,
    val minBalance: Long? = null,
    val unit: Long? = null,
    val maxRate: Double? = null,
) {
    fun toDomain(): PointsRules = PointsRules(
        enabled = enabled == true,
        earn = earn == true,
        spend = spend == true,
        expiryYears = expiryYears ?: 1,
        minBalance = minBalance ?: 1000,
        unit = unit ?: 100,
        maxRate = maxRate ?: 0.5,
    )
}
