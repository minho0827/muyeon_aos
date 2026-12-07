package com.muyeon.network.dto

import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.network.dto.shop.ShopBrandProfileBody
import com.muyeon.network.dto.shop.ShopBrandProfileDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-07 내 브랜드 정보 — 응답 읽기(빈 글자 = null) · PUT 몸은 여섯 칸을 언제나 보낸다(빈 값 = 지우기, name 없음). */
class ShopBrandProfileDtoTest {
    private val moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(ShopBrandProfileDto::class.java)

    @Test fun `응답 — 값은 그대로, 빈 글자 · null 은 null`() {
        val p = adapter.fromJson(
            """{"id":3,"name":"Adagio","nameKo":" 아다지오 ","logoUrl":"/api/uploads/view?key=a","story":"첫 줄\n둘째 줄","bannerUrl":"","shopUrl":null,"instagram":"@adagio.ballet"}""",
        )!!.toDomain()!!
        assertEquals(3L, p.id)
        assertEquals("Adagio", p.name)
        assertEquals("아다지오", p.nameKo)
        assertEquals("/api/uploads/view?key=a", p.logoUrl)
        assertEquals("첫 줄\n둘째 줄", p.story)
        assertNull(p.bannerUrl)
        assertNull(p.shopUrl)
        assertEquals("adagio.ballet", p.instagram)
    }

    @Test fun `응답 — id 가 없으면 못 읽음 · 칸이 없어도 된다`() {
        assertNull(adapter.fromJson("""{"name":"x"}""")!!.toDomain())
        val p = adapter.fromJson("""{"id":1}""")!!.toDomain()!!
        assertEquals("", p.name); assertNull(p.nameKo); assertNull(p.story); assertNull(p.instagram)
    }

    @Test fun `PUT 몸 — 여섯 칸 모두, 빈 값은 빈 글자, name 은 안 보낸다`() {
        val json = moshi.adapter(ShopBrandProfileBody::class.java).toJson(
            ShopBrandProfileBody.of(ShopBrandProfile(id = 3, name = "Adagio", nameKo = " 아다지오 ", logoUrl = null, story = null, bannerUrl = "/api/uploads/view?key=b", shopUrl = "https://a.com", instagram = null)),
        )
        listOf("nameKo", "story", "logoUrl", "bannerUrl", "shopUrl", "instagram").forEach { assertTrue(it, json.contains("\"$it\":")) }
        assertTrue(json.contains("\"nameKo\":\"아다지오\""))
        assertTrue(json.contains("\"logoUrl\":\"\""))
        assertTrue(json.contains("\"instagram\":\"\""))
        assertTrue(!json.contains("\"name\":"))
        assertTrue(!json.contains("\"id\":"))
    }
}
