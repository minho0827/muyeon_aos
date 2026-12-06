package com.muyeon.domain.model.shop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 12-06 쇼핑몰로 나가기 — goUrl 이 있으면 ?ch=aos&from=, 없으면 원래 주소(웹·iOS 와 같은 규칙). */
class ShopOutboundUrlTest {
    private val card = ShopProductCard(55, "a", null, ShopBrandRef(7, "b"), 1000)
    private fun detail(url: String?, go: String?) = ShopProductDetail(card, emptyList(), emptyList(), emptyList(), emptyList(), url, null, go)
    private val go = "https://muyeon.co.kr/api/shop/go/55"

    @Test fun goUrl_있으면_ch_from_붙인다() {
        assertEquals("$go?ch=aos&from=search", detail("https://shop.com/p", go).outboundUrl("search"))
        assertEquals("$go?ch=aos", detail("https://shop.com/p", go).outboundUrl(null))
    }

    @Test fun goUrl_없으면_원래_주소() {
        assertEquals("https://shop.com/p", detail("https://shop.com/p", null).outboundUrl("search"))
    }

    @Test fun 쇼핑몰_주소가_없으면_null() {
        assertNull(detail(null, go).outboundUrl("search"))
    }
}
