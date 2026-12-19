package com.muyeon.app.ui.chat.chips

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-19 채팅 추천 칩 — 서버 응답 읽기 · 한 줄 규칙 · 보임 규칙 · 사용 기록 종류. */
class ChatChipRulesTest {

    private fun t(s: String) = ChatChip(ChatChipKind.TEXT, s)
    private fun a(x: ChatChipAction) = ChatChip(ChatChipKind.ACTION, "", x)

    @Test fun `hints 객체를 읽는다 - 글 칩과 기능 칩, 모르는 기능은 버림`() {
        val o = JSONObject(
            """{"enabled":true,"stage":"PRICE","lastMessageId":77,"intent":"price",
               "chips":[{"text":"1시간 기준 4만원이에요","kind":"text"},
                        {"kind":"action","action":"LESSON_PROPOSAL"},
                        {"kind":"action","action":"UNKNOWN_FEATURE"},
                        "언제부터 희망하세요?", {"text":"  "}]}""",
        )
        val h = ChatHints.from(o)!!
        assertTrue(h.enabled)
        assertEquals(77, h.lastMessageId)
        assertEquals(3, h.chips.size)
        assertEquals(ChatChipKind.TEXT, h.chips[0].kind)
        assertEquals("price", h.chips[0].intent)
        assertEquals(ChatChipAction.LESSON_PROPOSAL, h.chips[1].action)
        assertEquals("언제부터 희망하세요?", h.chips[2].text)
    }

    @Test fun `옛 chat-replies 응답 replies 를 글 칩으로`() {
        val h = ChatHints.from(JSONObject("""{"intent":"greet","replies":[{"text":"안녕하세요"},{"text":"네"}]}"""))!!
        assertEquals(listOf("안녕하세요", "네"), h.chips.map { it.text })
        assertTrue(h.chips.all { it.kind == ChatChipKind.TEXT && it.intent == "greet" })
    }

    @Test fun `꺼진 hints 와 없는 hints`() {
        assertFalse(ChatHints.from(JSONObject("""{"enabled":false,"chips":[]}"""))!!.enabled)
        assertNull(ChatHints.from(null))
    }

    @Test fun `한 줄은 글 칩 3개 + 쓸 수 있는 기능 칩 1개, 서버 순서 유지`() {
        val chips = listOf(
            a(ChatChipAction.LESSON_PROPOSAL), t("가"), t("나"), a(ChatChipAction.RESUME), t("다"), t("라"),
        )
        val line = ChatChipRules.line(chips, setOf(ChatChipAction.LESSON_PROPOSAL, ChatChipAction.RESUME))
        assertEquals(listOf("a:LESSON_PROPOSAL", "t:가", "t:나", "t:다"), line.map { it.key })
        assertEquals("t:가", ChatChipRules.firstTextKey(line))
    }

    @Test fun `못 쓰는 기능 칩은 빠진다`() {
        val line = ChatChipRules.line(listOf(t("가"), a(ChatChipAction.RESUME)), emptySet())
        assertEquals(listOf("t:가"), line.map { it.key })
    }

    @Test fun `내가 마지막이면 칩 없음, 입력 중 · 고치는 중도 없음`() {
        val s = ChatChipsUiState.Content(listOf(t("가")))
        assertTrue(ChatChipRules.visible(s, inputEmpty = true, editing = false, lastIsMine = false))
        assertFalse(ChatChipRules.visible(s, inputEmpty = true, editing = false, lastIsMine = true))
        assertFalse(ChatChipRules.visible(s, inputEmpty = true, editing = false, lastIsMine = null))
        assertFalse(ChatChipRules.visible(s, inputEmpty = false, editing = false, lastIsMine = false))
        assertFalse(ChatChipRules.visible(s, inputEmpty = true, editing = true, lastIsMine = false))
        assertFalse(ChatChipRules.visible(ChatChipsUiState.Empty, inputEmpty = true, editing = false, lastIsMine = false))
    }

    @Test fun `계약 모양 - FEATURE 칩 params, primary, 칩 번호`() {
        val h = ChatHints.from(JSONObject(
            """{"roomId":9,"lastMessageId":5,"stage":"INTRO","chips":[
               {"id":"r.X.0","kind":"TEXT","text":"간단한 이력서 부탁드려도 될까요?","action":null,"params":null,"primary":false,"source":"REPLY"},
               {"id":"q.Y.1","kind":"TEXT","text":"나이와 사는 곳은 어떻게 되나요?","primary":true},
               {"id":"f.RESUME","kind":"FEATURE","text":"이력서","action":"RESUME","params":{"applicationId":31,"applicantId":7,"resumeId":null,"postingId":12},"primary":false}]}""",
        ))!!
        assertEquals(listOf("r.X.0", "q.Y.1", "f.RESUME"), h.chips.map { it.id })
        val f = h.chips[2]
        assertEquals(ChatChipKind.ACTION, f.kind)
        assertEquals(ChatChipAction.RESUME, f.action)
        assertEquals(12, f.params!!.postingId)
        assertEquals(31, f.params!!.applicationId)
        assertNull(f.params!!.resumeId)
        // 서버 primary 가 있으면 그것이 1순위(첫 칩이 아니어도)
        assertEquals("q.Y.1", ChatChipRules.firstTextKey(ChatChipRules.line(h.chips, setOf(ChatChipAction.RESUME))))
    }

    @Test fun `칩 줄 자리 - 칩 없는 방은 자리 없음`() {
        val some = ChatHints(emptyList())
        assertTrue(ChatChipRules.slotReserved(true, some, null, hasQuickReplies = false))      // 칩 생길 수 있는 방(지금 칩 0개)
        assertFalse(ChatChipRules.slotReserved(true, null, "pro", hasQuickReplies = false))    // hints null = 칩 없는 방
        assertFalse(ChatChipRules.slotReserved(true, ChatHints.from(JSONObject("""{"chipsRoom":false,"chips":[]}""")), null, false))
        assertFalse(ChatChipRules.slotReserved(null, null, "pro", hasQuickReplies = false))    // 방 정보 읽기 전
        assertTrue(ChatChipRules.slotReserved(false, null, "pro", hasQuickReplies = false))    // 옛 서버 · 레슨 주는 쪽
        assertFalse(ChatChipRules.slotReserved(false, null, "customer", hasQuickReplies = false))
        assertTrue(ChatChipRules.slotReserved(true, null, null, hasQuickReplies = true))       // 빠른 답변이 있는 방
    }
}
