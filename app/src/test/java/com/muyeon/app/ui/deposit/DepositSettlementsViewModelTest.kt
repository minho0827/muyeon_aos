package com.muyeon.app.ui.deposit

import com.muyeon.app.ui.deposit.settlement.DepositSettlementsUiState
import com.muyeon.app.ui.deposit.settlement.DepositSettlementsViewModel
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.PayoutAccountInput
import com.muyeon.domain.model.deposit.SettlementStatus
import com.muyeon.domain.repository.LessonDepositRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DepositSettlementsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun row(id: Long) = DepositSettlement(id, "학생$id", null, "2026-12-14T00:00:00Z", 20000, 3000, 17000, SettlementStatus.HOLD, 0)
    private val sum = DepositSettlementSummary(17000, 0, 0, 0, "2026-12-15", 0)

    private class Repo(val pages: Map<String?, DepositSettlementPage>) : LessonDepositRepository {
        val cursors = mutableListOf<String?>()
        var fail = false
        override suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage> {
            cursors += cursor
            return if (fail) ApiResult.Error(RuntimeException(), "x") else ApiResult.Success(pages.getValue(cursor))
        }
        override suspend fun payoutAccount(): ApiResult<PayoutAccount> = ApiResult.Success(PayoutAccount(false, null, null, null, null))
        override suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount> = error("x")
        override suspend fun options(roomId: Int): ApiResult<DepositOptions> = error("x")
        override suspend fun consent(): ApiResult<Unit> = error("x")
        override suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit> = error("x")
        override suspend fun cancelRequest(depositId: Int): ApiResult<Unit> = error("x")
        override suspend fun ask(roomId: Int): ApiResult<Unit> = error("x")
        override suspend fun studentCancel(depositId: Int): ApiResult<Unit> = error("x")
    }

    @Test fun `페이지 이어 받기, 당겨서 새로 고침은 1쪽부터 통째로`() = runTest(dispatcher) {
        val repo = Repo(mapOf(
            null to DepositSettlementPage(listOf(row(3), row(2)), "2", sum),
            "2" to DepositSettlementPage(listOf(row(1)), null, sum),
        ))
        val vm = DepositSettlementsViewModel(repo)
        advanceUntilIdle()
        vm.loadMore(); advanceUntilIdle()
        val c = vm.state.value.list as DepositSettlementsUiState.Content
        assertEquals(listOf(3L, 2L, 1L), c.items.map { it.id })
        assertEquals(17000, c.summary.pendingTotal)
        vm.refresh(); advanceUntilIdle()
        val r = vm.state.value.list as DepositSettlementsUiState.Content
        assertEquals(listOf(3L, 2L), r.items.map { it.id })
        assertEquals(listOf<String?>(null, "2", null), repo.cursors)
    }

    @Test fun `빈 화면과 오류, 당겨서 실패면 보던 내용 유지`() = runTest(dispatcher) {
        val repo = Repo(mapOf(null to DepositSettlementPage(emptyList(), null, sum)))
        val vm = DepositSettlementsViewModel(repo)
        advanceUntilIdle()
        assertTrue(vm.state.value.list is DepositSettlementsUiState.Empty)
        repo.fail = true
        vm.refresh(); advanceUntilIdle()
        assertTrue(vm.state.value.list is DepositSettlementsUiState.Empty)
        vm.load(); advanceUntilIdle()
        assertTrue(vm.state.value.list is DepositSettlementsUiState.Error)
    }
}
