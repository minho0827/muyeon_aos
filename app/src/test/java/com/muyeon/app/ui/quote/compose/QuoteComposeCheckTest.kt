package com.muyeon.app.ui.quote.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-20 B안 — 누르면 빠진 칸 첫째로(화면 순서) · 알림 문구. */
class QuoteComposeCheckTest {
    private val dep = "예약금은 레슨 금액의 50% 이하"

    @Test fun `다 채우면 없음`() {
        assertNull(QuoteComposeCheck.firstMissing("안녕하세요", true, 60, null))
        assertNull(QuoteComposeCheck.firstMissing("안녕하세요", false, null, null))
    }

    @Test fun `화면 순서 — 수업 길이 · 예약금 · 메시지`() {
        assertEquals(QuoteComposeMissing.DURATION, QuoteComposeCheck.firstMissing(" ", true, null, dep))
        assertEquals(QuoteComposeMissing.DEPOSIT, QuoteComposeCheck.firstMissing(" ", true, 60, dep))
        assertEquals(QuoteComposeMissing.MESSAGE, QuoteComposeCheck.firstMissing("  \n", true, 60, null))
        assertEquals(listOf(QuoteComposeMissing.DURATION, QuoteComposeMissing.DEPOSIT, QuoteComposeMissing.MESSAGE), QuoteComposeCheck.missing("", true, null, dep))
    }

    @Test fun `알림 문구`() {
        assertEquals("견적 메시지를 입력해 주세요", QuoteComposeCheck.toast(QuoteComposeMissing.MESSAGE, null))
        assertEquals("회당 수업 길이를 골라 주세요", QuoteComposeCheck.toast(QuoteComposeMissing.DURATION, null))
        assertEquals(dep, QuoteComposeCheck.toast(QuoteComposeMissing.DEPOSIT, dep))
    }
}
