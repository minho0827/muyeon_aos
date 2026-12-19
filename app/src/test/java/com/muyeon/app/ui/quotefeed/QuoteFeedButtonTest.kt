package com.muyeon.app.ui.quotefeed

import com.muyeon.app.ui.quotefeed.components.QuoteFeedButton
import com.muyeon.app.ui.quotefeed.components.quoteFeedButton
import com.muyeon.domain.model.quotefeed.QuoteFeedItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-19 '레슨을 찾는 회원' 새 카드 버튼 글 — 홈 가로 줄과 전체보기(일반 회원 · 비회원)가 같다. */
class QuoteFeedButtonTest {
    private fun q(mine: Boolean) = QuoteFeedItem(
        id = 1, categoryId = "ballet", region = null, days = emptyList(), times = emptyList(), formats = emptyList(),
        createdAt = null, isMine = mine, canRespond = false, guestRequest = false,
    )

    @Test fun `일반 회원 · 비회원은 '요청 보기'`() {
        assertEquals(QuoteFeedButton.VIEW, quoteFeedButton(q(mine = false), pro = false))
    }

    @Test fun `내 요청은 누구든 '내 요청 보기'`() {
        assertEquals(QuoteFeedButton.MINE, quoteFeedButton(q(mine = true), pro = false))
        assertEquals(QuoteFeedButton.MINE, quoteFeedButton(q(mine = true), pro = true))
    }

    @Test fun `강사 · 학원은 카드 기본 글(견적 보내기 · 보낸 견적)`() {
        assertEquals(QuoteFeedButton.CARD_DEFAULT, quoteFeedButton(q(mine = false), pro = true))
    }
}
