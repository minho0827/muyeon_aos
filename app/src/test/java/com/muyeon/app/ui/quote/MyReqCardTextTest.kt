package com.muyeon.app.ui.quote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 12-19 내 레슨 요청 카드 글 · 마감 판정. */
class MyReqCardTextTest {
    private fun q(status: String? = "OPEN", open: Boolean? = null, expired: Boolean? = null, title: String? = null, days: List<String>? = null, times: List<String>? = null) =
        MyQuoteSummary(1, "ballet", "서울 강서구", status, "2026-12-19T03:00:00.000Z", 2, null, expired, null, null, null, null, null,
            cardTitle = title, dayLabels = days, timeLabels = times, open = open, expiresAt = "2026-12-22T03:00:00.000Z")

    @Test fun serverOpenWins() { assertFalse(MyReqCardText.isDone(q(status = "EXPIRED", open = true))); assertTrue(MyReqCardText.isDone(q(open = false))) }
    @Test fun oldServerStatus() { assertFalse(MyReqCardText.isDone(q())); assertTrue(MyReqCardText.isDone(q(status = "MATCHED"))); assertTrue(MyReqCardText.isDone(q(expired = true))) }
    @Test fun titleFromServer() = assertEquals("주 2회 · 오전", MyReqCardText.title(q(title = "주 2회 · 오전")))
    @Test fun dayTime() = assertEquals("월 · 수 저녁", MyReqCardText.dayTime(q(days = listOf("월", "수"), times = listOf("저녁"))))
    @Test fun dayTimeEmpty() = assertEquals("-", MyReqCardText.dayTime(q()))
    @Test fun daysLeft() = assertEquals(3L, MyReqCardText.daysLeft("2026-12-22T03:00:00.000Z", LocalDate.of(2026, 12, 19)))
    @Test fun md() = assertEquals("12/19", MyReqCardText.md("2026-12-19T03:00:00.000Z"))
}
