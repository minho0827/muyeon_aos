package com.muyeon.app.ui.style

import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleUserProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 [태그 상품] 종류 칩 · 칩 페이지 상태 · 미리보기 사진 규칙. */
class StyleUserProductsRulesTest {
    private fun product(id: Long, wear: String? = null, w: Int? = null, h: Int? = null, x: Float? = null, y: Float? = null) =
        StyleUserProduct(id, 9, "b", null, "n", "https://a.com/$id", null, null, "cover.jpg", null, wear, w, h, x, y)
    private fun fetch(ids: List<Long>, next: String? = null, pages: Int = 1, error: String? = null) =
        CursorFetch(ids.map { product(it) }, next, pages, error)
    private val two = listOf(StyleCategory("LEOTARD", "레오타드"), StyleCategory("SHOES", "슈즈"))

    @Test fun `처음은 뼈대 · 받으면 내용 · 비면 빈 화면 · 실패면 오류`() {
        val p = StyleProductRules.startFirst(StyleProductPage(), pull = false)
        assertEquals(StyleProductUiState.Loading, p.ui)
        val c = StyleProductRules.firstLoaded(p, p.generation, fetch(listOf(3, 2), next = "n"))
        assertEquals(2, (c.ui as StyleProductUiState.Content).items.size)
        assertEquals(StyleProductUiState.Empty, StyleProductRules.firstLoaded(p, p.generation, fetch(emptyList())).ui)
        assertTrue(StyleProductRules.firstLoaded(p, p.generation, fetch(emptyList(), pages = 0, error = "x")).ui is StyleProductUiState.Error)
    }

    @Test fun `당겨서 실패하면 내용은 그대로 · 늦게 온 이전 응답은 버린다`() {
        val p0 = StyleProductRules.startFirst(StyleProductPage(), pull = false)
        val c = StyleProductRules.firstLoaded(p0, p0.generation, fetch(listOf(1), next = "n"))
        val again = StyleProductRules.startFirst(c, pull = true)
        assertTrue(again.ui is StyleProductUiState.Content)
        assertTrue(again.refreshing)
        val failed = StyleProductRules.firstLoaded(again, again.generation, fetch(emptyList(), pages = 0, error = "x"))
        assertTrue(failed.ui is StyleProductUiState.Content); assertFalse(failed.refreshing)
        // 이전 표의 응답
        assertEquals(again, StyleProductRules.firstLoaded(again, p0.generation, fetch(listOf(5))))
    }

    @Test fun `이어 받기 — 중복은 버리고 받는 중엔 또 부르지 않는다`() {
        val p0 = StyleProductRules.startFirst(StyleProductPage(), pull = false)
        val c = StyleProductRules.firstLoaded(p0, p0.generation, fetch(listOf(3, 2), next = "n"))
        assertTrue(StyleProductRules.canLoadMore(c))
        val loading = StyleProductRules.startMore(c)
        assertFalse(StyleProductRules.canLoadMore(loading))
        val more = StyleProductRules.moreLoaded(loading, loading.generation, fetch(listOf(2, 1)))
        val ui = more.ui as StyleProductUiState.Content
        assertEquals(listOf(3L, 2L, 1L), ui.items.map { it.tagId })
        assertFalse(ui.cursor.hasMore)
    }

    @Test fun `칩 줄 — 종류 2개 이상만 보이고 옛 서버(null)는 그대로`() {
        val s = StyleUserProducts()
        assertFalse(s.chipsVisible); assertEquals(listOf(StyleUserProducts.ALL), s.keys)
        assertEquals(s, StyleProductRules.applyCategories(s, null))
        val one = StyleProductRules.applyCategories(s, two.take(1))
        assertFalse(one.chipsVisible); assertEquals(listOf(StyleUserProducts.ALL), one.keys)
        val both = StyleProductRules.applyCategories(s, two)
        assertTrue(both.chipsVisible); assertEquals(listOf("all", "LEOTARD", "SHOES"), both.keys)
        // ★ 12-10 앱이 모르는 종류도 서버 이름이 있으면 칩, 이름이 어디에도 없으면 칩 없음
        val odd = StyleProductRules.applyCategories(s, two + StyleCategory("SWIM", "수영복") + StyleCategory("ZZZ", "") + StyleCategory("HAT", ""))
        assertEquals(listOf("all", "LEOTARD", "SHOES", "SWIM", "HAT"), odd.keys)
        assertNull(StyleUserProducts.categoryOf(StyleUserProducts.ALL)); assertEquals("SHOES", StyleUserProducts.categoryOf("SHOES"))
    }

    @Test fun `고른 종류가 사라지면 전체로 · 그 페이지도 버린다`() {
        val s = StyleProductRules.applyCategories(StyleUserProducts(), two)
            .copy(selected = "SHOES").with("SHOES", StyleProductPage(StyleProductUiState.Empty)).with("all", StyleProductPage(StyleProductUiState.Empty))
        val next = StyleProductRules.applyCategories(s, two.take(1) + StyleCategory("ACC", ""))
        assertEquals(StyleUserProducts.ALL, next.selected)
        assertFalse("SHOES" in next.pages); assertTrue("all" in next.pages)
    }

    @Test fun `미리보기 사진 — 착용샷 없으면 표지, 점은 착용샷·크기·좌표가 다 있을 때만`() {
        val old = product(1)
        assertEquals("cover.jpg", old.previewImage); assertNull(old.previewAspect); assertNull(old.previewDot)
        val p = product(2, wear = "w.jpg", w = 1080, h = 1350, x = 0.5f, y = 0.9f)
        assertEquals("w.jpg", p.previewImage); assertEquals(1.25f, p.previewAspect!!, 0.001f); assertEquals(0.5f to 0.9f, p.previewDot)
        assertNull(product(3, wear = "w.jpg", x = 0.5f, y = 0.5f).previewDot)
        assertNull(product(4, wear = "w.jpg", w = 10, h = 10).previewDot)
    }
}
