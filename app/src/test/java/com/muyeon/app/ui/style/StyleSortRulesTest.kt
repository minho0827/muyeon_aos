package com.muyeon.app.ui.style

import com.muyeon.app.ui.style.feed.StyleChipPage
import com.muyeon.app.ui.style.feed.StyleChipUiState
import com.muyeon.app.ui.style.feed.StyleFeedRules
import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleQuery
import com.muyeon.domain.model.style.StyleSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 스타일 탭 정렬 줄(추천순 · 인기순 · 최신순) — 기본값 · 저장값 복원 · 보임 조건 · 칩→sort · 정렬 바꾸면 첫 쪽부터 · 새 글은 최신순만. */
class StyleSortRulesTest {
    private fun card(id: Long) = StyleCard(id, null, 1, 0, "", 0, 0, false, "VISIBLE", StyleAuthor(1, "a", null), null)
    private fun fetch(ids: List<Long>, next: String? = null) = CursorFetch(ids.map(::card), next, 1, null)
    private fun loaded(sort: String, vararg ids: Long, next: String? = null): StyleChipPage {
        val p = StyleFeedRules.startFirst(StyleChipPage(), pull = false, sort = sort)
        return StyleFeedRules.firstLoaded(p, p.generation, fetch(ids.toList(), next))
    }

    private val latest = StyleChip("latest", "전체", StyleChipKind.LATEST)
    private val popular = StyleChip("popular", "인기", StyleChipKind.POPULAR)
    private val brand = StyleChip("b", "레페토", StyleChipKind.BRAND, "Repetto")
    private val keyword = StyleChip("k", "연습복", StyleChipKind.KEYWORD, "연습복")
    private val category = StyleChip("c", "레오타드", StyleChipKind.CATEGORY, "LEOTARD")

    @Test fun `기본은 추천순 — 저장값이 없거나 모르는 값이면 추천순`() {
        assertEquals(StyleSort.RECOMMEND, StyleSort.DEFAULT)
        assertEquals(StyleSort.RECOMMEND, StyleSort.from(null))
        assertEquals(StyleSort.RECOMMEND, StyleSort.from("oldest"))
    }

    @Test fun `저장한 값을 다시 읽으면 같은 정렬`() {
        StyleSort.entries.forEach { assertEquals(it, StyleSort.from(it.value)) }
        assertEquals(listOf("recommend", "popular", "latest"), StyleSort.entries.map { it.value })
    }

    @Test fun `인기 칩과 검색 모드에서는 정렬 줄을 숨긴다`() {
        listOf(latest, brand, keyword, category).forEach { assertTrue(StyleFeedRules.showsSortRow(it, searchMode = false)) }
        assertFalse(StyleFeedRules.showsSortRow(popular, searchMode = false))
        listOf(latest, popular, brand, keyword, category).forEach { assertFalse(StyleFeedRules.showsSortRow(it, searchMode = true)) }
    }

    @Test fun `★ 12-09 이벤트 칩 — 정렬 줄 없음 · 실시간 새 글 안 받음 · 서버 칩에서 그대로 읽힘`() {
        val event = StyleChip("event", "이벤트", StyleChipKind.EVENT)
        assertFalse(StyleFeedRules.showsSortRow(event, searchMode = false))
        assertTrue(event.isEvent)
        assertFalse(event.accepts(listOf("LEOTARD"), listOf("Repetto")))
        assertEquals(event, com.muyeon.network.dto.style.StyleChipDto("event", "이벤트", "event", " ").toDomain())
        assertEquals(null, com.muyeon.network.dto.style.StyleChipDto("x", "모름", "LOTTERY").toDomain())
    }

    @Test fun `칩 → sort 값 — 인기 칩은 늘 popular, 나머지는 고른 정렬`() {
        StyleSort.entries.forEach { s ->
            listOf(latest, brand, keyword, category).forEach { assertEquals(s.value, it.sortWith(s)) }
            assertEquals(StyleQuery.SORT_POPULAR, popular.sortWith(s))
        }
    }

    @Test fun `정렬을 바꾸면 목록·알약을 비우고 뼈대부터 — 늦게 온 옛 정렬 응답은 버린다`() {
        val old = StyleFeedRules.startMore(loaded(StyleQuery.SORT_LATEST, 1, 2, next = "n1").copy(pending = listOf(9)))
        val oldGen = old.generation
        val switched = StyleFeedRules.startFirst(old, pull = false, sort = StyleQuery.SORT_RECOMMEND)
        assertSame(StyleChipUiState.Loading, switched.ui)
        assertTrue(switched.pending.isEmpty())
        assertEquals(StyleQuery.SORT_RECOMMEND, switched.sort)
        assertEquals(oldGen + 1, switched.generation)
        // 옛 정렬의 첫 쪽·다음 쪽이 늦게 와도 그대로
        assertSame(switched, StyleFeedRules.firstLoaded(switched, oldGen, fetch(listOf(3))))
        assertSame(switched, StyleFeedRules.moreLoaded(switched, oldGen, fetch(listOf(3))))
        // 새 정렬 첫 쪽 → 처음부터(커서 새로)
        val fresh = StyleFeedRules.firstLoaded(switched, switched.generation, fetch(listOf(7, 8), next = "r1"))
        assertEquals(listOf(7L, 8L), fresh.items.map { it.id })
        assertEquals("r1", (fresh.ui as StyleChipUiState.Content).cursor.nextCursor)
    }

    @Test fun `같은 정렬로 당겨서 새로 고침은 내용을 둔 채 첫 쪽부터`() {
        val c = loaded(StyleQuery.SORT_RECOMMEND, 1, 2)
        val pull = StyleFeedRules.startFirst(c, pull = true, sort = StyleQuery.SORT_RECOMMEND)
        assertTrue(pull.refreshing)
        assertTrue(pull.ui is StyleChipUiState.Content)
        assertEquals(StyleQuery.SORT_RECOMMEND, pull.sort)
    }

    @Test fun `받아 둔 칩 목록은 정렬이 다르면 다시 받는다`() {
        assertTrue(StyleFeedRules.needsLoad(null, StyleQuery.SORT_RECOMMEND))
        val c = loaded(StyleQuery.SORT_LATEST, 1)
        assertFalse(StyleFeedRules.needsLoad(c, StyleQuery.SORT_LATEST))
        assertTrue(StyleFeedRules.needsLoad(c, StyleQuery.SORT_RECOMMEND))
    }

    @Test fun `새 글은 최신순 목록에만 넣는다 — 추천순·인기순은 맨 위에도 알약에도 넣지 않음`() {
        val l = loaded(StyleQuery.SORT_LATEST, 1, 2)
        assertEquals(listOf(5L, 1L, 2L), StyleFeedRules.onNew(l, 5, card(5), atTop = true).items.map { it.id })
        assertEquals(listOf(5L), StyleFeedRules.onNew(l, 5, null, atTop = false).pending)
        listOf(StyleQuery.SORT_RECOMMEND, StyleQuery.SORT_POPULAR).forEach { s ->
            val p = loaded(s, 1, 2)
            assertFalse(StyleFeedRules.takesNew(p))
            assertSame(p, StyleFeedRules.onNew(p, 5, card(5), atTop = true))
            assertSame(p, StyleFeedRules.onNew(p, 5, null, atTop = false))
            assertSame(p, StyleFeedRules.catchUp(p, listOf(card(5), card(1)), atTop = true))
        }
    }
}
