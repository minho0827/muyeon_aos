package com.muyeon.app.ui.gift

import com.muyeon.domain.model.gift.GiftEventCard
import com.muyeon.domain.model.gift.GiftEventCardState
import org.junit.Assert.assertEquals
import org.junit.Test

class GiftRulesFeedEventsTest {
    private fun card(code: String, state: GiftEventCardState = GiftEventCardState.OFF) =
        GiftEventCard(code, code, null, null, state, "/events/$code", null)

    @Test fun `종료는 빼고 최대 2장`() {
        val r = GiftRules.feedEventCards(listOf(card("a", GiftEventCardState.ENDED), card("b"), card("c"), card("d")), gift = null)
        assertEquals(listOf("b", "c"), r.map { it.code })
    }

    @Test fun `진행 카드가 보이면 스타일 오픈 이벤트는 뺀다`() {
        val gift = GiftCardUiState.Intro(10, null)
        val r = GiftRules.feedEventCards(listOf(card("style_open", GiftEventCardState.PROGRESS), card("friend_invite")), gift)
        assertEquals(listOf("friend_invite"), r.map { it.code })
    }

    @Test fun `글이 적어도 카드는 글 뒤에 붙는다`() {
        val r = GiftRules.entries(emptyList(), event = false, firstPostAmount = null, eventCards = listOf(card("x"), card("y")))
        assertEquals(listOf("ev_x", "ev_y"), r.map { it.key })
    }
}
