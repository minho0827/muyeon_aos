package com.muyeon.app.ui.quote.confirm

import org.json.JSONObject

/**
 * ★ 2026-12-20 이 회원의 견적 확인 — 강사가 남의 레슨 요청 상세를 볼 때 GET /quotes/:id 의 `requesterConfirm`.
 *   없거나 null 이면 카드를 넣지 않는다(서버 스위치 꺼짐 · 예전 서버).
 *
 * @param received   하루 지난 견적 수(기준)
 * @param confirmed  그중 회원이 연 견적 수
 * @param rate       확인률(%) — 기록이 모자라면(3건 미만) null
 * @param medianMinutes 확인까지 걸린 시간 중앙값(분) — 없으면 null
 * @param buckets    확인 시간 5칸(≤10분 · ≤1시간 · ≤6시간 · ≤24시간 · 그 이상)
 * @param chat       채팅 상담으로 이어진 견적 수
 * @param thisRequest 이 요청이 지금까지 받은 견적 수
 * @param platformRate 무용연 전체 확인률(%)
 */
data class RequesterConfirm(
    val received: Int,
    val confirmed: Int,
    val rate: Int?,
    val medianMinutes: Int?,
    val buckets: List<Int>,
    val chat: Int,
    val thisRequest: Int,
    val platformRate: Int,
) {
    /** 확인률이 있다 = 기록 있음 고리. */
    val hasRecord: Boolean get() = rate != null

    /** 반 넘게 확인한다 — 고리 주황 · 두 번째 줄 '보통 ○ 안에'. */
    val usuallyConfirms: Boolean get() = (rate ?: 0) >= 50

    /** 막대 5칸(항상 5개). */
    val bars: List<Int> get() = List(BUCKETS) { buckets.getOrNull(it)?.coerceAtLeast(0) ?: 0 }

    companion object {
        const val BUCKETS = 5

        /** 불러오는 동안 자리만 잡는 값(투명하게 그린다). */
        val PLACEHOLDER = RequesterConfirm(0, 0, null, null, List(BUCKETS) { 0 }, 0, 0, 0)

        /** `requesterConfirm` 객체 → 값. 없거나 모양이 틀리면 null. */
        fun from(o: JSONObject?): RequesterConfirm? {
            if (o == null) return null
            if (!o.has("received")) return null
            fun optInt(key: String): Int? = if (!o.has(key) || o.isNull(key)) null else o.optInt(key)
            val arr = o.optJSONArray("buckets")
            return RequesterConfirm(
                received = o.optInt("received", 0),
                confirmed = o.optInt("confirmed", 0),
                rate = optInt("rate")?.coerceIn(0, 100),
                medianMinutes = optInt("medianMinutes")?.coerceAtLeast(0),
                buckets = List(BUCKETS) { i -> arr?.optInt(i, 0) ?: 0 },
                chat = o.optInt("chat", 0),
                thisRequest = o.optInt("thisRequest", 0),
                platformRate = o.optInt("platformRate", 0).coerceIn(0, 100),
            )
        }

        /** GET /quotes/:id 본문 — 위(`requesterConfirm`) 또는 quote 안. */
        fun fromDetail(root: JSONObject): RequesterConfirm? =
            from(root.optJSONObject("requesterConfirm")) ?: from(root.optJSONObject("quote")?.optJSONObject("requesterConfirm"))
    }
}

/** 확인 시간 중앙값 글자 — 단위 글자는 화면이 strings.xml 에서 넘긴다. */
object RequesterConfirmFormat {
    sealed interface Median {
        data class Minutes(val n: Int) : Median
        data class Hours(val n: Int) : Median
        data object OverDay : Median
        data object None : Median
    }

    fun median(minutes: Int?): Median = when {
        minutes == null -> Median.None
        minutes < 60 -> Median.Minutes(minutes)
        minutes < 1440 -> Median.Hours(minutes / 60)
        else -> Median.OverDay
    }

    /** 가장 큰 칸 번호(모두 0이면 -1). */
    fun peakIndex(bars: List<Int>): Int {
        val max = bars.maxOrNull() ?: 0
        return if (max <= 0) -1 else bars.indexOf(max)
    }

    /** 막대 높이 비율 — 0 이면 6%. */
    fun barFraction(value: Int, max: Int): Float = if (value <= 0 || max <= 0) 0.06f else (value.toFloat() / max).coerceIn(0.06f, 1f)
}
