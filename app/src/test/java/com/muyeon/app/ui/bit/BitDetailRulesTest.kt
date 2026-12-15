package com.muyeon.app.ui.bit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-15 추가 작성 칸 — 노출 규칙 · 칩 문장 붙이기/지우기 · refineId 유지/버림 · 결과 반영. */
class BitDetailRulesTest {
    private val pain = BitHint("pain", "아픈 곳 있어요", "아픈 곳이 있어요.")

    @Test fun `대상 - detail + GENERAL(폴백 null 포함)만, ACADEMY·다른 질문은 아님`() {
        assertTrue(BitDetailRules.isTarget("detail", "GENERAL"))
        assertTrue(BitDetailRules.isTarget("detail", null))
        assertFalse(BitDetailRules.isTarget("detail", "ACADEMY"))
        assertFalse(BitDetailRules.isTarget("inquiryText", "GENERAL"))
        assertFalse(BitDetailRules.isTarget("academyName", "GENERAL"))
    }

    @Test fun `비트 버튼 - 글 있음 + 로그인 + enabled 셋 다 참일 때만`() {
        assertTrue(BitDetailRules.showBitButton("무릎", loggedIn = true, enabled = true))
        assertFalse(BitDetailRules.showBitButton("   \n ", loggedIn = true, enabled = true))
        assertFalse(BitDetailRules.showBitButton(null, loggedIn = true, enabled = true))
        assertFalse(BitDetailRules.showBitButton("무릎", loggedIn = false, enabled = true))
        assertFalse(BitDetailRules.showBitButton("무릎", loggedIn = true, enabled = false))
    }

    @Test fun `붙이기 - 빈칸이면 그대로, 끝 공백 정리 후 한 칸, 줄바꿈 뒤엔 공백 없이`() {
        assertEquals(pain.text, BitDetailRules.appendHint("", pain))
        assertEquals("무릎이요 ${pain.text}", BitDetailRules.appendHint("무릎이요   ", pain))
        assertEquals("무릎이요\n${pain.text}", BitDetailRules.appendHint("무릎이요\n", pain))
        assertNull(BitDetailRules.appendHint("가".repeat(495), pain))
    }

    @Test fun `지우기 - 첫 번째 것만, 공백 한 칸으로 정리, 줄바꿈 보존`() {
        assertEquals("앞 뒤", BitDetailRules.removeHint("앞 ${pain.text} 뒤", pain))
        assertEquals("앞", BitDetailRules.removeHint("앞 ${pain.text}", pain))
        assertEquals("앞\n뒤", BitDetailRules.removeHint("앞\n${pain.text} 뒤", pain))
        assertEquals("${pain.text}", BitDetailRules.removeHint("${pain.text} ${pain.text}", pain))
        assertEquals("없음", BitDetailRules.removeHint("없음", pain))
    }

    @Test fun `칸 한도 500`() {
        assertEquals(500, BitDetailRules.clamp("가".repeat(600)).length)
        assertEquals("짧음", BitDetailRules.clamp("짧음"))
    }

    @Test fun `링크 - 채운 뒤엔 고쳐도 유지, 나가기 뒤엔 고치면 버림, 다시 누르면 나가기 것만 이어감`() {
        val filled = BitDetailRules.Link(9, "정리 글", filled = true)
        assertEquals(filled, BitDetailRules.afterEdit(filled, "정리 글 + 내가 고침"))
        assertNull(BitDetailRules.resumeId(filled))

        val kept = BitDetailRules.Link(9, "원래 글", filled = false)
        assertEquals(kept, BitDetailRules.afterEdit(kept, "원래 글"))
        assertNull(BitDetailRules.afterEdit(kept, "원래 글!"))
        assertEquals(9, BitDetailRules.resumeId(kept))
    }

    @Test fun `결과 반영 - Fill 은 칸을 채우고 filled 링크, Keep 은 글 그대로 이어가기 링크`() {
        val r1 = BitOutcomeReducer.apply(BitRefineOutcome.Fill("정리\n· 무릎", 9), "원래", null, true)
        assertEquals("정리\n· 무릎", r1.newText)
        assertEquals(BitDetailRules.Link(9, "정리\n· 무릎", true), r1.link)

        val r2 = BitOutcomeReducer.apply(BitRefineOutcome.Keep(9), "원래", null, true)
        assertNull(r2.newText)
        assertEquals(BitDetailRules.Link(9, "원래", false), r2.link)
    }

    @Test fun `결과 반영 - Discard·Disabled·Keep(null) 은 채운 예전 링크만 남긴다`() {
        val filled = BitDetailRules.Link(3, "정리", true)
        val kept = BitDetailRules.Link(4, "원래", false)
        assertNull(BitOutcomeReducer.apply(BitRefineOutcome.Discard, "원래", kept, true).link)
        assertEquals(filled, BitOutcomeReducer.apply(BitRefineOutcome.Discard, "정리", filled, true).link)
        val dis = BitOutcomeReducer.apply(BitRefineOutcome.Disabled, "원래", kept, true)
        assertFalse(dis.bitEnabled)
        assertNull(dis.link)
        assertEquals(filled, BitOutcomeReducer.apply(BitRefineOutcome.Keep(null), "정리", filled, true).link)
        assertEquals(kept, BitOutcomeReducer.apply(null, "원래", kept, true).link)
    }

    @Test fun `결과 반영 - 정리 글이 500자를 넘으면 잘라 채운다`() {
        val r = BitOutcomeReducer.apply(BitRefineOutcome.Fill("나".repeat(700), 1), "", null, true)
        assertEquals(500, r.newText!!.length)
    }
}
