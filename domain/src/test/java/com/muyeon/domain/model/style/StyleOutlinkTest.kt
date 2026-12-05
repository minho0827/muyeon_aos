package com.muyeon.domain.model.style

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class StyleOutlinkTest {
    @Test fun goUrl_있으면_ch_붙여_연다() {
        assertEquals("https://muyeon.co.kr/api/style/go/12?ch=aos", StyleOutlink.openUrl("https://muyeon.co.kr/api/style/go/12", "https://shop.com/p"))
    }

    @Test fun ch_가_이미_있으면_바꾼다() {
        assertEquals("https://a.kr/go/1?x=1&ch=aos", StyleOutlink.openUrl("https://a.kr/go/1?ch=web&x=1", "x"))
    }

    @Test fun goUrl_없거나_https_아니면_원래_주소() {
        assertEquals("https://shop.com/p", StyleOutlink.openUrl(null, "shop.com/p"))
        assertEquals("https://shop.com/p", StyleOutlink.openUrl("http://a.kr/go/1", "https://shop.com/p"))
        assertEquals("https://shop.com/p", StyleOutlink.openUrl("  ", "https://shop.com/p"))
        assertNull(StyleOutlink.openUrl(null, " "))
    }

    @Test fun 태그_모델이_goUrl을_쓴다() {
        val t = StyleTag(id = 1, name = null, brand = null, url = "https://shop.com", x = 0f, y = 0f, goUrl = "https://m.kr/style/go/1", sponsored = true)
        assertEquals("https://m.kr/style/go/1?ch=aos", t.openUrl)
        val old = StyleTag(id = 1, name = null, brand = null, url = "https://shop.com", x = 0f, y = 0f)
        assertEquals("https://shop.com", old.openUrl)
        assertFalse(old.sponsored)
    }
}
