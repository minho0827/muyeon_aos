package com.muyeon.app.ui.chat.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-04 말풍선 자리 규칙 — 시각(같은 사람·같은 분 묶음의 마지막) · 간격(5/14) · 목록 key · 맨 아래로 버튼 · 새 글 따라가기. */
class CommunityBubbleLayoutTest {

    private fun msg(id: Int, senderId: Int, at: String?, type: String = "TEXT", cid: String? = null) =
        CommunityMessage(
            id = id, roomId = 77, type = type, content = "m$id", createdAt = at, seq = id.takeIf { it > 0 }, clientMsgId = cid,
            sender = if (type == "SYSTEM") null else CommunityMember(memberId = senderId, name = "s$senderId"),
        )

    private val t0 = "2026-12-04T05:16:00.000Z"
    private val t0b = "2026-12-04T05:16:59.999Z"
    private val t1 = "2026-12-04T05:17:00.000Z"

    // ───────── 시각 ─────────

    @Test fun `같은 분 — 분 단위로 자른다`() {
        assertTrue(CommunityBubbleLayout.sameMinute(t0, t0b))
        assertFalse(CommunityBubbleLayout.sameMinute(t0b, t1))
        // 시각을 모르면 다른 분.
        assertFalse(CommunityBubbleLayout.sameMinute(null, t0))
        assertFalse(CommunityBubbleLayout.sameMinute(t0, "아님"))
    }

    @Test fun `시각 — 같은 사람·같은 분 묶음의 마지막 말풍선에만`() {
        val a1 = msg(1, 1, t0)
        val a2 = msg(2, 1, t0b)
        val a3 = msg(3, 1, t1)
        val b1 = msg(4, 2, t1)
        assertFalse(CommunityBubbleLayout.showsTime(a1, a2))   // 같은 사람·같은 분이 이어짐
        assertTrue(CommunityBubbleLayout.showsTime(a2, a3))    // 분이 바뀜
        assertTrue(CommunityBubbleLayout.showsTime(a3, b1))    // 사람이 바뀜
        assertTrue(CommunityBubbleLayout.showsTime(b1, null))  // 맨 아래
    }

    @Test fun `시각 — 시스템 글 앞에서 묶음이 끝나고 시스템 글은 시각이 없다`() {
        val a = msg(1, 1, t0)
        val sys = msg(2, 0, t0, type = "SYSTEM")
        assertTrue(CommunityBubbleLayout.showsTime(a, sys))
        assertFalse(CommunityBubbleLayout.showsTime(sys, null))
    }

    @Test fun `시각 — 보내는 중 내 글이 같은 분에 붙으면 앞 글 시각이 빠진다(말풍선 옆 칸이라 높이는 그대로)`() {
        val me = CommunityMember(memberId = 9, name = "나")
        val sent = CommunityMessage(id = 10, roomId = 77, content = "a", createdAt = t0, seq = 10, sender = me)
        val pending = CommunityMessage.pending(-1, 77, "b", me, "cid-1", t0b)
        assertFalse(CommunityBubbleLayout.showsTime(sent, pending))
        assertTrue(CommunityBubbleLayout.showsTime(pending, null))
    }

    // ───────── 간격 ─────────

    @Test fun `간격 — 맨 위 0, 같은 사람 5, 사람 바뀜·시스템 14`() {
        val a1 = msg(1, 1, t0)
        val a2 = msg(2, 1, t1)
        val b = msg(3, 2, t1)
        val sys = msg(4, 0, t1, type = "SYSTEM")
        assertEquals(0, CommunityBubbleLayout.gapAbove(null, a1))
        assertEquals(5, CommunityBubbleLayout.gapAbove(a1, a2))     // 분이 달라도 같은 사람이면 이어짐
        assertEquals(14, CommunityBubbleLayout.gapAbove(a2, b))
        assertEquals(14, CommunityBubbleLayout.gapAbove(b, sys))
        assertEquals(14, CommunityBubbleLayout.gapAbove(sys, msg(5, 2, t1)))
    }

    // ───────── 목록 key ─────────

    @Test fun `key — 보내는 중과 저장본이 같은 key(clientMsgId), 중복 clientMsgId 는 id 로`() {
        val me = CommunityMember(memberId = 9, name = "나")
        val pending = CommunityMessage.pending(-1, 77, "b", me, "cid-1", t0)
        val saved = msg(11, 9, t0, cid = "cid-1")
        assertEquals(CommunityBubbleLayout.itemKeys(listOf(pending)), CommunityBubbleLayout.itemKeys(listOf(saved)))

        val keys = CommunityBubbleLayout.itemKeys(listOf(msg(1, 1, t0), saved, msg(12, 9, t0, cid = "cid-1"), msg(13, 1, t0, cid = "")))
        assertEquals(listOf("i:1", "c:cid-1", "i:12", "i:13"), keys)
        assertEquals(keys.size, keys.toSet().size)
    }

    // ───────── 맨 아래로 버튼 · 새 글 따라가기 ─────────

    @Test fun `맨 아래로 — 바닥에서 한 화면 이상 올라갔을 때만`() {
        // 0번(맨 아래)이 보이면 그 칸이 가려진 만큼만 떨어져 있다.
        assertFalse(CommunityScrollRules.showsJumpDown(0, 0, listOf(100, 100), viewportPx = 1000))
        assertFalse(CommunityScrollRules.showsJumpDown(0, 999, listOf(100), viewportPx = 1000))
        assertTrue(CommunityScrollRules.showsJumpDown(0, 1000, listOf(100), viewportPx = 1000))
        // 앞 칸들은 보이는 칸 평균 높이로 어림한다 — 9칸 × 100 + 50 = 950 < 1000, 10칸 × 100 = 1000.
        assertFalse(CommunityScrollRules.showsJumpDown(9, 50, listOf(100, 100, 100), viewportPx = 1000))
        assertTrue(CommunityScrollRules.showsJumpDown(10, 0, listOf(100, 100, 100), viewportPx = 1000))
        // 아직 그려지지 않음(화면 높이 0)이면 숨김.
        assertFalse(CommunityScrollRules.showsJumpDown(50, 0, emptyList(), viewportPx = 0))
    }

    @Test fun `새 글 — 내 글은 늘 따라가고, 남의 글은 위를 읽는 중이면 그 자리`() {
        assertTrue(CommunityScrollRules.followsNew(mine = true, awayFromBottom = true))
        assertTrue(CommunityScrollRules.followsNew(mine = false, awayFromBottom = false))
        assertFalse(CommunityScrollRules.followsNew(mine = false, awayFromBottom = true))
    }
}
