package com.muyeon.app.ui.quote.price

import androidx.annotation.StringRes
import com.muyeon.app.R
import org.json.JSONObject
import java.util.Locale

/**
 * ★ 2026-12-09 견적 금액 칸 — 단위 칩 · 홀비 · 금액 메모 · 같은 장르 금액 안내.
 *  서버 POST /quotes/:id/responses · PATCH .../responses/:responseId 의 priceUnit · price · hallFee 와 같은 값.
 */

/** 금액 단위 칩 — 서버 priceUnit. 기본 회당. */
enum class PriceUnit(val code: String, @StringRes val chip: Int) {
    PER_SESSION("PER_SESSION", R.string.quote_price_unit_session),
    PER_MONTH("PER_MONTH", R.string.quote_price_unit_month),
    TOTAL("TOTAL", R.string.quote_price_unit_total),
    ;

    companion object {
        val DEFAULT = PER_SESSION
        fun of(code: String?): PriceUnit = entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

/** 홀비 — 포함 · 별도(회원 부담) · 필요 없음(방문 수업·개인 연습실). 고르지 않으면 null(표시 안 함). */
enum class HallFee(val code: String, @StringRes val chip: Int, @StringRes val pill: Int?) {
    INCLUDED("INCLUDED", R.string.quote_hall_fee_included, R.string.quote_hall_fee_pill_included),
    SEPARATE("SEPARATE", R.string.quote_hall_fee_separate, R.string.quote_hall_fee_pill_separate),
    NONE("NONE", R.string.quote_hall_fee_none, null),
    ;

    companion object {
        fun of(code: String?): HallFee? = entries.firstOrNull { it.code == code }

        /** 회원 카드 알약 글자 — 필요 없음·없음(null)은 알약을 안 그린다. */
        @StringRes fun pillOf(code: String?): Int? = of(code)?.pill
    }
}

/** 보내기 본문의 금액 칸. amount null = 금액 없음(협의). */
data class QuotePriceInput(
    val amount: Int?,
    val unit: PriceUnit = PriceUnit.DEFAULT,
    val memo: String = "",
    val hallFee: HallFee? = null,
) {
    fun putInto(body: JSONObject): JSONObject {
        if (amount != null) body.put("priceAmount", amount).put("priceUnit", unit.code)
        memo.trim().takeIf { it.isNotEmpty() }?.let { body.put("price", it.take(MEMO_MAX)) }
        hallFee?.let { body.put("hallFee", it.code) }
        return body
    }

    companion object { const val MEMO_MAX = 40 }
}

/**
 * 서버 price 칸에서 강사가 쓴 메모만 — 메모가 없으면 서버가 금액 표시 글자("회당 50,000원")를 넣어 두므로 그건 메모가 아니다.
 */
object QuotePriceMemo {
    fun of(price: String?, amount: Int?, unit: String?): String? {
        val p = price?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (amount == null) return p
        val won = String.format(Locale.KOREA, "%,d", amount)
        val formatted = setOf(
            "${serverPrefix(unit)}${won}원",
            com.muyeon.app.ui.quote.QuoteUi.priceText(amount, unit, null),
        )
        return p.takeUnless { it in formatted }
    }

    /** 서버 formatPrice 접두(전체는 접두 없음). */
    private fun serverPrefix(unit: String?) = when (unit) { "PER_MONTH" -> "월 "; "TOTAL" -> ""; else -> "회당 " }
}

/** GET /quotes/:id/price-hint → { hint: null | { count, low, high, median } }. 금액은 원, low·high 는 만 원 단위로 내려온다. */
data class QuotePriceHint(val count: Int, val low: Int, val high: Int, val median: Int) {
    /** 만 원 숫자 — 낮은·높은 값이 같으면 하나만. */
    val lowMan: String get() = manwon(low)
    val highMan: String? get() = manwon(high).takeIf { it != lowMan }

    /** "4~5만 원" / "4만 원" — 틀은 strings.xml 에서 받는다. */
    fun rangeText(single: (String) -> String, range: (String, String) -> String): String =
        highMan?.let { range(lowMan, it) } ?: single(lowMan)

    companion object {
        fun parse(text: String?): QuotePriceHint? = runCatching {
            val o = JSONObject(text ?: return null).optJSONObject("hint") ?: return null
            val low = o.optInt("low", 0)
            val high = o.optInt("high", 0)
            if (low <= 0 || high <= 0) null
            else QuotePriceHint(o.optInt("count", 0), low, maxOf(low, high), o.optInt("median", 0))
        }.getOrNull()

        /** 40000 → "4", 45000 → "4.5". */
        fun manwon(won: Int): String {
            val tenths = Math.round(won / 1000.0).toInt()
            return if (tenths % 10 == 0) (tenths / 10).toString() else String.format(Locale.KOREA, "%d.%d", tenths / 10, tenths % 10)
        }
    }
}
