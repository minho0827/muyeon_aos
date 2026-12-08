package com.muyeon.app.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 브리지 share — 무용연 주소만 · 본문 모양. */
class WebShareTest {
    @Test fun `무용연 주소만 허용`() {
        assertTrue(WebShare.isAllowedUrl("https://muyeon.co.kr/i/AB3DEF"))
        assertTrue(WebShare.isAllowedUrl("https://www.muyeon.co.kr/i/AB3DEF"))
        assertTrue(WebShare.isAllowedUrl("https://muyeon.co.kr"))
        assertTrue(WebShare.isAllowedUrl("https://muyeon.co.kr?x=1"))
        assertFalse(WebShare.isAllowedUrl("http://muyeon.co.kr/i/AB3DEF"))
        assertFalse(WebShare.isAllowedUrl("https://muyeon.co.kr.evil.com/i/AB3DEF"))
        assertFalse(WebShare.isAllowedUrl("https://evil.com/?u=https://muyeon.co.kr"))
        assertFalse(WebShare.isAllowedUrl("https://m.muyeon.co.kr/x"))
        assertFalse(WebShare.isAllowedUrl(""))
        assertFalse(WebShare.isAllowedUrl(null))
    }

    @Test fun `본문 — 문구 + 주소`() {
        val u = "https://muyeon.co.kr/i/AB3DEF"
        assertEquals("무용연 초대\n$u", WebShare.message("무용연 초대", u))
        assertEquals(u, WebShare.message("", u))
        assertEquals(u, WebShare.message(null, u))
        assertEquals("초대 $u", WebShare.message("초대 $u", u))
        assertNull(WebShare.message("초대", "https://evil.com"))
    }
}
