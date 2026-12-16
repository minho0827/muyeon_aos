package com.muyeon.app.ui.quote.boost

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/** ★ 2026-12-17 요청 상세 위 칸 — 알림 받은 강사님 n명 · 본 강사님 m명. notifiedCount 가 없으면 null(줄 숨김). */
data class QuoteStats(val notified: Int, val seen: Int?) {
    companion object {
        fun from(o: JSONObject?): QuoteStats? {
            if (o == null || !o.has("notifiedCount") || o.isNull("notifiedCount")) return null
            return QuoteStats(o.optInt("notifiedCount"), if (o.has("seenCount") && !o.isNull("seenCount")) o.optInt("seenCount") else null)
        }
    }
}

/** 넓힐 조건 — 넓히기만(지역 추가 · 전국 · 성별 무관 · 비슷한 장르). */
data class ResendOptions(
    val regions: List<String> = emptyList(),
    val nationwide: Boolean = false,
    val genderAny: Boolean = false,
    val similarGenres: Boolean = false,
) : java.io.Serializable {
    val widened: Boolean get() = nationwide || regions.isNotEmpty() || genderAny || similarGenres

    fun toggleRegion(sido: String) = copy(regions = if (sido in regions) regions - sido else regions + sido)

    /** GET 미리 세기 쿼리 — 고른 것만. */
    fun query(): String = buildList {
        if (regions.isNotEmpty() && !nationwide) add("regions=" + java.net.URLEncoder.encode(regions.joinToString(","), "UTF-8"))
        if (nationwide) add("nationwide=true")
        if (genderAny) add("genderAny=true")
        if (similarGenres) add("similarGenres=true")
    }.joinToString("&")

    fun body(): JSONObject = JSONObject().apply {
        if (regions.isNotEmpty() && !nationwide) put("regions", org.json.JSONArray(regions))
        if (nationwide) put("nationwide", true)
        if (genderAny) put("genderAny", true)
        if (similarGenres) put("similarGenres", true)
    }

    companion object {
        /** 시·도 순서 — 서울 먼저(레슨 요청 지역 고르기와 같은 순서). 서버에 그대로 보내는 값. */
        val SIDO = listOf("서울", "경기", "인천", "부산", "대구", "광주", "대전", "울산", "세종", "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주")

        /** 요청 지역("서울 강남구")의 시·도 — 이미 받은 지역이라 칩에서 뺀다. */
        fun sidoOf(region: String?): String? = region?.trim()?.split(" ")?.firstOrNull()?.let { first -> SIDO.firstOrNull { first.startsWith(it) } }
    }
}

/** GET /quotes/:id/resend/preview → 새로 받을 사람 수(보내지 않고 세기만). */
data class ResendPreview(val newRecipients: Int, val cost: Long, val left: Int, val nextAt: Instant?, val stats: QuoteStats? = null)

/** POST /quotes/:id/resend. */
data class ResendResult(val sent: Int, val charged: Long, val balance: Long?, val left: Int?, val message: String? = null)

/** POST /quotes/:id/remind(2차). */
data class RemindResult(val sent: Int, val charged: Long)

/** 위 칸 버튼 두 개의 바탕 — 남은 다시 보내기 횟수 · 다음 가능 시각 · 금액. */
data class QuoteBoostInfo(val left: Int, val nextAt: Instant?, val cost: Long, val stats: QuoteStats? = null) {
    fun waiting(now: Instant = Instant.now()): Boolean = nextAt?.isAfter(now) == true
    val usedUp: Boolean get() = left <= 0

    companion object {
        /** 2차 금액표(point-features.rules REMIND) — 서버가 금액을 따로 주지 않아 같은 값. */
        const val REMIND_COST = 100L
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")

        /** 오늘(서울) 다 쓰면 다음 날 0시. */
        fun nextSeoulMidnight(now: Instant = Instant.now()): Instant =
            now.atZone(SEOUL).toLocalDate().plusDays(1).atStartOfDay(SEOUL).toInstant()
    }
}
