package com.muyeon.app.ui.points.purchase

import com.muyeon.app.ui.points.PointsFormat
import kotlin.math.roundToLong

/**
 * ★ 2026-12-18 3안 구매 띠 — 서버 상품 목록에서 '최대 N% 더' · 'N원부터' 숫자를 고른다(순수 함수, 단위 시험: PurchaseOfferTest).
 *   [maxBonusPercent] = 상품마다 round(bonus / price × 100) 중 가장 큰 값. [minPrice] = 가장 싼 가격.
 */
data class PurchaseOffer(val maxBonusPercent: Long, val minPrice: Long) {
    companion object {
        fun of(products: List<PurchaseProduct>): PurchaseOffer? {
            val list = products.filter { it.price > 0 }
            if (list.isEmpty()) return null
            val pct = list.maxOf { p -> if (p.bonus <= 0) 0L else (p.bonus.toDouble() / p.price * 100).roundToLong() }
            return PurchaseOffer(pct, list.minOf { it.price })
        }

        /** 띠 둘째 줄 — "최대 20% 더 · 1,000원부터"(보너스 0 이면 "1,000원부터"). 틀은 strings.xml. */
        fun bandSub(offer: PurchaseOffer, bonusTemplate: String, priceOnlyTemplate: String): String {
            val price = PointsFormat.number(offer.minPrice)
            return if (offer.maxBonusPercent > 0) String.format(bonusTemplate, offer.maxBonusPercent.toString(), price)
            else String.format(priceOnlyTemplate, price)
        }

        /** 부족 시트 버튼 — "포인트 구매 · 최대 20% 더"(보너스 0 · 모름이면 "포인트 구매"). */
        fun sheetLabel(offer: PurchaseOffer?, bonusTemplate: String, plain: String): String =
            if (offer != null && offer.maxBonusPercent > 0) String.format(bonusTemplate, offer.maxBonusPercent.toString()) else plain
    }
}
