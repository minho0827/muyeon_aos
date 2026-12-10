package com.muyeon.domain.model.style

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-10 상품 종류(대분류·소분류) — 목록 정리 · 저장할 때 보낼 코드. */
class StyleCategoryTreeTest {
    private val shoes = StyleCategoryGroup("SHOES", "슈즈", listOf(StyleCategory("SHOES_POINTE", "토슈즈"), StyleCategory("SHOES_SOFT", "천슈즈")))
    private val two = StyleCategoryTree.of(emptyList(), listOf(shoes, StyleCategoryGroup("HAT", "모자")))
    private val flat = StyleCategoryTree.of(listOf("LEOTARD", "SKIRT", "TIGHTS", "SHOES", "WARMER", "ACC").map { StyleCategory(it, "x") }, emptyList())

    private fun tag(id: Long?, c: String?) = StyleTag(id, "n", null, "https://a.com", 0.5f, 0.5f, category = c)
    private fun draft(vararg t: StyleTag) = StyleDraft("", listOf(StyleImage(StylePhoto("u", 1, 1), t.toList())))
    private fun StyleCategoryTree.sent(d: StyleDraft, original: Map<Long, String> = emptyMap()) =
        prepare(d, original).let { p -> p.images[0].tags.map { it.category } to p.sendCategoryCode }

    @Test fun 목록_정리() {
        assertEquals(StyleCategoryTree.Source.TWO_LEVEL, two.source)
        assertEquals(StyleCategoryTree.Source.FLAT, flat.source)
        assertEquals(StyleCategoryTree.DEFAULT, StyleCategoryTree.of(emptyList(), emptyList()))
        assertEquals(12, StyleCategoryTree.DEFAULT.groups.size)
        // 앱이 모르는 코드도 그대로, 모양이 틀린 것·겹친 것만 뺀다. 소문자·빈칸은 정리.
        val t = StyleCategoryTree.of(emptyList(), listOf(
            StyleCategoryGroup(" swim ", " 수영복 ", listOf(StyleCategory("SWIM_A", "가"), StyleCategory("SWIM_A", "나"), StyleCategory("a-b", "x"), StyleCategory("SWIM", "x"))),
            StyleCategoryGroup("모자", "x"), StyleCategoryGroup("SWIM", "또"),
        ))
        assertEquals(listOf(StyleCategoryGroup("SWIM", "수영복", listOf(StyleCategory("SWIM_A", "가")))), t.groups)
    }

    @Test fun 대분류_찾기() {
        assertEquals("SHOES", two.groupOf("SHOES_POINTE")?.code)
        assertEquals("SHOES", two.groupOf("SHOES_NEW")?.code) // 목록에 없는 소분류 → 첫 밑줄 앞
        assertEquals("HAT", two.groupOf("HAT")?.code)
        assertNull(two.groupOf("BAG_TOTE")); assertNull(two.groupOf(null))
        assertEquals("BAG", StyleCategories.major("BAG_TOTE_BIG"))
    }

    @Test fun 새_서버_저장() {
        val (codes, send) = two.sent(draft(tag(null, "SHOES_POINTE"), tag(null, "HAT"), tag(null, null), tag(null, "SHOES_GONE"), tag(null, "BAG")))
        assertEquals(listOf("SHOES_POINTE", "HAT", null, "SHOES", null), codes)
        assertTrue(send)
    }

    @Test fun 원래_있던_모르는_종류는_지킨다() {
        val (codes, send) = two.sent(draft(tag(1, "SWIM_WEAR"), tag(2, "SWIM_WEAR")), mapOf(1L to "SWIM_WEAR", 2L to "HAT"))
        assertEquals(listOf("SWIM_WEAR", null), codes) // 다른 태그에 있던 것은 아니다
        assertTrue(send)
    }

    @Test fun 예전_서버는_목록의_대분류만_보내고_새_칸은_없다() {
        val (codes, send) = flat.sent(draft(tag(null, "SHOES_POINTE"), tag(null, "HAT"), tag(null, "SKIRT"), tag(3, "OLD")), mapOf(3L to "OLD"))
        assertEquals(listOf("SHOES", null, "SKIRT", "OLD"), codes)
        assertFalse(send)
    }

    @Test fun 목록을_못_받으면_대분류_12개_안에서() {
        val (codes, send) = StyleCategoryTree.DEFAULT.sent(draft(tag(null, "HAT"), tag(null, "SWIM")))
        assertEquals(listOf("HAT", null), codes); assertFalse(send)
        // 서버에서 받은 소분류가 있는 글이면 서버가 소분류를 안다 — 지킨다
        val (kept, sendKept) = StyleCategoryTree.DEFAULT.sent(draft(tag(1, "SHOES_POINTE")), mapOf(1L to "SHOES_POINTE"))
        assertEquals(listOf("SHOES_POINTE"), kept); assertTrue(sendKept)
    }

    @Test fun 글의_종류에는_대분류도_들어간다() {
        val p = StylePost(1, "", listOf(StyleImage(StylePhoto("u", 1, 1), listOf(tag(1, "SHOES_POINTE")))), 0, 0, false, false, true, null, StyleAuthor(1, null, null), null, null)
        assertEquals(setOf("SHOES_POINTE", "SHOES"), p.categories)
        assertTrue(StyleChip("c", "슈즈", StyleChipKind.CATEGORY, "SHOES").accepts(listOf("SHOES_POINTE"), emptyList()))
        assertTrue(StyleChip("c", "토슈즈", StyleChipKind.CATEGORY, "SHOES_POINTE").accepts(p.categories, emptyList()))
        assertFalse(StyleChip("c", "천슈즈", StyleChipKind.CATEGORY, "SHOES_SOFT").accepts(p.categories, emptyList()))
    }
}
