package com.muyeon.app.ui.shop

import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPriceRange
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-06 쇼핑 순수 규칙 — 색인(초성) · 필터 이름·칩 · 할인율 · 가격 · 목록 합치기 · 결과 문자열. */
class ShopRulesTest {
    // === 할인율 · 가격 ===
    @Test fun `할인율은 서버 값이 우선`() = assertEquals(30, ShopRules.discountRate(10_000, 9_000, server = 30))

    @Test fun `할인율 계산은 내림`() {
        assertEquals(33, ShopRules.discountRate(30_000, 20_000))
        assertEquals(10, ShopRules.discountRate(10_000, 9_000))
    }

    @Test fun `할인가가 없거나 정가 이상이면 0`() {
        assertEquals(0, ShopRules.discountRate(10_000, null))
        assertEquals(0, ShopRules.discountRate(10_000, 10_000))
        assertEquals(0, ShopRules.discountRate(10_000, 12_000))
        assertEquals(0, ShopRules.discountRate(0, 0))
    }

    @Test fun `할인율은 99를 넘지 않는다`() = assertEquals(99, ShopRules.discountRate(100_000, 1))

    @Test fun `판매가는 할인가 우선`() {
        val c = card(1, price = 50_000, sale = 40_000)
        assertEquals(40_000, ShopRules.salePriceOf(c))
        assertEquals(50_000, ShopRules.salePriceOf(c.copy(salePrice = null)))
        assertEquals(50_000, ShopRules.salePriceOf(c.copy(salePrice = 60_000)))
    }

    @Test fun `숫자 세 자리 쉼표`() {
        assertEquals("0", ShopRules.groupDigits(0))
        assertEquals("999", ShopRules.groupDigits(999))
        assertEquals("1,000", ShopRules.groupDigits(1_000))
        assertEquals("234,810", ShopRules.groupDigits(234_810))
        assertEquals("1,234,567", ShopRules.groupDigits(1_234_567))
        assertEquals("-12,000", ShopRules.groupDigits(-12_000))
    }

    @Test fun `가격대 줄임 만원`() {
        assertEquals("3만", ShopRules.manwon(30_000))
        assertEquals("1.5만", ShopRules.manwon(15_000))
        assertEquals("5천", ShopRules.manwon(5_000))
        assertEquals("20만", ShopRules.manwon(200_000))
    }

    @Test fun `가격대 구간은 범위와 겹치는 것만`() {
        assertEquals(5, ShopRules.priceBuckets(null).size)
        val b = ShopRules.priceBuckets(ShopPriceRange(35_000, 80_000))
        assertEquals(listOf(ShopRules.PriceBucket(30_000, 50_000), ShopRules.PriceBucket(50_000, 100_000)), b)
        assertEquals(ShopRules.PriceBucket(200_000, null), ShopRules.priceBuckets(ShopPriceRange(300_000, 900_000)).single())
    }

    // === 색인 ===
    @Test fun `영문 색인은 첫 글자 대문자, 숫자 기호는 #`() {
        assertEquals("A", ShopRules.indexLetterOf("adagio", ShopBrandLang.EN))
        assertEquals("Z", ShopRules.indexLetterOf("  Zephyr", ShopBrandLang.EN))
        assertEquals("#", ShopRules.indexLetterOf("1st Position", ShopBrandLang.EN))
        assertEquals("#", ShopRules.indexLetterOf("&Co", ShopBrandLang.EN))
        assertEquals("#", ShopRules.indexLetterOf("발롱", ShopBrandLang.EN))
        assertEquals("#", ShopRules.indexLetterOf("", ShopBrandLang.EN))
    }

    @Test fun `한글 색인은 초성, 된소리는 예사소리로`() {
        assertEquals("ㄱ", ShopRules.indexLetterOf("가나", ShopBrandLang.KO))
        assertEquals("ㄱ", ShopRules.indexLetterOf("까치", ShopBrandLang.KO))
        assertEquals("ㄷ", ShopRules.indexLetterOf("뚜뚜", ShopBrandLang.KO))
        assertEquals("ㅂ", ShopRules.indexLetterOf("빠른", ShopBrandLang.KO))
        assertEquals("ㅅ", ShopRules.indexLetterOf("쌍둥이", ShopBrandLang.KO))
        assertEquals("ㅈ", ShopRules.indexLetterOf("짜임", ShopBrandLang.KO))
        assertEquals("ㅎ", ShopRules.indexLetterOf("힣", ShopBrandLang.KO))
        assertEquals("ㅇ", ShopRules.indexLetterOf("아라베스크", ShopBrandLang.KO))
        assertEquals("ㅋ", ShopRules.indexLetterOf("ㅋㅋ", ShopBrandLang.KO))
        assertEquals("#", ShopRules.indexLetterOf("Adagio", ShopBrandLang.KO))
        assertEquals("#", ShopRules.indexLetterOf("5번가", ShopBrandLang.KO))
    }

    @Test fun `한글 색인 이름은 nameKo, 없으면 name`() {
        val r = ShopBrandRow(1, "Adagio", "아다지오")
        assertEquals("아다지오", ShopRules.indexName(r, ShopBrandLang.KO))
        assertEquals("Adagio", ShopRules.indexName(r, ShopBrandLang.EN))
        assertEquals("Coda", ShopRules.indexName(ShopBrandRow(2, "Coda", null), ShopBrandLang.KO))
    }

    @Test fun `색인 줄은 전체 글자 순서, 서버에 없는 글자는 꺼짐`() {
        val keys = ShopRules.indexKeys(ShopBrandLang.EN, listOf(ShopIndexLetter("A", 0), ShopIndexLetter("C", 4), ShopIndexLetter("#", 9)))
        assertEquals(27, keys.size)
        assertEquals("A", keys.first().letter)
        assertEquals("#", keys.last().letter)
        assertEquals(0, keys[0].offset)
        assertFalse(keys[1].enabled)
        assertEquals(4, keys[2].offset)
        assertEquals(9, keys.last().offset)
        val ko = ShopRules.indexKeys(ShopBrandLang.KO, listOf(ShopIndexLetter("ㄱ", 0)))
        assertEquals(15, ko.size)
        assertEquals(listOf("ㄱ", "ㄴ", "ㄷ"), ko.take(3).map { it.letter })
    }

    @Test fun `지금 맨 위 줄의 글자`() {
        val l = listOf(ShopIndexLetter("A", 0), ShopIndexLetter("B", 5), ShopIndexLetter("K", 12))
        assertEquals("A", ShopRules.letterAt(0, l))
        assertEquals("A", ShopRules.letterAt(4, l))
        assertEquals("B", ShopRules.letterAt(5, l))
        assertEquals("K", ShopRules.letterAt(40, l))
        assertNull(ShopRules.letterAt(3, emptyList()))
    }

    @Test fun `빈 자리 찾기 — 받은 줄과 받는 중인 줄은 건너뛴다`() {
        val has = setOf(0, 1, 2)
        assertEquals(3, ShopRules.missingStart(0, 10, 100, { it in has }, emptyList()))
        assertEquals(8, ShopRules.missingStart(0, 10, 100, { it in has }, listOf(3..7)))
        assertNull(ShopRules.missingStart(0, 2, 100, { it in has }, emptyList()))
        assertNull(ShopRules.missingStart(0, 10, 0, { false }, emptyList()))
        // 끝을 넘는 범위는 total 안에서만
        assertNull(ShopRules.missingStart(5, 50, 3, { true }, emptyList()))
        assertEquals(40, ShopRules.missingStart(40, 45, 100, { false }, emptyList()))
    }

    // === 필터 이름 · 칩 ===
    @Test fun `탭 이름은 고른 개수를 붙인다`() {
        assertEquals("사이즈", ShopRules.tabLabel("사이즈", 0))
        assertEquals("사이즈 5", ShopRules.tabLabel("사이즈", 5))
    }

    @Test fun `탭별 고른 개수 — 가격대는 1`() {
        val q = ShopQuery(genders = setOf(ShopGender.F), sizes = setOf("S", "M"), priceMin = 30_000)
        assertEquals(1, ShopRules.selectedCount(ShopRules.FilterTab.GENDER, q))
        assertEquals(2, ShopRules.selectedCount(ShopRules.FilterTab.SIZE, q))
        assertEquals(1, ShopRules.selectedCount(ShopRules.FilterTab.PRICE, q))
        assertEquals(0, ShopRules.selectedCount(ShopRules.FilterTab.COLOR, q))
    }

    @Test fun `선택 칩 줄은 탭 순서, 사이즈는 보기 순서`() {
        val q = ShopQuery(
            genders = setOf(ShopGender.K, ShopGender.F), colors = setOf("navy", "black"), brands = setOf(9, 2),
            sizes = setOf("30", "XXS", "M"), priceMin = 30_000, priceMax = 50_000,
        )
        val chips = ShopRules.selectedChips(
            q, genderName = { it.code }, colorName = { it }, brandName = { "b$it" }, priceLabel = { a, b -> "$a-$b" },
            sizeOrder = listOf("XXS", "S", "M", "28", "30"),
        )
        assertEquals(listOf("F", "K", "black", "navy", "b2", "b9", "XXS", "M", "30", "30000-50000"), chips.map { it.label })
    }

    @Test fun `선택 칩을 누르면 그 값만 빠진다`() {
        val q = ShopQuery(sizes = setOf("XXS", "S"), priceMin = 1, priceMax = 2)
        val chips = ShopRules.selectedChips(q, { "" }, { "" }, { "" }, { _, _ -> "p" }, listOf("XXS", "S"))
        assertEquals(setOf("S"), chips.first { it.label == "XXS" }.remove(q).sizes)
        val noPrice = chips.first { it.key == "p" }.remove(q)
        assertNull(noPrice.priceMin)
        assertNull(noPrice.priceMax)
    }

    @Test fun `시트 필터만 비우고 범위·정렬·체크는 남긴다`() {
        val q = ShopQuery(category = 3, onSale = true, sizes = setOf("S"), colors = setOf("red"), priceMax = 3)
        val c = q.clearedSheetFilters()
        assertFalse(c.hasSheetFilters)
        assertEquals(3L, c.category)
        assertTrue(c.onSale)
        assertTrue(q.hasSheetFilters)
    }

    @Test fun `토글`() {
        assertEquals(setOf(1), ShopRules.toggle(emptySet(), 1))
        assertEquals(emptySet<Int>(), ShopRules.toggle(setOf(1), 1))
    }

    @Test fun `색 표는 18개, 서버 색만 표 순서로`() {
        assertEquals(18, ShopColors.ALL.size)
        assertEquals(listOf("black", "navy"), ShopColors.ordered(listOf("navy", "black", "unknown")).map { it.code })
        assertNull(ShopColors.of("multi")!!.argb)
        assertTrue(ShopColors.needsBorder("white"))
    }

    // === 목록 · 결과 ===
    @Test fun `페이지 합치기는 중복 id 를 버리고 앞 값을 지킨다`() {
        val a = listOf(card(1), card(2))
        val merged = mergeCursorPage(a, listOf(card(2, price = 999), card(3)), replace = false) { it.id }
        assertEquals(listOf(1L, 2L, 3L), merged.map { it.id })
        assertEquals(10_000, merged[1].price)
        assertEquals(listOf(5L), mergeCursorPage(a, listOf(card(5)), replace = true) { it.id }.map { it.id })
    }

    @Test fun `관심 바뀜은 그 줄만, 같으면 같은 목록`() {
        val list = listOf(card(1), card(2))
        val next = list.withScrap(2, true, 8)
        assertSame(list[0], next[0])
        assertTrue(next[1].scrapped)
        assertEquals(8, next[1].scrapCount)
        assertSame(next, next.withScrap(2, true, 8))
        assertSame(list, list.withScrap(99, true, 1))
    }

    @Test fun `낙관적 관심 수는 0 아래로 가지 않는다`() {
        assertEquals(1, optimisticCount(0, true))
        assertEquals(0, optimisticCount(0, false))
        assertEquals(4, optimisticCount(5, false))
    }

    @Test fun `결과 문자열 왕복`() {
        val c = ShopScrapChange(ShopScrapChange.Kind.BRAND, 7, true, 34)
        assertEquals("B:7:1:34", c.encode())
        assertEquals(c, ShopScrapChange.decode(c.encode()))
        assertNull(ShopScrapChange.decode("X:1:1:1"))
        assertNull(ShopScrapChange.decode("P:a:1:1"))
        assertNull(ShopScrapChange.decode(null))
    }

    @Test fun `상품 칸 상태 — 받는 중, 빈 화면, 오류, 내용`() {
        assertEquals(ShopUiState.Loading, ShopProductPage().ui)
        val loaded = com.muyeon.domain.common.CursorState(loaded = true)
        assertEquals(ShopUiState.Empty, ShopProductPage(initialLoading = false, cursor = loaded).ui)
        assertEquals(ShopUiState.Error("x"), ShopProductPage(initialLoading = false, error = "x").ui)
        assertTrue(ShopProductPage(items = listOf(card(1)), initialLoading = false, cursor = loaded).ui is ShopUiState.Content)
    }

    private fun card(id: Long, price: Int = 10_000, sale: Int? = null) =
        ShopProductCard(id, "p$id", null, ShopBrandRef(1, "B"), price, sale)
}
