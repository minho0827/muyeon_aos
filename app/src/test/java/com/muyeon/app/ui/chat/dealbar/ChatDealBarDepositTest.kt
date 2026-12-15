package com.muyeon.app.ui.chat.dealbar

import com.muyeon.app.ui.chat.dealbar.DealAction.ACCEPT
import com.muyeon.app.ui.chat.dealbar.DealAction.CALL
import com.muyeon.app.ui.chat.dealbar.DealAction.DEPOSIT_ASK
import com.muyeon.app.ui.chat.dealbar.DealAction.DEPOSIT_CHANGE
import com.muyeon.app.ui.chat.dealbar.DealAction.DEPOSIT_PAY
import com.muyeon.app.ui.chat.dealbar.DealAction.DEPOSIT_SET
import com.muyeon.app.ui.chat.dealbar.DealAction.CHECK_PROPOSAL
import com.muyeon.app.ui.chat.dealbar.DealAction.SCHEDULE
import com.muyeon.app.ui.chat.dealbar.DealAction.VIEW_MY_QUOTE
import com.muyeon.app.ui.chat.dealbar.DealAction.VIEW_QUOTES
import com.muyeon.domain.model.deposit.DepositRole
import com.muyeon.domain.model.deposit.RoomDeposit
import com.muyeon.domain.model.deposit.RoomDepositState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-14 딜 바 예약금 규칙(docs/lesson-deposit-client-spec.md 딜 바 표). */
class ChatDealBarDepositTest {
    private fun dep(
        state: RoomDepositState = RoomDepositState.NONE, role: DepositRole = DepositRole.STUDENT, amount: Int? = null,
        canSet: Boolean = false, canPay: Boolean = false, canRequest: Boolean = false, highlight: Boolean = false, hint: String? = null,
    ) = RoomDeposit(
        state, depositId = if (amount != null) 9 else null, amount = amount, lessonFee = 50000, remainingAmount = null, myRole = role,
        canSet = canSet, canPay = canPay, canRequest = canRequest, canCancel = false, refundPreview = null, paidAt = null, scheduleId = null,
        highlight = highlight, hint = hint, choices = emptyList(),
    )

    private fun input(role: String = "customer", step: String = "RESPONDED", d: RoomDeposit?, revealed: Boolean = false, pair: String = "MEMBER_TEACHER") = DealBarInput(
        pair = pair, myRole = role, locked = false, step = step, title = "발레 레슨", priceText = "회당 50,000원", scheduleText = null,
        lessonId = 7, canAccept = true, proposalWaiting = false, proposalAwaitingMe = false, contactRevealed = revealed,
        cyclesCount = 1, hasQuote = true, deposit = d,
    )

    private fun bar(i: DealBarInput) = ChatDealBarResolver.resolve(i)!!

    @Test fun `deposit null 이면 예전과 똑같다`() {
        val old = bar(input(d = null))
        assertEquals(listOf(VIEW_QUOTES, ACCEPT), old.actions)
        assertNull(old.depositStatus); assertNull(old.highlightAction); assertNull(old.hint)
        assertEquals(old, bar(input(d = dep(state = RoomDepositState.UNAVAILABLE, canRequest = true))))
    }

    @Test fun `학생 결제 대기 - 결제 버튼이 첫 자리(채택 빠짐), 상태 글 주황`() {
        val b = bar(input(d = dep(RoomDepositState.REQUESTED, amount = 20000, canPay = true)))
        assertEquals(listOf(DEPOSIT_PAY, VIEW_QUOTES), b.actions)
        assertEquals(DepositStatusLine.StudentRequested(20000), b.depositStatus)
        assertEquals(true, b.statusEmphasis)
    }

    @Test fun `학생 예약금 없음 - 기존 버튼 + 예약금 요청`() {
        assertEquals(listOf(VIEW_QUOTES, ACCEPT, DEPOSIT_ASK), bar(input(d = dep(canRequest = true))).actions)
        // 요청할 수 없으면(24시간 안 다시 요청 등) 그대로
        assertEquals(listOf(VIEW_QUOTES, ACCEPT), bar(input(d = dep(canRequest = false))).actions)
    }

    @Test fun `3개를 넘으면 받은 제안 보기를 뺀다`() {
        val b = bar(input(step = "ACCEPTED", revealed = true, d = dep(canRequest = true)).copy(proposalAwaitingMe = true))
        assertEquals(listOf(CHECK_PROPOSAL, CALL, DEPOSIT_ASK), b.actions)
    }

    @Test fun `학생 결제 완료 - 레슨 확정 + 기존 채택 후 버튼`() {
        val b = bar(input(step = "ACCEPTED", revealed = true, d = dep(RoomDepositState.PAID, amount = 20000)))
        assertEquals(DepositStatusLine.Paid, b.depositStatus)
        assertEquals(listOf(VIEW_QUOTES, CALL), b.actions)
    }

    @Test fun `강사 예약금 없음 - 예약금 설정이 주색 첫 버튼`() {
        val b = bar(input(role = "pro", d = dep(role = DepositRole.TEACHER, canSet = true)))
        assertEquals(listOf(DEPOSIT_SET, VIEW_MY_QUOTE), b.actions)
        assertEquals(true, b.statusEmphasis)
    }

    @Test fun `강사 결제 대기 - 상태 글 + 예약금 바꾸기(보조)`() {
        val b = bar(input(role = "pro", d = dep(RoomDepositState.REQUESTED, DepositRole.TEACHER, amount = 30000, canSet = true)))
        assertEquals(listOf(VIEW_MY_QUOTE, DEPOSIT_CHANGE), b.actions)
        assertEquals(DepositStatusLine.TeacherRequested(30000), b.depositStatus)
        assertEquals(false, b.statusEmphasis)
        val noSet = bar(input(role = "pro", d = dep(RoomDepositState.REQUESTED, DepositRole.TEACHER, amount = 30000, canSet = false)))
        assertEquals(listOf(VIEW_MY_QUOTE), noSet.actions)
    }

    @Test fun `강사 결제 완료 - 기존 약속잡기`() {
        val b = bar(input(role = "pro", step = "ACCEPTED", d = dep(RoomDepositState.PAID, DepositRole.TEACHER, amount = 20000)))
        assertEquals(listOf(SCHEDULE), b.actions)
        assertNull(b.depositStatus)
    }

    @Test fun `강조면 예약금 버튼에 링, 안내 줄은 서버 hint`() {
        val b = bar(input(d = dep(canRequest = true, highlight = true, hint = "강사님께 예약금 설정을 요청할 수 있어요.")))
        assertEquals(DEPOSIT_ASK, b.highlightAction)
        assertEquals("강사님께 예약금 설정을 요청할 수 있어요.", b.hint)
        val off = bar(input(d = dep(canRequest = true, highlight = false, hint = "x")))
        assertNull(off.highlightAction); assertNull(off.hint)
    }

    @Test fun `학원 방은 예약금을 얹지 않는다`() {
        val b = bar(input(pair = "ACADEMY_TEACHER", d = dep(canRequest = true)))
        assertEquals(false, b.actions.contains(DEPOSIT_ASK))
    }
}
