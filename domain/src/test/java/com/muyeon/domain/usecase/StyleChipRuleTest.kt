package com.muyeon.domain.usecase

import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.model.style.StyleQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.muyeon.domain.model.style.StyleCategories
import org.junit.Test

/** ★ 2026-12-05 칩 → 목록 요청(PLAN_STYLE_PHASE2 "12-05 결정·진행"): LATEST·POPULAR 정렬, BRAND·KEYWORD 는 최신순 + 값. */
class StyleChipRuleTest {
    @Test fun `칩 종류별 요청 값`() {
        val latest = StyleChip("latest", "최신", StyleChipKind.LATEST)
        assertEquals(StyleQuery.SORT_LATEST, latest.sort); assertNull(latest.brand); assertNull(latest.keyword)
        assertEquals(StyleQuery.SORT_POPULAR, StyleChip("p", "인기", StyleChipKind.POPULAR).sort)
        val brand = StyleChip("b", "레페토", StyleChipKind.BRAND, " Repetto ")
        assertEquals(StyleQuery.SORT_LATEST, brand.sort); assertEquals("Repetto", brand.brand); assertNull(brand.keyword)
        val kw = StyleChip("k", "연습복", StyleChipKind.KEYWORD, "가".repeat(40))
        assertEquals(StyleChip.KEYWORD_MAX, kw.keyword!!.length); assertNull(kw.brand)
    }

    @Test fun `정렬 줄 — 인기 칩만 popular 고정, 나머지 칩은 고른 정렬로 latest 자리를 바꾼다`() {
        val chips = listOf(
            StyleChip("l", "전체", StyleChipKind.LATEST), StyleChip("b", "레페토", StyleChipKind.BRAND, "Repetto"),
            StyleChip("k", "연습복", StyleChipKind.KEYWORD, "연습복"), StyleChip("c", "레오타드", StyleChipKind.CATEGORY, "LEOTARD"),
        )
        chips.forEach { c ->
            assertTrue(c.usesSortRow)
            assertEquals("recommend", c.sortWith(com.muyeon.domain.model.style.StyleSort.RECOMMEND))
            assertEquals("popular", c.sortWith(com.muyeon.domain.model.style.StyleSort.POPULAR))
            assertEquals("latest", c.sortWith(com.muyeon.domain.model.style.StyleSort.LATEST))
        }
        val pop = StyleChip("p", "인기", StyleChipKind.POPULAR)
        assertFalse(pop.usesSortRow)
        com.muyeon.domain.model.style.StyleSort.entries.forEach { assertEquals(StyleQuery.SORT_POPULAR, pop.sortWith(it)) }
    }

    @Test fun `못 받을 때 기본 14칩 — 전체 인기 뒤에 종류 12개`() {
        assertEquals(
            listOf("latest", "popular", "cat_TOP", "cat_BOTTOM", "cat_DRESS", "cat_OUTER", "cat_LEOTARD", "cat_SKIRT", "cat_TIGHTS",
                "cat_WARMER", "cat_SHOES", "cat_HAT", "cat_BAG", "cat_ACC"),
            StyleChips.FALLBACK.items.map { it.key },
        )
        assertEquals("latest", StyleChips.FALLBACK.defaultKey)
        assertEquals(StyleCategories.CODES, StyleChips.FALLBACK.items.mapNotNull { it.category })
    }

    @Test fun `CATEGORY 칩은 sort=latest 와 category=코드`() {
        val c = StyleChip("c", "레오타드", StyleChipKind.CATEGORY, " leotard ")
        assertEquals(StyleQuery.SORT_LATEST, c.sort)
        assertEquals("LEOTARD", c.category)
        assertNull(c.brand); assertNull(c.keyword)
        // 앱이 모르는 종류도 그대로 보낸다 — 코드 모양이 틀린 것만 뺀다
        assertEquals("SWIM_WEAR2", StyleChip("x", "수영복", StyleChipKind.CATEGORY, "swim_wear2").category)
        listOf("A", "A-B", "모자", "A".repeat(21), "").forEach { assertNull(StyleCategories.normalize(it)) }
        // 다른 종류 칩은 category 가 없다
        assertNull(StyleChip("b", "레페토", StyleChipKind.BRAND, "LEOTARD").category)
    }

    @Test fun `실시간 새 글이 칩에 들어가는 조건`() {
        val cats = listOf("SKIRT"); val brands = listOf("Repetto")
        assertTrue(StyleChip("l", "전체", StyleChipKind.LATEST).accepts(cats, brands))
        assertTrue(StyleChip("p", "인기", StyleChipKind.POPULAR).accepts(emptyList(), emptyList()))
        assertTrue(StyleChip("c", "스커트", StyleChipKind.CATEGORY, "SKIRT").accepts(cats, brands))
        assertFalse(StyleChip("c", "레오타드", StyleChipKind.CATEGORY, "LEOTARD").accepts(cats, brands))
        assertTrue(StyleChip("c", "수영복", StyleChipKind.CATEGORY, "SWIM").accepts(listOf("SWIM"), brands))
        assertTrue(StyleChip("b", "레페토", StyleChipKind.BRAND, "repetto").accepts(cats, brands))
        assertFalse(StyleChip("b", "그리쉬코", StyleChipKind.BRAND, "Grishko").accepts(cats, brands))
        assertFalse(StyleChip("k", "연습복", StyleChipKind.KEYWORD, "연습복").accepts(cats, brands))
    }
}
