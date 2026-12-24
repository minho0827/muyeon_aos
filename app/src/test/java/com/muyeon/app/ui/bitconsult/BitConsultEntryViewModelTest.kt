package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bitconsult.entry.BitConsultEntryViewModel
import com.muyeon.app.ui.bitconsult.entry.EntryEvent
import com.muyeon.app.ui.bitconsult.entry.EntryStage
import com.muyeon.app.ui.bitconsult.model.ConsultEntry
import com.muyeon.app.ui.bitconsult.model.ConsultNote
import com.muyeon.app.ui.bitconsult.model.EntryButton
import com.muyeon.app.ui.bitconsult.model.EntryConsent
import com.muyeon.app.ui.bitconsult.model.EntryPopup
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.model.PopupAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BitConsultEntryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakeConsultRepository()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val full = ConsultEntry(true, EntryPopup("t", "b", "y", "l"), EntryButton("비트와 상담하기", null), EntryConsent("c", null, emptyList(), "a", "n"))
    private fun vm() = BitConsultEntryViewModel(345, repo)

    @Test fun `꺼짐이면 아무것도 없다`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full.copy(enabled = false))
        val vm = vm(); vm.onScreenShown(); advanceUntilIdle()
        assertNull(vm.state.value.entry); assertEquals(EntryStage.NONE, vm.state.value.stage); assertEquals(emptyList<PopupAction>(), repo.popups)
    }

    @Test fun `실패면 조용히 숨는다`() = runTest(dispatcher) {
        val vm = vm(); vm.onScreenShown(); advanceUntilIdle()
        assertNull(vm.state.value.entry); assertEquals(EntryStage.NONE, vm.state.value.stage)
    }

    @Test fun `5초를 넘기면 늦게 온 답도 쓰지 않는다`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full); repo.entryDelay = 6_000
        val vm = vm(); vm.onScreenShown(); advanceUntilIdle()
        assertNull(vm.state.value.entry)
    }

    @Test fun `팝업은 1초 뒤 한 번`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full)
        val vm = vm(); vm.onScreenShown()
        advanceTimeBy(999); runCurrent(); assertEquals(EntryStage.NONE, vm.state.value.stage)
        advanceTimeBy(2); runCurrent(); assertEquals(EntryStage.POPUP, vm.state.value.stage)
        vm.popupLater(); vm.popupLater(); vm.onScreenShown(); vm.holdPopup(false); advanceUntilIdle()
        assertEquals(EntryStage.NONE, vm.state.value.stage)
        assertEquals(listOf(PopupAction.SHOWN, PopupAction.LATER), repo.popups)
    }

    @Test fun `알림 창이 떠 있으면 팝업을 미룬다`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full)
        val vm = vm(); vm.holdPopup(true); vm.onScreenShown(); advanceUntilIdle()
        assertEquals(EntryStage.NONE, vm.state.value.stage)
        vm.holdPopup(false); assertEquals(EntryStage.POPUP, vm.state.value.stage)
    }

    @Test fun `처음이면 동의 창, 두 번 눌러도 한 번 시작`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full)
        val vm = vm(); advanceUntilIdle()
        vm.open(); assertEquals(EntryStage.CONSENT, vm.state.value.stage)
        vm.agree(); vm.agree(); vm.dismissConsent(); advanceUntilIdle()
        assertEquals(1, repo.starts); assertEquals(EntryEvent.OpenRoom(12), vm.events.first()); assertEquals(EntryStage.NONE, vm.state.value.stage)
    }

    @Test fun `상담이 있으면 동의 없이 바로, 연타해도 한 번`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full.copy(conversationId = 7))
        val vm = vm(); advanceUntilIdle()
        vm.open(); vm.open()
        assertEquals(EntryEvent.OpenRoom(7), vm.events.first()); assertEquals(true, vm.state.value.opening); assertEquals(0, repo.starts)
        vm.onReturned(); assertEquals(false, vm.state.value.opening)
    }

    @Test fun `시작 실패면 창은 그대로 글만`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full); repo.roomResult = BitResult.Fail(429, "CONSULT_BUSY", "잠시 후")
        val vm = vm(); advanceUntilIdle(); vm.open(); vm.agree(); advanceUntilIdle()
        assertEquals(EntryStage.CONSENT, vm.state.value.stage); assertEquals(EntryEvent.Message("잠시 후"), vm.events.first())
    }

    @Test fun `견적서에서 빼기 — 실패하면 그대로`() = runTest(dispatcher) {
        repo.entryResult = BitResult.Ok(full.copy(note = ConsultNote("t", null, listOf(NoteRow("k", "l", "v")), null)))
        val vm = vm(); advanceUntilIdle()
        repo.removeResult = FakeConsultRepository.FAIL; vm.removeNote(); advanceUntilIdle(); assertNotNull(vm.state.value.entry?.note)
        repo.removeResult = BitResult.Ok(Unit); vm.removeNote(); advanceUntilIdle(); assertNull(vm.state.value.entry?.note)
    }
}
