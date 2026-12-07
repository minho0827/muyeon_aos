package com.muyeon.network.dto.scrap

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-07 찜/관심 쇼핑 요약 — /me/scraps BRAND·SHOP_PRODUCT 모양(shop-scrap-summary.service.ts) → LikedItem. */
class ScrapLikesShopTest {
    private val adapter = Moshi.Builder().build().adapter(ScrapEntryDto::class.java)

    @Test fun `브랜드 — 이름·한글명·로고·인증`() {
        val json = """{"targetType":"BRAND","targetId":5,"scrappedAt":"2026-12-07T00:00:00Z",
            "item":{"id":5,"name":"Repetto","nameKo":"레페토","logoUrl":"/api/uploads/view?key=logo.png","verified":true}}"""
        val i = adapter.fromJson(json)!!.toDomain()!!
        assertEquals("BRAND", i.targetType)
        assertEquals(5L, i.targetId)
        assertEquals("Repetto", i.title)
        assertEquals("레페토", i.nameKo)
        assertEquals("/api/uploads/view?key=logo.png", i.image)
        assertTrue(i.verified)
        assertEquals(com.muyeon.domain.model.scrap.ScrapTarget.BRAND, i.target)
    }

    @Test fun `브랜드 — 한글명·로고 없음`() {
        val i = adapter.fromJson("""{"targetType":"BRAND","targetId":6,"item":{"id":6,"name":"Bloch","nameKo":null,"logoUrl":null,"verified":false}}""")!!.toDomain()!!
        assertNull(i.nameKo)
        assertNull(i.image)
        assertFalse(i.verified)
    }

    @Test fun `상품 — 사진·브랜드명·가격·할인·품절`() {
        val json = """{"targetType":"SHOP_PRODUCT","targetId":11,
            "item":{"id":11,"name":"발레 슈즈","thumbnailUrl":"https://cdn/a.jpg","brandId":5,"brandName":"Repetto",
            "price":50000,"salePrice":40000,"discountRate":20,"soldOut":true}}"""
        val i = adapter.fromJson(json)!!.toDomain()!!
        assertEquals("발레 슈즈", i.title)
        assertEquals("https://cdn/a.jpg", i.image)
        assertEquals("Repetto", i.brandName)
        assertEquals(50000, i.price)
        assertEquals(40000, i.salePrice)
        assertEquals(20, i.discountRate)
        assertTrue(i.soldOut)
        assertEquals(com.muyeon.domain.model.scrap.ScrapTarget.SHOP_PRODUCT, i.target)
    }

    @Test fun `상품 — 할인 없음(salePrice null)`() {
        val i = adapter.fromJson("""{"targetType":"SHOP_PRODUCT","targetId":12,"item":{"id":12,"name":"레오타드","thumbnailUrl":null,"brandName":"","price":30000,"salePrice":null,"discountRate":0,"soldOut":false}}""")!!.toDomain()!!
        assertNull(i.salePrice)
        assertEquals(0, i.discountRate)
        assertNull(i.brandName)
        assertFalse(i.soldOut)
    }
}
