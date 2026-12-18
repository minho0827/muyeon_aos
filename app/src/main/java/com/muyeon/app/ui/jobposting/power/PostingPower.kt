package com.muyeon.app.ui.jobposting.power

import com.muyeon.domain.model.recruit.PowerStyle
import org.json.JSONObject
import java.time.Instant

/**
 * ★ 2026-12-18 내 공고 채용 줄의 파워 값(서버 /me/postings/page 항목의 powerUntil · powerStyle · powerActive · canPower · powerCost).
 *   스위치 꺼짐이면 서버가 칸을 넣지 않는다 → [from] null → 화면에 아무것도 없다.
 */
data class PostingPower(
    val until: Instant?,
    val style: PowerStyle?,
    val active: Boolean,
    val canPower: Boolean,
    val cost: Long,
) {
    /** 지금 파워 중 — 끝나는 시각이 있으면 시각으로(화면을 켜 둔 채 끝나도 바로 바뀐다). */
    fun activeAt(now: Instant = Instant.now()): Boolean = until?.isAfter(now) ?: active

    /** 끝난 파워 — [다시 올리기]를 보인다(공개 중 + 파워 끝남 = 서버 canPower). 한 번도 안 올린 공고는 안 보인다. */
    fun canRepost(now: Instant = Instant.now()): Boolean = canPower && until != null && !activeAt(now)

    companion object {
        fun from(o: JSONObject): PostingPower? {
            if (o.optString("kind").ifEmpty { "JOB" } != "JOB") return null
            if (!o.has("canPower") && !o.has("powerCost") && !o.has("powerUntil")) return null
            return PostingPower(
                PowerTime.parse(o.optString("powerUntil")),
                o.optJSONObject("powerStyle")?.let { PowerStyle.fromRaw(it.toStringMap()) },
                o.optBoolean("powerActive", false),
                o.optBoolean("canPower", false),
                o.optLong("powerCost", com.muyeon.app.ui.points.PointCosts.cost(com.muyeon.app.ui.points.PointCostTable.POSTING_POWER)),
            )
        }
    }
}

/** 스타일 시트 하나의 대상(회전 · 프로세스 종료 뒤에도 그대로 — Serializable). [repost] true = 다시 올리기 300P, false = 스타일 바꾸기(무료). */
data class PowerTarget(
    val id: Int,
    val title: String,
    val genre: String?,
    val region: String?,
    val days: String?,
    val cost: Long,
    val repost: Boolean,
    val style: HashMap<String, String?>,
) : java.io.Serializable {
    val powerStyle: PowerStyle get() = PowerStyle.fromMap(style)

    companion object {
        fun of(id: Int, title: String, genre: String?, region: String?, days: String?, cost: Long, repost: Boolean, style: PowerStyle?) =
            PowerTarget(id, title, genre, region, days, cost, repost, HashMap((style ?: PowerStyle.DEFAULT).toFullMap()))
    }
}
