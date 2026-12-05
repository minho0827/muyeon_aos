package com.muyeon.app.ui.style

import com.muyeon.app.ui.style.feed.StyleChipPage
import com.muyeon.app.ui.style.feed.StyleChipUiState
import com.muyeon.app.ui.style.feed.StyleFeedRules
import com.muyeon.app.ui.style.realtime.StyleRealtimeEvent
import com.muyeon.app.ui.style.search.StyleSearchHistory
import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleCard
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 3차 칩 페이지 상태 전환 · 실시간 넣기 규칙 · 결과 키 · 소켓 몸 읽기 · 최근 검색어. */
class StyleFeedRulesTest {
    private fun card(id: Long) = StyleCard(id, null, 1, 0, "", 0, 0, false, "VISIBLE", StyleAuthor(1, "a", null), null)
    private fun fetch(ids: List<Long>, next: String? = null, pages: Int = 1, error: String? = null) =
        CursorFetch(ids.map(::card), next, pages, error)
    private fun content(vararg ids: Long, next: String? = null): StyleChipPage {
        val p = StyleFeedRules.startFirst(StyleChipPage(), pull = false)
        return StyleFeedRules.firstLoaded(p, p.generation, fetch(ids.toList(), next))
    }

    // ── 상태 전환 ──

    @Test fun `처음은 뼈대 · 받으면 내용 · 비면 빈 화면 · 실패면 오류`() {
        val loading = StyleFeedRules.startFirst(StyleChipPage(), pull = false)
        assertSame(StyleChipUiState.Loading, loading.ui)
        assertTrue(StyleFeedRules.firstLoaded(loading, loading.generation, fetch(listOf(1, 2))).ui is StyleChipUiState.Content)
        assertSame(StyleChipUiState.Empty, StyleFeedRules.firstLoaded(loading, loading.generation, fetch(emptyList())).ui)
        val err = StyleFeedRules.firstLoaded(loading, loading.generation, fetch(emptyList(), pages = 0, error = "x"))
        assertEquals(StyleChipUiState.Error("x"), err.ui)
    }

    @Test fun `당겨서 새로 고침 실패면 내용은 그대로`() {
        val c = content(1, 2)
        val pulling = StyleFeedRules.startFirst(c, pull = true)
        assertTrue(pulling.refreshing)
        assertTrue(pulling.ui is StyleChipUiState.Content)
        val failed = StyleFeedRules.firstLoaded(pulling, pulling.generation, fetch(emptyList(), pages = 0, error = "x"))
        assertEquals(listOf(1L, 2L), failed.items.map { it.id })
        assertTrue(!failed.refreshing)
    }

    @Test fun `늦게 온 이전 응답은 버린다 — 페이징 중 새로 고침해도 섞이지 않음`() {
        val c = content(1, 2, next = "n1")
        val more = StyleFeedRules.startMore(c)
        val oldGen = more.generation
        val refreshed = StyleFeedRules.startFirst(more, pull = true)
        val fresh = StyleFeedRules.firstLoaded(refreshed, refreshed.generation, fetch(listOf(9, 8)))
        // 옛 다음 쪽이 늦게 도착
        val late = StyleFeedRules.moreLoaded(fresh, oldGen, fetch(listOf(3, 4)))
        assertEquals(listOf(9L, 8L), late.items.map { it.id })
        // 옛 첫 쪽도 버린다
        assertSame(fresh, StyleFeedRules.firstLoaded(fresh, oldGen, fetch(listOf(5))))
    }

    @Test fun `이어 받기 중복 요청 막기와 마지막 쪽`() {
        val c = content(1, next = "n")
        assertTrue(StyleFeedRules.canLoadMore(c))
        val loading = StyleFeedRules.startMore(c)
        assertTrue(!StyleFeedRules.canLoadMore(loading)) // 받는 중엔 또 부르지 않는다
        val last = StyleFeedRules.moreLoaded(loading, loading.generation, fetch(listOf(2), next = null))
        assertEquals(listOf(1L, 2L), last.items.map { it.id })
        assertTrue(!StyleFeedRules.canLoadMore(last)) // 마지막 쪽
    }

    @Test fun `이어 받기 실패는 오류 줄 — 목록은 그대로`() {
        val c = content(1, next = "n")
        val m = StyleFeedRules.startMore(c)
        val failed = StyleFeedRules.moreLoaded(m, m.generation, fetch(emptyList(), next = "n", pages = 0, error = "net"))
        val ui = failed.ui as StyleChipUiState.Content
        assertEquals("net", ui.moreError)
        assertTrue(ui.cursor.needsTap)
        assertEquals(listOf(1L), failed.items.map { it.id })
    }

    // ── 실시간 넣기 ──

    @Test fun `맨 위면 맨 앞에 넣고 아니면 알약 수`() {
        val c = content(1, 2)
        val top = StyleFeedRules.onNew(c, 10, card(10), atTop = true)
        assertEquals(listOf(10L, 1L, 2L), top.items.map { it.id })
        val down = StyleFeedRules.onNew(c, 10, card(10), atTop = false)
        assertEquals(listOf(1L, 2L), down.items.map { it.id })
        assertEquals(listOf(10L), down.pending)
        val down2 = StyleFeedRules.onNew(down, 11, null, atTop = false)
        assertEquals(listOf(11L, 10L), down2.pending) // N 누적
    }

    @Test fun `이미 있는 글은 다시 넣지 않는다 — 내가 올린 글 중복 막기`() {
        val c = content(1, 2)
        assertSame(c, StyleFeedRules.onNew(c, 1, card(1), atTop = true))
        val down = StyleFeedRules.onNew(c, 5, null, atTop = false)
        assertSame(down, StyleFeedRules.onNew(down, 5, card(5), atTop = true))
    }

    @Test fun `빈 칩에 새 글 · 아직 못 받은 칩은 그대로`() {
        val empty = StyleFeedRules.firstLoaded(StyleFeedRules.startFirst(StyleChipPage(), false), 1, fetch(emptyList()))
        assertEquals(listOf(7L), StyleFeedRules.onNew(empty, 7, card(7), atTop = true).items.map { it.id })
        val loading = StyleFeedRules.startFirst(StyleChipPage(), false)
        assertSame(loading, StyleFeedRules.onNew(loading, 7, card(7), atTop = true))
    }

    @Test fun `알약 누르면 맨 앞에 넣고 비운다`() {
        val c = StyleFeedRules.onNew(StyleFeedRules.onNew(content(1), 3, null, false), 4, null, false)
        val applied = StyleFeedRules.applyPending(c, listOf(card(4), card(3), card(1)))
        assertEquals(listOf(4L, 3L, 1L), applied.items.map { it.id })
        assertTrue(applied.pending.isEmpty())
    }

    @Test fun `지움은 그 칸만 빼고 알약에서도 뺀다 · 고침은 그 칸만`() {
        val c = StyleFeedRules.onNew(content(1, 2, 3), 9, null, false)
        val removed = StyleFeedRules.remove(StyleFeedRules.remove(c, 2), 9)
        assertEquals(listOf(1L, 3L), removed.items.map { it.id })
        assertTrue(removed.pending.isEmpty())
        val edited = StyleFeedRules.replace(removed, card(3).copy(bodyPreview = "새 글"))
        assertEquals("새 글", edited.items.last().bodyPreview)
        assertEquals(listOf(1L, 3L), edited.items.map { it.id }) // 자리 그대로
        assertSame(StyleChipUiState.Empty, StyleFeedRules.remove(content(1), 1).ui)
    }

    @Test fun `돌아와서 받은 첫 쪽 — 앞에 새로 생긴 글만`() {
        val c = content(5, 4, 3)
        val atTop = StyleFeedRules.catchUp(c, listOf(card(7), card(6), card(5), card(4)), atTop = true)
        assertEquals(listOf(7L, 6L, 5L, 4L, 3L), atTop.items.map { it.id })
        val down = StyleFeedRules.catchUp(c, listOf(card(7), card(6), card(5)), atTop = false)
        assertEquals(listOf(5L, 4L, 3L), down.items.map { it.id })
        assertEquals(2, down.pending.size)
        assertSame(c, StyleFeedRules.catchUp(c, listOf(card(5), card(4)), atTop = true))
    }

    // ── 결과 키 · 소켓 몸 · 최근 검색어 ──

    @Test fun `결과 키 읽기`() {
        val got = StyleResults.parse(setOf("STYLE", "STYLE_CREATED:3", "STYLE_EDITED:4", "STYLE_REMOVED:5", "STYLE_EDITED:x"))
        assertEquals(
            listOf(StyleResults.Change.Created(3), StyleResults.Change.Edited(4), StyleResults.Change.Removed(5)).toSet(),
            got.toSet(),
        )
        assertTrue(StyleResults.parse(setOf("STYLE")).isEmpty())
    }

    @Test fun `style new removed 몸 읽기`() {
        val n = StyleRealtimeEvent.parseNew(JSONObject("""{"postId":12,"authorId":3,"categories":["SKIRT","ACC"],"brands":["Repetto"]}"""))!!
        assertEquals(12L, n.postId); assertEquals(3L, n.authorId)
        assertEquals(listOf("SKIRT", "ACC"), n.categories); assertEquals(listOf("Repetto"), n.brands)
        val bare = StyleRealtimeEvent.parseNew(JSONObject("""{"postId":1}"""))!!
        assertTrue(bare.categories.isEmpty()); assertNull(bare.authorId)
        assertNull(StyleRealtimeEvent.parseNew(JSONObject("{}")))
        assertEquals(9L, StyleRealtimeEvent.parseRemoved(JSONObject("""{"postId":9}"""))!!.postId)
    }

    @Test fun `최근 검색어는 최근 것이 앞 · 중복 없음 · 10개`() {
        var l = emptyList<String>()
        (1..12).forEach { l = StyleSearchHistory.pushQuery(l, "q$it") }
        assertEquals(10, l.size)
        assertEquals("q12", l.first())
        l = StyleSearchHistory.pushQuery(l, " q5 ")
        assertEquals("q5", l.first())
        assertEquals(1, l.count { it == "q5" })
        assertSame(l, StyleSearchHistory.pushQuery(l, "  "))
    }
}
