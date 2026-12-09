package com.muyeon.app.ui.quote.price

import com.muyeon.app.ui.common.NativeHttp

/**
 * ★ 2026-12-09 같은 장르 금액 안내 — GET /quotes/:id/price-hint.
 *  실패·5건 미만(null)이면 null — 화면은 안내 줄을 숨긴다. Koin(appModule) 이 하나만 만든다.
 */
class QuotePriceHintApi(private val http: NativeHttp) {
    suspend fun hint(quoteId: Int): QuotePriceHint? =
        http.get("/quotes/$quoteId/price-hint").getOrNull()?.let(QuotePriceHint::parse)
}
