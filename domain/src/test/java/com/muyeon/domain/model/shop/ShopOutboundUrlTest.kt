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

    @Test fun 카드를_누르면_쇼핑몰로_안내_글자() {
        val g = "$go?mall=%EB%AC%B4%EC%8B%A0%EC%82%AC%20%EA%B3%B5%EC%8B%9D%EB%AA%B0"
        val url = card.copy(goUrl = g).outboundUrl("category")!!
        assertEquals("$g&ch=aos&from=category", url)
        assertEquals("무신사 공식몰", com.muyeon.domain.model.style.StyleOutlink.mallLabel(url))
        assertEquals("무신사 공식몰", com.muyeon.domain.model.style.StyleOutlink.mallLabel(com.muyeon.domain.model.style.StyleOutlink.openUrl(g, "")!!))
        assertNull(card.outboundUrl("category"))
        assertNull(com.muyeon.domain.model.style.StyleOutlink.mallLabel("https://shop.com/go/1?mall=x"))
    }

    @Test fun 쇼핑몰_주소가_없으면_null() {
        assertNull(detail(null, go).outboundUrl("search"))
    }
}
