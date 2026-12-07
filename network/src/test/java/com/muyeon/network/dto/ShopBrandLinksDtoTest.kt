package com.muyeon.network.dto

import com.muyeon.network.dto.shop.ShopBrandDetailDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-07 브랜드 상세 자사몰 · 인스타그램 — http(s) 주소만, 아이디는 "@" 떼고 영문·숫자·"."·"_" 1~30자만. 옛 서버(칸 없음)면 null. */
class ShopBrandLinksDtoTest {
    private val adapter = Moshi.Builder().build().adapter(ShopBrandDetailDto::class.java)
    private fun decode(extra: String) = adapter.fromJson("""{"id":5,"name":"P"$extra}""")!!.toDomain()!!

    @Test fun `주소 · 아이디가 맞으면 쓴다`() {
        val d = decode(""","shopUrl":" https://pointe.example.com/shop ","instagram":" @muyeon.official """")
        assertEquals("https://pointe.example.com/shop", d.shopUrl)
        assertEquals("muyeon.official", d.instagram)
        assertEquals("https://www.instagram.com/muyeon.official/", d.instagramUrl)
    }

    @Test fun `옛 서버 · 틀린 값이면 버튼을 숨긴다(null)`() {
        val old = decode("")
        assertNull(old.shopUrl); assertNull(old.instagram); assertNull(old.instagramUrl)
        val bad = decode(""","shopUrl":"javascript:alert(1)","instagram":"https://instagram.com/x"""")
        assertNull(bad.shopUrl); assertNull(bad.instagram)
        assertNull(decode(""","shopUrl":"www.example.com","instagram":"한글아이디"""").shopUrl)
        assertNull(decode(""","instagram":"a1234567890123456789012345678901"""").instagram)
        assertNull(decode(""","instagram":"@"""").instagram)
    }
}
