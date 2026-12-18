package com.muyeon.app.ui.points.purchase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-18 3안 구매 띠 문구 — '최대 N% 더 · N원부터'. 틀은 strings.xml 과 같은 글자. */
class PurchaseOfferTest {
    private val sub = "최대 %1\$s%% 더 · %2\$s원부터"
    private val priceOnly = "%1\$s원부터"
    private val sheet = "포인트 구매 · 최대 %1\$s%% 더"

    private fun p(price: Long, points: Long) = PurchaseProduct("P$price", "id.$price", price, points, points - price)
    private val four = listOf(p(1000, 1000), p(3000, 3300), p(10000, 11500), p(30000, 36000))

    @Test fun 상품4개_최대20퍼센트_1000원부터() {
        val o = PurchaseOffer.of(four)!!
        assertEquals(20L, o.maxBonusPercent)
        assertEquals(1000L, o.minPrice)
        assertEquals("최대 20% 더 · 1,000원부터", PurchaseOffer.bandSub(o, sub, priceOnly))
        assertEquals("포인트 구매 · 최대 20% 더", PurchaseOffer.sheetLabel(o, sheet, "포인트 구매"))
    }

    @Test fun 순서상관없음_반올림() {
        // 3000 → 3350 = 11.67% → 12, 10000 → 11100 = 11%, 가장 싼 가격은 뒤에 있어도.
        val o = PurchaseOffer.of(listOf(p(10000, 11100), p(3000, 3350), p(5500, 5500)))!!
        assertEquals(12L, o.maxBonusPercent)
        assertEquals("최대 12% 더 · 3,000원부터", PurchaseOffer.bandSub(o, sub, priceOnly))
    }

    @Test fun 보너스없으면_가격만_시트는포인트구매() {
        val o = PurchaseOffer.of(listOf(p(1000, 1000), p(55000, 55000)))!!
        assertEquals(0L, o.maxBonusPercent)
        assertEquals("1,000원부터", PurchaseOffer.bandSub(o, sub, priceOnly))
        assertEquals("포인트 구매", PurchaseOffer.sheetLabel(o, sheet, "포인트 구매"))
    }

    @Test fun 빈목록_null_시트는포인트구매() {
        assertNull(PurchaseOffer.of(emptyList()))
        assertEquals("포인트 구매", PurchaseOffer.sheetLabel(null, sheet, "포인트 구매"))
    }
}
