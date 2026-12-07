package com.muyeon.domain.model.shop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-07 내 브랜드 정보 — 인스타그램 아이디 읽기 · 자사몰 주소 검사(서버와 같은 규칙). */
class ShopBrandProfileRulesTest {
    private fun ig(s: String?) = ShopBrandProfileRules.instagramHandle(s)

    @Test fun 인스타그램_아이디_여러_모양을_받는다() {
        assertEquals("muyeon", ig("muyeon"))
        assertEquals("muyeon.official", ig(" @muyeon.official "))
        assertEquals("muyeon_1", ig("instagram.com/muyeon_1"))
        assertEquals("Muyeon", ig("https://www.instagram.com/Muyeon/?hl=ko"))
        assertEquals("muyeon", ig("http://instagram.com/@muyeon#top"))
        assertEquals("muyeon", ig("m.instagram.com/muyeon/"))
    }

    @Test fun 인스타그램_빈_값은_지우기() {
        assertEquals("", ig(""))
        assertEquals("", ig("   "))
        assertEquals("", ig(null))
    }

    @Test fun 인스타그램_틀린_값은_null() {
        assertNull(ig("@"))
        assertNull(ig("한글아이디"))
        assertNull(ig("a".repeat(31)))
        assertNull(ig("https://example.com/muyeon"))
        assertNull(ig("instagram.com/"))
        assertNull(ig("my id"))
    }

    @Test fun 자사몰_주소() {
        assertTrue(ShopBrandProfileRules.isValidShopUrl(""))
        assertTrue(ShopBrandProfileRules.isValidShopUrl("https://shop.example.com/a?b=1"))
        assertTrue(ShopBrandProfileRules.isValidShopUrl(" HTTP://shop.example.com "))
        assertFalse(ShopBrandProfileRules.isValidShopUrl("www.example.com"))
        assertFalse(ShopBrandProfileRules.isValidShopUrl("javascript:alert(1)"))
        assertFalse(ShopBrandProfileRules.isValidShopUrl("https://"))
        assertFalse(ShopBrandProfileRules.isValidShopUrl("https://a.com/" + "x".repeat(1000)))
    }
}
