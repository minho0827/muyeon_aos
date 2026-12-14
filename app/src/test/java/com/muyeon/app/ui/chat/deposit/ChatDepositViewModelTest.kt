package com.muyeon.app.ui.chat.deposit

import androidx.lifecycle.SavedStateHandle
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.PayoutAccountInput
import com.muyeon.domain.repository.LessonDepositRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatDepositViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    class Repo : LessonDepositRepository {
        var options: ApiResult<DepositOptions> = ApiResult.Success(DepositOptions(listOf(10000, 20000), 0.15, true, "depositSettlement"))
        var setResult: ApiResult<Unit> = ApiResult.Success(Unit)
        val calls = mutableListOf<String>()
        override suspend fun options(roomId: Int) = options.also { calls += "options" }
        override suspend fun consent(): ApiResult<Unit> { calls += "consent"; return ApiResult.Success(Unit) }
        override suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit> { calls += "set:$amount"; delay(10); return setResult }
        override suspend fun cancelRequest(depositId: Int): ApiResult<Unit> { calls += "cancel:$depositId"; delay(10); return ApiResult.Success(Unit) }
        override suspend fun ask(roomId: Int): ApiResult<Unit> { calls += "ask"; delay(100); return ApiResult.Success(Unit) }
        override suspend fun studentCancel(depositId: Int): ApiResult<Unit> { calls += "studentCancel:$depositId"; return ApiResult.Success(Unit) }
        override suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage> = error("x")
        override suspend fun payoutAccount(): ApiResult<PayoutAccount> = error("x")
        override suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount> = error("x")
    }

    @Test fun `시트 - 동의 체크 전 보내기 막힘, 동의 먼저 보내고 설정`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = ChatDepositViewModel(5, SavedStateHandle(), repo)
        vm.openSheet(); advanceUntilIdle()
        val c = vm.sheet.value as DepositSheetUiState.Content
        assertFalse(c.canSend)
        vm.pick(20000); assertFalse((vm.sheet.value as DepositSheetUiState.Content).canSend)
        vm.pick(30000); assertEquals(20000, (vm.sheet.value as DepositSheetUiState.Content).selected) // 고를 수 없는 값 무시
        vm.toggleConsent(true); assertTrue((vm.sheet.value as DepositSheetUiState.Content).canSend)
        val events = mutableListOf<DepositEvent>()
        val job = launch { vm.events.toList(events) }
        vm.send(); vm.send() // 연타
        advanceUntilIdle()
        assertEquals(listOf("options", "consent", "set:20000"), repo.calls)
        assertNull(vm.sheet.value)
        assertTrue(events.first() is DepositEvent.Changed)
        job.cancel()
    }

    @Test fun `428 이면 동의 줄을 다시 보이고 시트 유지`() = runTest(dispatcher) {
        val repo = Repo().apply {
            options = ApiResult.Success(DepositOptions(listOf(10000), 0.15, false, "depositSettlement"))
            setResult = ApiResult.Error(RuntimeException(), "예약금 정산 약관에 먼저 동의해 주세요.", 428, "DEPOSIT_CONSENT_REQUIRED")
        }
        val vm = ChatDepositViewModel(5, SavedStateHandle(), repo)
        vm.openSheet(); advanceUntilIdle()
        vm.pick(10000); vm.send(); advanceUntilIdle()
        val c = vm.sheet.value as DepositSheetUiState.Content
        assertTrue(c.consentRequired); assertFalse(c.consentChecked); assertFalse(c.sending)
    }

    @Test fun `빈 선택지는 Empty, 오류는 Error`() = runTest(dispatcher) {
        val repo = Repo().apply { options = ApiResult.Success(DepositOptions(emptyList(), 0.15, false, "d")) }
        val vm = ChatDepositViewModel(5, SavedStateHandle(), repo)
        vm.openSheet(); advanceUntilIdle()
        assertEquals(DepositSheetUiState.Empty, vm.sheet.value)
        repo.options = ApiResult.Error(RuntimeException(), "x")
        vm.closeSheet(); vm.openSheet(); advanceUntilIdle()
        assertTrue(vm.sheet.value is DepositSheetUiState.Error)
    }

    @Test fun `프로세스 종료 뒤 시트·고른 금액·동의가 살아난다`() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf(ChatDepositViewModel.KEY_SHEET to true, ChatDepositViewModel.KEY_AMOUNT to 20000, ChatDepositViewModel.KEY_CONSENT to true))
        val vm = ChatDepositViewModel(5, handle, Repo())
        advanceUntilIdle()
        val c = vm.sheet.value as DepositSheetUiState.Content
        assertEquals(20000, c.selected); assertTrue(c.consentChecked)
    }

    @Test fun `요청 중 연타는 한 번만`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = ChatDepositViewModel(5, SavedStateHandle(), repo)
        vm.ask(); vm.ask(); vm.ask()
        assertTrue(vm.busy.value)
        advanceUntilIdle()
        assertEquals(listOf("ask"), repo.calls)
        assertFalse(vm.busy.value)
    }

    @Test fun `확인 창은 저장돼 살아나고 확인하면 취소 호출`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val repo = Repo()
        val vm = ChatDepositViewModel(5, handle, repo)
        vm.askCancelRequest(9)
        val revived = ChatDepositViewModel(5, handle, repo)
        assertEquals(DepositConfirm.CancelRequest(9), revived.confirm.value)
        revived.confirmCurrent(); advanceUntilIdle()
        assertEquals(listOf("cancel:9"), repo.calls)
        assertNull(revived.confirm.value)
        assertEquals(DepositConfirm.StudentCancel(3, 15000, "a|b"), DepositConfirm.decode(DepositConfirm.StudentCancel(3, 15000, "a|b").encode()))
    }
}
