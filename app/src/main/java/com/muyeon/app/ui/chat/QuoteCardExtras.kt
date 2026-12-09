package com.muyeon.app.ui.chat

import org.json.JSONObject

/**
 * ★ 2026-12-09 채팅 견적 카드(QUOTE_CARD)의 홀비 · 수업 길이 · 장소.
 *  새 카드 JSON 에는 칸이 있다. 예전 카드엔 없으니 방의 quoteContext(대표 견적) 값으로 채운다.
 */
data class QuoteCardExtras(val hallFee: String?, val durationMin: Int?, val place: String?) {
    companion object {
        fun from(card: JSONObject, fallback: ChatQuoteContext?): QuoteCardExtras = QuoteCardExtras(
            hallFee = if (card.has("hallFee")) card.str("hallFee") else fallback?.hallFee,
            durationMin = if (card.has("durationMin")) card.num("durationMin") else fallback?.lessonTerms?.durationMin,
            place = if (card.has("place")) card.str("place") else fallback?.lessonTerms?.place,
        )

        private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
        private fun JSONObject.num(k: String): Int? = if (isNull(k)) null else optInt(k, 0).takeIf { it > 0 }
    }
}
