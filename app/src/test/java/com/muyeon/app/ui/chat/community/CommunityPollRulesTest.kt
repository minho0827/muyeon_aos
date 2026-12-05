package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.chat.community.poll.CommunityPoll
import com.muyeon.app.ui.chat.community.poll.CommunityPollDraft
import com.muyeon.app.ui.chat.community.poll.CommunityPollImageDraft
import com.muyeon.app.ui.chat.community.poll.CommunityPollKind
import com.muyeon.app.ui.chat.community.poll.CommunityPollOption
import com.muyeon.app.ui.chat.community.poll.CommunityPollRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 투표 규칙(PACERA ChatPollLogic) — 비율 · 주 버튼 · 고르기 · 방송 합치기 · 남은 시간 · 만들기 초안. */
class CommunityPollRulesTest {

    private fun poll(mine: List<Int> = emptyList(), closedAt: String? = null, allowAdd: Boolean = true, canClose: Boolean = false) = CommunityPoll(
        id = 1, roomId = 7, messageId = 10, question = "q", allowAdd = allowAdd, closedAt = closedAt, myOptionIds = mine, canClose = canClose,
        options = listOf(CommunityPollOption(1, "a", voteCount = 1), CommunityPollOption(2, "b", voteCount = 2)),
    )

    @Test fun `비율 — 전체 표 기준 반올림, 표가 없으면 0`() {
        assertEquals(3, CommunityPollRules.totalVotes(poll()))
        assertEquals(33, CommunityPollRules.percent(1, 3))
        assertEquals(67, CommunityPollRules.percent(2, 3))
        assertEquals(0, CommunityPollRules.percent(0, 0))
    }

    @Test fun `주 버튼 — 마감 · 다시 투표 · 투표`() {
        assertEquals(CommunityPollRules.Primary.VOTE, CommunityPollRules.primary(poll(), editing = false))
        assertEquals(CommunityPollRules.Primary.REVOTE, CommunityPollRules.primary(poll(mine = listOf(1)), editing = false))
        assertEquals(CommunityPollRules.Primary.VOTE, CommunityPollRules.primary(poll(mine = listOf(1)), editing = true))
        assertEquals(CommunityPollRules.Primary.CLOSED, CommunityPollRules.primary(poll(closedAt = "x"), editing = true))
    }

    @Test fun `고르기·결과 보기·항목 추가`() {
        assertTrue(CommunityPollRules.canPick(poll(), false))
        assertFalse(CommunityPollRules.canPick(poll(mine = listOf(1)), false))
        assertTrue(CommunityPollRules.canPick(poll(mine = listOf(1)), true))
        assertFalse(CommunityPollRules.canPick(poll(closedAt = "x"), true))
        assertFalse(CommunityPollRules.showsResult(poll()))
        assertTrue(CommunityPollRules.showsResult(poll(mine = listOf(2))))
        assertTrue(CommunityPollRules.showsResult(poll(closedAt = "x")))
        assertTrue(CommunityPollRules.canAddOption(poll()))
        assertFalse(CommunityPollRules.canAddOption(poll(allowAdd = false)))
        assertFalse(CommunityPollRules.canAddOption(poll(closedAt = "x")))
    }

    @Test fun `항목 누름 — 하나 고르기는 바꾸기·다시 누르면 비움, 여러 개는 켜고 끄기`() {
        assertEquals(setOf(1), CommunityPollRules.toggle(emptySet(), 1, multiple = false))
        assertEquals(setOf(2), CommunityPollRules.toggle(setOf(1), 2, multiple = false))
        assertEquals(emptySet<Int>(), CommunityPollRules.toggle(setOf(1), 1, multiple = false))
        assertEquals(setOf(1, 2), CommunityPollRules.toggle(setOf(1), 2, multiple = true))
        assertEquals(setOf(2), CommunityPollRules.toggle(setOf(1, 2), 1, multiple = true))
    }

    @Test fun `방송 합치기 — 내 표·마감 권한은 지키고 없어진 항목 표는 뺀다`() {
        val current = poll(mine = listOf(1, 3), canClose = true)
        val merged = CommunityPollRules.mergeBroadcast(current, poll(canClose = false))
        assertEquals(listOf(1), merged.myOptionIds)
        assertTrue(merged.canClose)
        assertTrue(CommunityPollRules.mergeBroadcast(null, poll()).myOptionIds.isEmpty())
    }

    @Test fun `남은 시간 — 일·시간·분(올림), 지나면 null`() {
        val now = 1_000_000_000L
        assertEquals(CommunityPollRules.Remaining.Days(2), CommunityPollRules.remaining(now + 2 * 86_400_000L + 5, now))
        assertEquals(CommunityPollRules.Remaining.Hours(3), CommunityPollRules.remaining(now + 3 * 3_600_000L + 5, now))
        assertEquals(CommunityPollRules.Remaining.Minutes(2), CommunityPollRules.remaining(now + 61_000L, now))
        assertEquals(CommunityPollRules.Remaining.Minutes(1), CommunityPollRules.remaining(now + 1_000L, now))
        assertNull(CommunityPollRules.remaining(now, now))
    }

    // ───────── 만들기 초안 ─────────

    private val now = 1_800_000_000_000L

    @Test fun `초안 — 제목 + 항목 2개 이상이면 보낼 수 있다`() {
        val d = CommunityPollDraft(question = "점심", texts = listOf("김밥", " 김밥 ", ""))
        assertEquals(listOf("김밥"), d.optionKeys)   // 공백·중복 제외
        assertFalse(d.isReady(now))
        assertTrue(d.copy(texts = listOf("김밥", "라면")).isReady(now))
        assertFalse(d.copy(question = " ", texts = listOf("a", "b")).isReady(now))
        assertFalse(d.copy(question = "x".repeat(CommunityPollRules.QUESTION_MAX + 1), texts = listOf("a", "b")).isReady(now))
    }

    @Test fun `초안 — 마감은 지금 뒤 31일 안`() {
        val d = CommunityPollDraft(question = "q", texts = listOf("a", "b"))
        assertTrue(d.copy(endAtMs = now + 60_000).isReady(now))
        assertFalse(d.copy(endAtMs = now - 1).isReady(now))
        assertTrue(d.copy(endAtMs = now + 31 * 86_400_000L).isReady(now))
        assertFalse(d.copy(endAtMs = now + 31 * 86_400_000L + 1).isReady(now))
    }

    @Test fun `초안 — 사진은 다 올라가야, 종류 바꾸면 항목 비움`() {
        val img = CommunityPollDraft(
            question = "q", kind = CommunityPollKind.IMAGE,
            images = listOf(CommunityPollImageDraft("a", "content://a", "https://x/a"), CommunityPollImageDraft("b", "content://b")),
        )
        assertFalse(img.isReady(now))
        assertTrue(img.copy(images = img.images.map { it.copy(remoteUrl = "https://x/${it.key}") }).isReady(now))
        val changed = img.changeKind(CommunityPollKind.DATE)
        assertTrue(changed.images.isEmpty())
        assertFalse(changed.hasOptions)
    }

    @Test fun `초안 — 보낼 본문`() {
        val d = CommunityPollDraft(question = " 언제 ", kind = CommunityPollKind.DATE, dates = setOf("2026-12-08", "2026-12-06"), multiple = true, endAtMs = 0L)
        val j = d.requestJson { "ISO$it" }
        assertEquals("언제", j.getString("question"))
        assertEquals("DATE", j.getString("kind"))
        assertEquals("2026-12-06", j.getJSONArray("options").getJSONObject(0).getString("date"))
        assertTrue(j.getBoolean("multiple"))
        assertEquals("ISO0", j.getString("endsAt"))
        assertFalse(CommunityPollDraft(question = "q").requestJson { "x" }.has("endsAt"))
    }
}
