package com.muyeon.domain.usecase

import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.model.style.StyleQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun `못 받을 때 두 칩`() {
        assertEquals(listOf("latest", "popular"), StyleChips.FALLBACK.items.map { it.key })
        assertEquals("latest", StyleChips.FALLBACK.defaultKey)
    }
}
