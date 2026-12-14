package com.muyeon.app.ui.deposit

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.deposit.payout.PayoutAccountUiState
import com.muyeon.app.ui.deposit.payout.PayoutAccountViewModel
import com.muyeon.app.ui.deposit.payout.PayoutDraftStore
import com.muyeon.app.ui.deposit.payout.PayoutEvent
import com.muyeon.app.ui.deposit.payout.PayoutForm
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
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
class PayoutAccountViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Drafts : PayoutDraftStore {
        var value: PayoutForm? = null
        override fun read(owner: Long?) = value
        override fun write(owner: Long?, form: PayoutForm?) { value = form?.takeUnless { it.isBlank } }
    }
    private val tokens = object : TokenStore { override fun accessToken() = "t"; override fun myUserId() = 1L }

    private class Repo : LessonDepositRepository {
        var account = PayoutAccount(false, null, null, null, null, identityVerified = true, verifiedNameMasked = "김*용")
        var loads = 0
        var save: ApiResult<PayoutAccount>? = null
        val saves = mutableListOf<PayoutAccountInput>()
        override suspend fun payoutAccount(): ApiResult<PayoutAccount> { loads++; return ApiResult.Success(account) }
        override suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount> {
            saves += input; delay(50)
            return save ?: ApiResult.Success(PayoutAccount(true, input.bankCode, input.bankName, "******7890", input.holderName, true, "김*용"))
        }
        override suspend fun options(roomId: Int): ApiResult<DepositOptions> = error("x")
        override suspend fun consent(): ApiResult<Unit> = error("x")
        override suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit> = error("x")
        override suspend fun cancelRequest(depositId: Int): ApiResult<Unit> = error("x")
        override suspend fun ask(roomId: Int): ApiResult<Unit> = error("x")
        override suspend fun studentCancel(depositId: Int): ApiResult<Unit> = error("x")
        override suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage> = error("x")
    }

    @Test fun `빈 계좌 - 쓰던 게 없으면 바로 나가고, 쓰면 팝업`() = runTest(dispatcher) {
        val vm = PayoutAccountViewModel(SavedStateHandle(), Repo(), tokens, Drafts())
        advanceUntilIdle()
        assertEquals(PayoutAccountUiState.Empty, vm.state.value.ui)
        assertTrue(vm.requestExit())
        vm.onNumber("12a3-4")
        assertEquals("123-4", vm.state.value.form.accountNumber)
        assertFalse(vm.requestExit())
        assertTrue(vm.state.value.askExit)
    }

    @Test fun `나가기는 남기고, 삭제하고 나가기는 지운다, 다시 열면 이어 쓴다`() = runTest(dispatcher) {
        val drafts = Drafts()
        val vm = PayoutAccountViewModel(SavedStateHandle(), Repo(), tokens, drafts)
        advanceUntilIdle()
        vm.pickBank("004"); vm.onNumber("1234567890"); vm.onHolder("홍길동")
        vm.requestExit(); vm.keepAndExit()
        assertEquals(PayoutForm("004", "1234567890", "홍길동"), drafts.value)
        val again = PayoutAccountViewModel(SavedStateHandle(), Repo(), tokens, drafts)
        advanceUntilIdle()
        assertEquals("1234567890", again.state.value.form.accountNumber)
        again.requestExit(); again.deleteAndExit()
        assertNull(drafts.value)
    }

    @Test fun `프로세스 종료 뒤 칸 값과 팝업이 살아난다`() = runTest(dispatcher) {
        val h = SavedStateHandle()
        val vm = PayoutAccountViewModel(h, Repo(), tokens, Drafts())
        advanceUntilIdle()
        vm.onHolder("김무용"); vm.requestExit()
        val revived = PayoutAccountViewModel(h, Repo(), tokens, Drafts())
        advanceUntilIdle()
        assertEquals("김무용", revived.state.value.form.holderName)
        assertTrue(revived.state.value.askExit)
    }

    @Test fun `저장 - 연타 한 번, 성공하면 임시 저장 지우고 Saved`() = runTest(dispatcher) {
        val repo = Repo(); val drafts = Drafts().apply { value = PayoutForm("088", "1112223334", "이") }
        val vm = PayoutAccountViewModel(SavedStateHandle(), repo, tokens, drafts)
        advanceUntilIdle()
        val events = mutableListOf<PayoutEvent>()
        val job = launch { vm.events.toList(events) }
        vm.save(); vm.save(); vm.save()
        advanceUntilIdle()
        assertEquals(1, repo.saves.size)
        assertEquals("1112223334", repo.saves[0].accountNumber)
        assertEquals("신한은행", repo.saves[0].bankName)
        assertNull(drafts.value)
        assertEquals(listOf<PayoutEvent>(PayoutEvent.Saved), events)
        assertTrue(vm.state.value.ui is PayoutAccountUiState.Content)
        assertTrue(vm.requestExit())
        job.cancel()
    }

    @Test fun `503 PAYOUT_KEY_MISSING 은 잠시 후 문구`() = runTest(dispatcher) {
        val repo = Repo().apply { save = ApiResult.Error(RuntimeException(), "서버 문구", 503, "PAYOUT_KEY_MISSING") }
        val vm = PayoutAccountViewModel(SavedStateHandle(), repo, tokens, Drafts())
        advanceUntilIdle()
        val events = mutableListOf<PayoutEvent>()
        val job = launch { vm.events.toList(events) }
        vm.pickBank("004"); vm.onNumber("1234567890"); vm.onHolder("홍길동"); vm.save()
        advanceUntilIdle()
        assertEquals(com.muyeon.app.R.string.payout_key_missing, (events.single() as PayoutEvent.Message).res)
        job.cancel()
    }

    @Test fun `본인인증 전이면 저장 꺼짐, 돌아오면 다시 받아 켜진다`() = runTest(dispatcher) {
        val repo = Repo().apply { account = account.copy(identityVerified = false, verifiedNameMasked = null) }
        val vm = PayoutAccountViewModel(SavedStateHandle(), repo, tokens, Drafts())
        advanceUntilIdle()
        vm.pickBank("004"); vm.onNumber("1234567890"); vm.onHolder("김무용")
        assertFalse(vm.state.value.identityVerified)
        assertFalse(vm.canSave)
        vm.save(); advanceUntilIdle()
        assertEquals(0, repo.saves.size)
        repo.account = repo.account.copy(identityVerified = true, verifiedNameMasked = "김*용")
        vm.onIdentityReturned(); advanceUntilIdle()
        assertEquals(2, repo.loads)
        assertTrue(vm.canSave)
        assertEquals("김*용", vm.state.value.verifiedNameMasked)
        assertEquals("김무용", vm.state.value.form.holderName)
    }

    @Test fun `409 는 안내 띠 아래, 422 는 예금주 칸 아래 서버 글 그대로`() = runTest(dispatcher) {
        val repo = Repo().apply { save = ApiResult.Error(RuntimeException(), "예금주 이름이 본인인증 이름과 달라요.", 422, "HOLDER_NAME_MISMATCH") }
        val h = SavedStateHandle()
        val vm = PayoutAccountViewModel(h, repo, tokens, Drafts())
        advanceUntilIdle()
        vm.pickBank("004"); vm.onNumber("1234567890"); vm.onHolder("홍길동"); vm.save(); advanceUntilIdle()
        assertEquals("예금주 이름이 본인인증 이름과 달라요.", vm.state.value.holderError)
        assertEquals("예금주 이름이 본인인증 이름과 달라요.", PayoutAccountViewModel(h, repo, tokens, Drafts()).state.value.holderError)
        vm.onHolder("김무용")
        assertNull(vm.state.value.holderError)
        repo.save = ApiResult.Error(RuntimeException(), "정산 계좌를 등록하려면 본인인증을 먼저 해 주세요.", 409, "IDENTITY_REQUIRED")
        vm.save(); advanceUntilIdle()
        assertEquals("정산 계좌를 등록하려면 본인인증을 먼저 해 주세요.", vm.state.value.identityError)
        assertFalse(vm.state.value.identityVerified)
        assertFalse(vm.canSave)
    }
}
