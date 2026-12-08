package com.muyeon.app.ui.gift

import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 스타일탭 오픈 이벤트 — 카드 상태 · 기간 글자 · 칸 끼우기 · 소켓 조건 · 500P 카드. */
class GiftRulesTest {
    private fun status(state: GiftEventState, open: Boolean = true, popup: Boolean = false) = GiftEventStatus(
        code = "style_open", title = "", goal = 10,
        startsAtIso = "2026-12-08T15:00:00.000Z", endsAtIso = "2027-03-08T14:59:59.000Z",
        open = open, state = state, ineligibleReason = null, best = null, phoneMasked = "010-****-1234", popup = popup,
    )

    private fun card(id: Long) = StyleCard(id, null, 1, 0, "", 0, 0, false, "VISIBLE", StyleAuthor(1, "a", null), null)

    @Test fun `카드는 켜짐 · 진행 달성 요청 때만`() {
        val p = GiftPeriod("12.9", "3.8")
        assertEquals(GiftCardUiState.Intro(10, p), GiftRules.card(status(GiftEventState.PROGRESS)))
        assertEquals(GiftCardUiState.Reached(10, p), GiftRules.card(status(GiftEventState.REACHED)))
        assertEquals(GiftCardUiState.Requested(10, p), GiftRules.card(status(GiftEventState.REQUESTED)))
        listOf(GiftEventState.SENT, GiftEventState.UNAVAILABLE, GiftEventState.ENDED, GiftEventState.OFF).forEach {
            assertNull(it.name, GiftRules.card(status(it)))
        }
        assertNull(GiftRules.card(status(GiftEventState.PROGRESS, open = false)))
        assertNull(GiftRules.card(null))
    }

    @Test fun `기간은 KST 월·일, 못 읽으면 null`() {
        assertEquals(GiftPeriod("12.9", "3.8"), GiftRules.period("2026-12-08T15:00:00.000Z", "2027-03-08T14:59:59.000Z"))
        assertNull(GiftRules.period("x", "2027-03-08T14:59:59Z"))
        assertNull(GiftRules.period(null, null))
    }

    @Test fun `칸 끼우기 — 2번째 이벤트, 4번째 500P, 글이 모자라면 뒤에`() {
        val keys = GiftRules.entries((1L..5L).map(::card), event = true, firstPostAmount = 500).map { it.key }
        assertEquals(listOf("s1", "gift_event", "s2", "first_post", "s3", "s4", "s5"), keys)
        assertEquals(listOf("s1", "s2", "s3", "first_post", "s4"), GiftRules.entries((1L..4L).map(::card), false, 500).map { it.key })
        assertEquals(listOf("s1", "gift_event", "first_post"), GiftRules.entries(listOf(card(1)), true, 500).map { it.key })
        // 이어 받기로 뒤에 붙어도 카드는 한 번, 같은 자리
        val more = GiftRules.entries((1L..40L).map(::card), true, 500).map { it.key }
        assertEquals(1, more.count { it == "gift_event" })
        assertEquals(1, more.indexOf("gift_event"))
        assertEquals(3, more.indexOf("first_post"))
        assertEquals(more.size, more.toSet().size)
    }

    @Test fun `소켓은 로그인 · 앞 · 진행 중일 때만`() {
        assertTrue(GiftRules.listens(true, true, status(GiftEventState.PROGRESS)))
        assertFalse(GiftRules.listens(false, true, status(GiftEventState.PROGRESS)))
        assertFalse(GiftRules.listens(true, false, status(GiftEventState.PROGRESS)))
        assertFalse(GiftRules.listens(true, true, status(GiftEventState.REACHED)))
        assertFalse(GiftRules.listens(true, true, status(GiftEventState.PROGRESS, open = false)))
        assertFalse(GiftRules.listens(true, true, null))
    }

    @Test fun `팝업은 달성 + 안 봄 + 아직 안 띄움`() {
        assertTrue(GiftRules.showsPopup(status(GiftEventState.REACHED, popup = true), alreadyShown = false))
        assertFalse(GiftRules.showsPopup(status(GiftEventState.REACHED, popup = true), alreadyShown = true))
        assertFalse(GiftRules.showsPopup(status(GiftEventState.REACHED, popup = false), alreadyShown = false))
        assertFalse(GiftRules.showsPopup(status(GiftEventState.REQUESTED, popup = true), alreadyShown = false))
    }

    @Test fun `500P 카드 — 금액 있고 혜택 줄이 받기·받음·대상 아님이 아닐 때`() {
        fun info(state: BenefitState) = BenefitsInfo(
            enabled = true,
            events = listOf(BenefitEvent("style_first_post", "", null, 500, state, null, 0, null, 0, 0, 0, 0, null)),
        )
        assertEquals(500L, GiftRules.firstPostAmount(500, null))
        assertNull(GiftRules.firstPostAmount(null, null))
        assertEquals(500L, GiftRules.firstPostAmount(500, info(BenefitState.PROGRESS)))
        assertEquals(500L, GiftRules.firstPostAmount(500, info(BenefitState.CONSENT)))
        assertNull(GiftRules.firstPostAmount(500, info(BenefitState.CLAIM)))
        assertNull(GiftRules.firstPostAmount(500, info(BenefitState.DONE)))
        assertNull(GiftRules.firstPostAmount(500, info(BenefitState.UNAVAILABLE)))
    }

    @Test fun `소켓 gift 몸 읽기`() {
        val g = com.muyeon.app.ui.style.realtime.StyleRealtimeEvent.parseGift(org.json.JSONObject("""{"code":"style_open","postId":5,"likes":10,"goal":10}"""))!!
        assertEquals(com.muyeon.domain.model.gift.GiftGoalSignal("style_open", 5, 10, 10), g)
        assertNull(com.muyeon.app.ui.style.realtime.StyleRealtimeEvent.parseGift(org.json.JSONObject("""{"postId":5}""")))
        assertNull(com.muyeon.app.ui.style.realtime.StyleRealtimeEvent.parseGift(org.json.JSONObject("""{"code":"style_open"}""")))
    }

    @Test fun `첫 쪽 금액은 받을 때 바뀌고, 실패면 그대로`() {
        val f = com.muyeon.app.ui.style.feed.StyleFeedRules
        val p0 = f.startFirst(com.muyeon.app.ui.style.feed.StyleChipPage(), pull = false)
        val ok = f.firstLoaded(p0, p0.generation, com.muyeon.domain.common.CursorFetch(listOf(card(1)), null, 1), firstPostReward = 500)
        assertEquals(500L, ok.firstPostReward)
        val p1 = f.startFirst(ok, pull = true)
        val failed = f.firstLoaded(p1, p1.generation, com.muyeon.domain.common.CursorFetch(emptyList(), null, 0, "x"))
        assertEquals(500L, failed.firstPostReward)
        val off = f.firstLoaded(p1, p1.generation, com.muyeon.domain.common.CursorFetch(listOf(card(1)), null, 1), firstPostReward = null)
        assertNull(off.firstPostReward)
    }
}
