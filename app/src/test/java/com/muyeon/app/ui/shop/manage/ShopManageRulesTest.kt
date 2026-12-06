package com.muyeon.app.ui.shop.manage

import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-06 상품 등록 규칙 — 서버 검사(SHOP_MANAGE_CONTRACT + DELTAS)와 같은 값. */
class ShopManageRulesTest {
    private fun photo(url: String, state: ShopManagePhoto.State = ShopManagePhoto.State.DONE) = ShopManagePhoto(url, url = url.takeIf { state == ShopManagePhoto.State.DONE }, localUri = "content://$url", state = state)

    private val ok = ShopManageForm(
        brandId = 1, categoryId = 101, categoryName = "민소매", parentCategoryName = "레오타드", name = "레오타드", price = "39000",
        photos = listOf(photo("a")), url = "https://example.com/p/1",
    )

    @Test fun `가득 찬 폼은 저장 가능 · 검사 오류 없음`() {
        assertTrue(ShopManageRules.canSave(ok))
        assertTrue(ShopManageRules.validate(ok).isEmpty())
    }

    @Test fun `필수 칸이 비면 저장 버튼 꺼짐`() {
        assertFalse(ShopManageRules.canSave(ok.copy(photos = emptyList())))
        assertFalse(ShopManageRules.canSave(ok.copy(categoryId = null)))
        assertFalse(ShopManageRules.canSave(ok.copy(name = "  ")))
        assertFalse(ShopManageRules.canSave(ok.copy(price = "")))
        assertFalse(ShopManageRules.canSave(ok.copy(url = "")))
        assertFalse(ShopManageRules.canSave(ok.copy(brandId = null)))
        // 사진을 올리는 중이거나 실패한 사진이 있으면 꺼짐
        assertFalse(ShopManageRules.canSave(ok.copy(photos = listOf(photo("a"), photo("b", ShopManagePhoto.State.UPLOADING)))))
        assertFalse(ShopManageRules.canSave(ok.copy(photos = listOf(photo("a"), photo("b", ShopManagePhoto.State.FAILED)))))
    }

    @Test fun `검사 오류는 위에서 아래 순서`() {
        val e = ShopManageRules.validate(ShopManageForm(salePrice = "100"))
        assertEquals(listOf(ShopManageField.IMAGES, ShopManageField.BRAND, ShopManageField.CATEGORY, ShopManageField.NAME, ShopManageField.PRICE, ShopManageField.URL), e.keys.toList())
        assertEquals(ShopManageError.IMAGES, e[ShopManageField.IMAGES]!!.kind)
        assertEquals(ShopManageError.PRICE_MAX, ShopManageRules.validate(ok.copy(price = "100000001"))[ShopManageField.PRICE]!!.kind)
    }

    @Test fun `할인가는 정가보다 낮아야`() {
        assertEquals(ShopManageError.SALE, ShopManageRules.validate(ok.copy(salePrice = "39000"))[ShopManageField.SALE_PRICE]!!.kind)
        assertNull(ShopManageRules.validate(ok.copy(salePrice = "29000"))[ShopManageField.SALE_PRICE])
        assertEquals(25, ShopManageRules.discount(ok.copy(salePrice = "29000")))
    }

    @Test fun `이름 — 줄바꿈·탭은 빈칸 · 120자, 주소 — http(s) + 주소 이름 · 1000자`() {
        assertEquals("한 줄 두 줄 탭", ShopManageRules.cleanName("한 줄\n두 줄\t탭"))
        assertEquals(120, ShopManageRules.cleanName("가".repeat(200)).length)
        assertNull(ShopManageRules.validate(ok.copy(name = "가".repeat(120)))[ShopManageField.NAME])
        assertEquals(ShopManageError.NAME_MAX, ShopManageRules.validate(ok.copy(name = "가".repeat(121)))[ShopManageField.NAME]!!.kind)
        assertEquals(ShopManageError.URL_BAD, ShopManageRules.validate(ok.copy(url = "www.example.com"))[ShopManageField.URL]!!.kind)
        assertEquals(ShopManageError.URL_BAD, ShopManageRules.validate(ok.copy(url = "https://"))[ShopManageField.URL]!!.kind)
        assertNull(ShopManageRules.validate(ok.copy(url = "http://example.com/a?b=1"))[ShopManageField.URL])
        assertEquals(ShopManageError.URL_BAD, ShopManageRules.validate(ok.copy(url = "https://a.com/" + "a".repeat(990)))[ShopManageField.URL]!!.kind)
        assertEquals(ShopManageError.URL, ShopManageRules.validate(ok.copy(url = "  "))[ShopManageField.URL]!!.kind)
    }

    @Test fun `가격은 숫자만 · 앞의 0 떼기 · 9자리`() {
        assertEquals("12000", ShopManageRules.digits("12,000원"))
        assertEquals("5", ShopManageRules.digits("005"))
        assertEquals("", ShopManageRules.digits("abc"))
        assertEquals("123456789", ShopManageRules.digits("1234567890"))
    }

    @Test fun `사이즈 넣기 — 빈칸 · 겹침(대소문자 무시) · 30개는 그대로 · 20자`() {
        assertEquals(emptyList<ShopSize>(), ShopManageRules.addSize(emptyList(), "  "))
        assertEquals(listOf(ShopSize("M")), ShopManageRules.addSize(listOf(ShopSize("M")), " m "))
        val full = (1..30).map { ShopSize("S$it") }
        assertEquals(full, ShopManageRules.addSize(full, "XL"))
        assertEquals(listOf("S", "Free size"), ShopManageRules.addSize(listOf(ShopSize("S")), "  Free size ").map { it.label })
        assertEquals(20, ShopManageRules.addSize(emptyList(), "x".repeat(30)).single().label.length)
        // 겹친 이름은 검사 오류(서버 값을 그대로 받았을 때)
        assertEquals(ShopManageError.SIZES_DUP, ShopManageRules.validate(ok.copy(sizes = listOf(ShopSize("M"), ShopSize("m"))))[ShopManageField.SIZES]!!.kind)
    }

    @Test fun `순서 바꾸기 · 색은 표 순서`() {
        assertEquals(listOf("c", "a", "b"), ShopManageRules.move(listOf("a", "b", "c"), 2, 0))
        assertEquals(listOf("a", "b"), ShopManageRules.move(listOf("a", "b"), 0, 5))
        assertEquals(listOf("red", "black"), ShopManageRules.toggleColor(listOf("red"), "black"))
        assertEquals(listOf("red"), ShopManageRules.toggleColor(listOf("black", "red"), "black"))
        // 보낼 때는 18색 표 순서
        assertEquals(listOf("black", "red"), ok.copy(colors = listOf("red", "black")).toProduct().colors)
    }

    @Test fun `임시 저장 JSON 왕복 — 올린 사진만 남긴다`() {
        val f = ok.copy(
            id = 7, salePrice = "29000", gender = setOf("K", "F"), colors = listOf("black"), sizes = listOf(ShopSize("S"), ShopSize("M", true)),
            photos = listOf(photo("a"), photo("b", ShopManagePhoto.State.UPLOADING), photo("c")), status = ShopManageStatus.HIDDEN,
        )
        val back = ShopManageRules.fromJson(ShopManageRules.toJson(f))!!
        assertEquals(listOf("a", "c"), back.uploadedImages)
        assertEquals(f.copy(photos = emptyList()), back.copy(photos = emptyList()))
        assertNull(ShopManageRules.fromJson("{oops"))
        assertEquals("5.1.new", ShopManageRules.draftKey(5, 1, null))
        assertEquals("5.any.7", ShopManageRules.draftKey(5, null, 7))
        assertEquals("guest.1.new", ShopManageRules.draftKey(null, 1, null))
    }

    @Test fun `같은 내용 판단 — 사진 key·카테고리 이름·앞뒤 빈칸은 보지 않는다`() {
        val a = ok.copy(photos = listOf(ShopManagePhoto("s0", url = "u")))
        val b = a.copy(photos = listOf(ShopManagePhoto("d0", url = "u")), categoryName = null, name = "레오타드 ")
        assertTrue(a.sameContent(b))
        assertFalse(a.sameContent(b.copy(price = "1")))
    }

    @Test fun `서버 상품 → 폼 → 보낼 값`() {
        val p = ShopManageProduct(5, 1, 101, "이름", 30000, null, listOf("M", "F"), listOf("red"), listOf(ShopSize("L")), listOf("u1", "u2"), "https://x", ShopManageStatus.SOLD_OUT)
        val f = ShopManageForm.of(p, "민소매", "레오타드")
        assertEquals("30000", f.price)
        assertEquals("", f.salePrice)
        val out = f.toProduct()
        assertEquals(listOf("F", "M"), out.gender) // F·M·K 순서로 보낸다
        assertEquals(p.copy(gender = listOf("F", "M")), out)
    }

    @Test fun `서버 오류 칸 이름 읽기`() {
        assertEquals(ShopManageField.CATEGORY, ShopManageField.ofServer("categoryId"))
        assertEquals(ShopManageField.SALE_PRICE, ShopManageField.ofServer("salePrice"))
        assertNull(ShopManageField.ofServer("unknown"))
    }
}
