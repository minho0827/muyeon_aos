package com.muyeon.app.ui.quote

import com.muyeon.app.ui.quote.QuoteIntroRule.Answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 12-19 강사 찾기 안내 — 처음 가입한 회원에게 한 번만 · 비회원은 기기 한 번. */
class QuoteIntroRuleTest {
    private fun show(
        targeted: Boolean = false, loggedIn: Boolean = true, answer: Answer = Answer.DUE,
        acct: Boolean = false, guest: Boolean = false, legacy: Boolean = false,
    ) = QuoteIntroRule.shouldShow(targeted, loggedIn, answer, acct, guest, legacy)

    @Test fun parseDue() = assertEquals(Answer.DUE, QuoteIntroRule.parse("""{"flags":{},"quoteIntroDue":true}"""))
    @Test fun parseNotDue() = assertEquals(Answer.NOT_DUE, QuoteIntroRule.parse("""{"flags":{},"quoteIntroDue":false}"""))
    @Test fun parseOldServer() = assertEquals(Answer.NO_FIELD, QuoteIntroRule.parse("""{"flags":{}}"""))
    @Test fun parseFailed() = assertEquals(Answer.FAILED, QuoteIntroRule.parse(null))

    @Test fun newMemberSees() = assertTrue(show())
    @Test fun oldMemberNot() = assertFalse(show(answer = Answer.NOT_DUE))
    @Test fun targetedNever() = assertFalse(show(targeted = true))
    @Test fun closedOnThisDeviceNot() = assertFalse(show(acct = true))
    @Test fun failedNot() = assertFalse(show(answer = Answer.FAILED))
    @Test fun oldServerUsesDevice() { assertTrue(show(answer = Answer.NO_FIELD)); assertFalse(show(answer = Answer.NO_FIELD, legacy = true)) }
    @Test fun guestOnce() { assertTrue(show(loggedIn = false, answer = Answer.FAILED)); assertFalse(show(loggedIn = false, guest = true)) }
    @Test fun guestSeenOnOldAppNot() = assertFalse(show(loggedIn = false, legacy = true))
}
