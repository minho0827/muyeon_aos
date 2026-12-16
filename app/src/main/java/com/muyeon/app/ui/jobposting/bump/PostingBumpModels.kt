package com.muyeon.app.ui.jobposting.bump

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * ★ 2026-12-17 포인트 3차 — 내 공고 한 줄의 끌어올리기 값(서버 /me/postings/page 항목의 bumpedAt · highlightUntil · canBump · nextBumpAt · bumpCost).
 *   스위치가 꺼져 있으면 서버가 칸을 넣지 않는다 → [from] 이 null → 화면에 아무것도 없다(지금 운영과 같다).
 */
data class PostingBump(
    val bumpedAt: Instant?,
    val highlightUntil: Instant?,
    val canBump: Boolean,
    val nextBumpAt: Instant?,
    val cost: Long,
) {
    /** 지금 24시간 강조 중이면 남은 시간(ms), 아니면 null. */
    fun highlightLeftMs(now: Instant = Instant.now()): Long? =
        highlightUntil?.toEpochMilli()?.minus(now.toEpochMilli())?.takeIf { it > 0 }

    /** 다음 끌어올리기가 오늘(서울 날짜) 안이면 그 시각, 내일 이후·모름이면 null(= "내일 다시"). */
    fun nextToday(now: Instant = Instant.now()): Instant? {
        val n = nextBumpAt ?: return null
        if (!n.isAfter(now)) return null
        return n.takeIf { it.atZone(SEOUL).toLocalDate() == now.atZone(SEOUL).toLocalDate() }
    }

    companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")

        fun from(o: JSONObject): PostingBump? {
            if (!o.has("canBump") && !o.has("bumpCost")) return null
            return PostingBump(
                instant(o, "bumpedAt"), instant(o, "highlightUntil"), o.optBoolean("canBump", false),
                instant(o, "nextBumpAt"), o.optLong("bumpCost", com.muyeon.app.ui.points.PointCosts.cost(com.muyeon.app.ui.points.PointCostTable.POSTING_BUMP)),
            )
        }

        fun instant(o: JSONObject, key: String): Instant? =
            o.optString(key).takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Instant.parse(it) }.getOrNull() }
    }
}

/** ★ 2026-12-17 공고 반려 — 운영 검수에서 내려간 공고(rejectedAt · rejectReason · refunded P). 반려가 아니면 null. */
data class PostingReject(val rejectedAt: Instant?, val reason: String?, val refunded: Long) {
    companion object {
        fun from(o: JSONObject): PostingReject? {
            val at = o.optString("rejectedAt").takeIf { it.isNotBlank() && it != "null" } ?: return null
            return PostingReject(
                runCatching { Instant.parse(at) }.getOrNull(),
                o.optString("rejectReason").takeIf { it.isNotBlank() && it != "null" },
                // 서버는 refunded · refundedPoints 둘 다 준다(같은 값).
                if (o.has("refundedPoints")) o.optLong("refundedPoints") else o.optLong("refunded", 0),
            )
        }
    }
}

/** POST /me/postings/:kind/:id/bump 응답. */
data class BumpResult(val bumpedAt: Instant?, val highlightUntil: Instant?, val nextBumpAt: Instant?, val charged: Long, val balance: Long?)

/** 끌어올릴 공고 하나(시트 · 포인트 부족 뒤 이어 가기). */
data class BumpTarget(val kind: String, val id: Int, val title: String, val cost: Long) : java.io.Serializable {
    /** 서버 경로 조각 — job | sub | casting. */
    val pathKind: String get() = kind.lowercase()
}
