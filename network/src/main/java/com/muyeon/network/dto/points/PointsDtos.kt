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
    // ★ 2026-12-19 무엇에 썼는지 — 모양이 달라도 읽기가 실패하지 않게 [Any] 로 받는다.
    val refId: Any? = null,
    val meta: Any? = null,
    val feature: Any? = null,
) {
    /** id·시각이 없는 줄은 버린다. */
    fun toDomain(): PointEntry? {
        val i = id ?: return null
        val at = createdAt?.takeIf { it.isNotBlank() } ?: return null
        return PointEntry(
            i, amount ?: 0, reason.orEmpty(), balanceAfter ?: 0, expiresAt?.takeIf { it.isNotBlank() }, at,
            feature = pointFeatureKey(feature, meta, refId),
        )
    }
}

private val FEATURE_KEY = Regex("^[A-Z][A-Z0-9_]*$")
private val META_FEATURE = Regex("\"feature\"\\s*:\\s*\"([A-Za-z0-9_]+)\"")

/**
 * ★ 2026-12-19 기능 키 고르기 — feature 칸 → meta.feature(객체 또는 JSON 글자) → ref_id 의 ':' 앞(QUOTE_SEND:173).
 *   키 모양(대문자·숫자·_)이 아니면 버린다.
 */
internal fun pointFeatureKey(feature: Any?, meta: Any?, refId: Any?): String? {
    fun clean(v: Any?): String? = (v as? String)?.trim()?.takeIf { FEATURE_KEY.matches(it) }
    clean(feature)?.let { return it }
    val fromMeta = when (meta) {
        is Map<*, *> -> clean(meta["feature"])
        is String -> META_FEATURE.find(meta)?.groupValues?.get(1)?.let(::clean)
        else -> null
    }
    if (fromMeta != null) return fromMeta
    val ref = (refId as? String) ?: return null
    return clean(ref.substringBefore(':', missingDelimiterValue = ""))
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
