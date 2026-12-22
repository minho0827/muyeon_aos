package com.muyeon.network.dto

import com.muyeon.domain.model.shop.ShopBenefitType
import com.muyeon.domain.model.shop.ShopDiscountKind
import com.muyeon.network.dto.shop.ShopBenefitDto
import com.muyeon.network.dto.shop.ShopBrandDetailDto
import com.muyeon.network.dto.shop.ShopMallContextDto
import com.muyeon.network.dto.shop.ShopProductDetailDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-22 브랜드 혜택(할인 코드) — 모든 종류 · 빠진 칸 · 모르는 종류 · 옛 서버(칸 없음). */
class ShopBenefitDtoTest {
    private val moshi = Moshi.Builder().build()
    private val benefit = moshi.adapter(ShopBenefitDto::class.java)
    private fun decode(json: String) = benefit.fromJson(json)!!.toDomain()

    private val codeJson = """{"id":3,"type":"CODE","title":"무용연 회원 7% 할인","guide":null,"terms":"1인 1회","label":"7%",
        "discount":{"kind":"RATE","value":7,"minOrder":30000,"maxDiscount":null},"locked":false,"code":" MUYEON7 ","landingUrl":null,"memo":null,"endsAt":"2027-01-31T14:59:59.000Z"}"""

    @Test fun `CODE — 칸을 그대로 옮기고 코드 앞뒤 빈칸을 뗀다`() {
        val b = decode(codeJson)!!
        assertEquals(3L, b.id)
        assertEquals(ShopBenefitType.CODE, b.type)
        assertEquals("무용연 회원 7% 할인", b.title)
        assertEquals("7%", b.label)
        assertEquals("MUYEON7", b.code)
        assertEquals("1인 1회", b.terms)
        assertEquals(ShopDiscountKind.RATE, b.discount.kind)
        assertEquals(7, b.discount.value)
        assertEquals(30000, b.discount.minOrder)
        assertNull(b.discount.maxDiscount)
        assertEquals("2027-01-31T14:59:59.000Z", b.endsAt)
        assertEquals("MUYEON7", b.usableCode())
    }

    @Test fun `모든 종류를 읽는다`() {
        assertEquals(ShopBenefitType.COUPON_URL, decode("""{"id":1,"type":"COUPON_URL","title":"t","landingUrl":"https://m.example.com/coupon"}""")!!.type)
        assertEquals("https://m.example.com/coupon", decode("""{"id":1,"type":"COUPON_URL","title":"t","landingUrl":"https://m.example.com/coupon"}""")!!.landingUrl)
        assertEquals("메모", decode("""{"id":1,"type":"MEMO","title":"t","memo":"메모"}""")!!.memo)
        assertEquals(ShopBenefitType.AUTO, decode("""{"id":1,"type":"AUTO","title":"t"}""")!!.type)
        val pool = decode("""{"id":1,"type":"CODE_POOL","title":"t"}""")!!
        assertEquals(ShopBenefitType.CODE_POOL, pool.type)
        assertNull(pool.usableCode())
        assertEquals("P-1", pool.usableCode(claimed = "P-1"))
    }

    @Test fun `모르는 종류 · id 없음은 버린다(배너 없음)`() {
        assertNull(decode("""{"id":1,"type":"LOTTERY","title":"t","code":"X"}"""))
        assertNull(decode("""{"id":1,"title":"t","code":"X"}"""))
        assertNull(decode("""{"type":"CODE","title":"t","code":"X"}"""))
    }

    @Test fun `빠진 칸은 기본값 — 죽지 않는다`() {
        val b = decode("""{"id":9,"type":"CODE"}""")!!
        assertEquals("", b.title)
        assertEquals("", b.label)
        assertFalse(b.locked)
        assertNull(b.code)
        assertNull(b.discount.kind)
        assertNull(b.usableCode())
        assertNull(decode("""{"id":9,"type":"CODE","discount":{"kind":"BOGO"}}""")!!.discount.kind)
    }

    @Test fun `잠김이면 코드 · 주소 · 메모를 쓰지 않는다`() {
        val b = decode("""{"id":1,"type":"CODE","title":"t","locked":true,"code":"LEAK","landingUrl":"https://x.com","memo":"m"}""")!!
        assertTrue(b.locked)
        assertNull(b.code); assertNull(b.landingUrl); assertNull(b.memo)
        assertNull(b.usableCode())
    }

    @Test fun `쿠폰 주소는 http(s) 만`() {
        assertNull(decode("""{"id":1,"type":"COUPON_URL","title":"t","landingUrl":"javascript:alert(1)"}""")!!.landingUrl)
    }

    @Test fun `상품 · 브랜드 상세 — 칸이 있으면 쇼핑몰 · 혜택, 옛 서버면 null`() {
        val mall = """"mall":{"id":2,"host":"leanomse.com","name":"린옴즈","couponHint":"쿠폰 · 할인코드 칸"}"""
        val p = moshi.adapter(ShopProductDetailDto::class.java).fromJson("""{"id":5,"name":"P","url":"https://x.com",$mall,"benefit":$codeJson}""")!!.toDomain()!!
        assertEquals("leanomse.com", p.mall!!.host)
        assertEquals("쿠폰 · 할인코드 칸", p.mall!!.couponHint)
        assertEquals("MUYEON7", p.benefit!!.code)
        val old = moshi.adapter(ShopProductDetailDto::class.java).fromJson("""{"id":5,"name":"P"}""")!!.toDomain()!!
        assertNull(old.mall); assertNull(old.benefit)
        val unknown = moshi.adapter(ShopProductDetailDto::class.java).fromJson("""{"id":5,"name":"P","benefit":{"id":1,"type":"NEW_KIND","title":"t"}}""")!!.toDomain()!!
        assertNull(unknown.benefit)

        val b = moshi.adapter(ShopBrandDetailDto::class.java).fromJson("""{"id":7,"name":"B",$mall,"benefit":$codeJson}""")!!.toDomain()!!
        assertNotNull(b.mall); assertEquals("MUYEON7", b.benefit!!.code)
        val oldBrand = moshi.adapter(ShopBrandDetailDto::class.java).fromJson("""{"id":7,"name":"B"}""")!!.toDomain()!!
        assertNull(oldBrand.mall); assertNull(oldBrand.benefit)
    }

    @Test fun `mall-context — 칸이 없어도 빈 값`() {
        val adapter = moshi.adapter(ShopMallContextDto::class.java)
        val ctx = adapter.fromJson("""{"mall":{"id":2,"host":"leanomse.com"},"checkout":true,"benefit":$codeJson}""")!!.toDomain()
        assertTrue(ctx.checkout)
        assertEquals("MUYEON7", ctx.benefit!!.usableCode())
        val empty = adapter.fromJson("{}")!!.toDomain()
        assertNull(empty.mall); assertNull(empty.benefit); assertFalse(empty.checkout)
        assertNull(adapter.fromJson("""{"mall":{"id":2}}""")!!.toDomain().mall) // host 없음
    }
}
