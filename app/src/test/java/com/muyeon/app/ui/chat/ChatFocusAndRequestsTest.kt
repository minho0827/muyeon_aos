package com.muyeon.app.ui.chat

import androidx.compose.ui.geometry.Rect
import com.muyeon.app.ui.shopdm.ChatRequestPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 길게 누르기 새 모양(시간·자리·메뉴 줄) · 전달 고르기 · 요청함. */
class ChatFocusAndRequestsTest {
    private fun msg(type: String = "TEXT", id: Int = 1, deleted: Boolean = false) = ChatMessage(
        id, 1, 2, type, "안녕", null, null, null, if (deleted) "2026-12-05T00:00:00Z" else null, null, "2026-12-05T07:36:00Z", null,
        null, null, null, null, null, null, null,
    )

    @Test fun `시간 - 이모지 30ms 간격, 닫기 0_15초, 흐림 0_15초`() {
        assertEquals(30, ChatFocusTimings.emojiStart(1) - ChatFocusTimings.emojiStart(0))
        assertEquals(150, ChatFocusTimings.CLOSE_MS)
        assertEquals(150, ChatFocusTimings.BACKDROP_MS)
        // 반응 6개 + [+] 가 다 나오는 때
        assertEquals(100 + 30 * 6 + 120, ChatFocusTimings.OPEN_TOTAL_MS) // [+](7번째) 시작 0.28초 + 0.12초
        assertEquals(0f, ChatFocusTimings.segment(50f, 100, 100))
        assertEquals(0.5f, ChatFocusTimings.segment(150f, 100, 100))
        assertEquals(1f, ChatFocusTimings.segment(500f, 100, 100))
    }

    @Test fun `자리 - 글은 가운데, 카드는 위쪽, 내 메뉴는 오른쪽 끝`() {
        val b = Rect(0f, 1500f, 1080f, 1600f)
        val text = ChatFocusLayout.place(b, 600f, 1060f, 1080f, 2000f, 50f, 1950f, 700f, 150f, 486f, 600f, 20f, 20f, isMine = true, isCard = false)
        assertEquals(840f - 50f, text.bubbleTop, 0.1f)
        assertEquals(1060f - 486f, text.menuLeft, 0.1f)
        assertEquals(text.bubbleTop + 100f + 20f, text.menuTop, 0.1f)
        assertEquals(text.bubbleTop - 20f - 150f, text.reactionTop, 0.1f)
        val card = ChatFocusLayout.place(b, 600f, 1060f, 1080f, 2000f, 50f, 1950f, 700f, 150f, 486f, 600f, 20f, 20f, isMine = true, isCard = true)
        assertTrue(card.bubbleTop < text.bubbleTop)
    }

    @Test fun `자리 - 화면 밖으로 나가지 않는다`() {
        val tall = Rect(0f, 100f, 1080f, 1700f)
        val p = ChatFocusLayout.place(tall, 40f, 900f, 1080f, 2000f, 50f, 1950f, 700f, 150f, 486f, 600f, 20f, 20f, isMine = false, isCard = false)
        assertTrue(p.reactionTop >= 50f + 20f - 0.1f)
        assertTrue(p.menuTop + 600f <= 1950f - 20f + 0.1f)
        assertEquals(40f, p.menuLeft, 0.1f)
    }

    @Test fun `메뉴 줄 - 내 글은 답장 수정 복사 나만삭제 전송취소`() {
        val m = msg()
        val rows = menuRows(ChatMessageRules.actions(m, mine = true, canBlock = true), isMine = true, isCard = false)
        assertEquals(listOf(FocusRow.REPLY, FocusRow.EDIT, FocusRow.COPY, FocusRow.HIDE, FocusRow.UNSEND), rows)
    }

    @Test fun `메뉴 줄 - 상대 카드는 답장 전달 나만삭제 더보기(신고 차단)`() {
        val m = msg(type = "LINK_CARD")
        val a = ChatMessageRules.actions(m, mine = false, canBlock = true)
        assertEquals(listOf(FocusRow.REPLY, FocusRow.FORWARD, FocusRow.HIDE, FocusRow.MORE), menuRows(a, isMine = false, isCard = true))
        assertEquals(listOf(FocusRow.REPORT, FocusRow.BLOCK), moreRows(a))
    }

    @Test fun `잠긴 방은 반응·답장·수정이 없고 나만 삭제는 된다`() {
        val a = ChatMessageRules.actions(msg(), mine = true, canBlock = true, locked = true)
        assertFalse(a.canReact)
        assertFalse(a.canReply)
        assertFalse(a.canEdit)
        assertTrue(a.canHide)
        assertTrue(a.canDelete)
    }

    @Test fun `전달 - 최대 5곳, 지금 방과 잠긴 방은 빼고 이름 검색`() {
        var sel = listOf<Int>()
        (1..5).forEach { sel = ChatForwardRules.toggle(sel, it).first }
        val (same, ok) = ChatForwardRules.toggle(sel, 6)
        assertFalse(ok)
        assertEquals(5, same.size)
        assertEquals(4, ChatForwardRules.toggle(sel, 3).first.size)
        val rooms = listOf(room(1, "발레"), room(2, "현대"), room(3, "발레단", locked = true))
        assertEquals(listOf(2), ChatForwardRules.filter(rooms, "", currentRoomId = 1).map { it.roomId })
        assertEquals(listOf(1), ChatForwardRules.filter(rooms, "발레", currentRoomId = 9).map { it.roomId })
    }

    private fun room(id: Int, name: String, locked: Boolean = false) = ChatRoomSummary(
        id, null, null, null, null, 0, null, null, null, null, ChatOpponent(id, name, null, null), locked = locked,
    )

    @Test fun `요청함 4상태 규칙`() {
        val empty = Result.success(ChatRequestPage(emptyList(), null))
        assertEquals(ChatRequestsUi.Empty, ChatRequestsRules.first(ChatRequestsUi.Loading, empty))
        assertEquals(ChatRequestsUi.Error, ChatRequestsRules.first(ChatRequestsUi.Loading, Result.failure(Exception())))
        val c = ChatRequestsRules.first(ChatRequestsUi.Loading, Result.success(ChatRequestPage(listOf(room(1, "a")), "c1"))) as ChatRequestsUi.Content
        // 새로고침 실패여도 있던 내용은 그대로
        assertEquals(c, ChatRequestsRules.first(c, Result.failure(Exception())))
        val more = ChatRequestsRules.more(c, Result.success(ChatRequestPage(listOf(room(1, "a"), room(2, "b")), "c2")))
        assertEquals(listOf(1, 2), more.items.map { it.roomId })
        // 같은 커서가 다시 오면 끝
        assertEquals(null, ChatRequestsRules.more(more, Result.success(ChatRequestPage(emptyList(), "c2"))).nextCursor)
        assertTrue(ChatRequestsRules.more(c, Result.failure(Exception())).moreFailed)
        assertEquals(ChatRequestsUi.Empty, ChatRequestsRules.remove(ChatRequestsUi.Content(listOf(room(1, "a")), null), 1))
    }

    @Test fun `요청함 모델 - 첫 쪽과 다음 쪽`() = runBlocking {
        val pages = mapOf<String?, ChatRequestPage>(null to ChatRequestPage(listOf(room(1, "a")), "n"), "n" to ChatRequestPage(listOf(room(2, "b")), null))
        val m = ChatRequestsModel({ c -> Result.success(pages.getValue(c)) }, this)
        m.load().join()
        m.loadMore()!!.join()
        val ui = m.state.value.ui as ChatRequestsUi.Content
        assertEquals(listOf(1, 2), ui.items.map { it.roomId })
        assertEquals(null, ui.nextCursor)
        assertEquals(null, m.loadMore())
    }

    @Test fun `메뉴 시각 - 오늘이면 오후 h mm`() {
        val now = com.muyeon.app.ui.quote.QuoteUi.parseDate("2026-12-05T09:00:00Z")!!
        assertEquals("오후 4:36", focusTimeLabel("2026-12-05T07:36:00Z", now))
        assertEquals("12/4 오후 4:36", focusTimeLabel("2026-12-04T07:36:00Z", now))
    }
}
