package com.muyeon.app.ui.style.category

import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleCategoryGroup
import com.muyeon.domain.model.style.StyleCategoryTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-10 종류 이름 — 서버 이름 → 앱 문구 → 없음. */
class StyleCategoryNamesTest {
    private val names = StyleCategoryNames { mapOf("SHOES" to "슈즈(앱)", "HAT" to "모자(앱)")[it] }
    private val tree = StyleCategoryTree.of(emptyList(), listOf(
        StyleCategoryGroup("SHOES", "슈즈", listOf(StyleCategory("SHOES_POINTE", "토슈즈"), StyleCategory("SHOES_X", ""))), StyleCategoryGroup("SWIM", ""),
    ))

    @Test fun 이름() {
        assertNull(names.path(tree, null))
        assertEquals("슈즈" to "토슈즈", names.path(tree, "SHOES_POINTE"))
        assertEquals("슈즈" to null, names.path(tree, "SHOES"))
        assertEquals("슈즈" to null, names.path(tree, "SHOES_X"))      // 소분류 이름 없음
        assertEquals("슈즈" to null, names.path(tree, "SHOES_UNKNOWN"))
        assertEquals("모자(앱)" to null, names.path(tree, "HAT_CAP"))  // 목록에 없지만 앱이 안다
        assertNull(names.path(tree, "SWIM")); assertNull(names.path(tree, "ZZZ"))
        assertEquals("슈즈(앱)" to null, names.path(StyleCategoryTree.DEFAULT, "SHOES_POINTE"))
    }
}
