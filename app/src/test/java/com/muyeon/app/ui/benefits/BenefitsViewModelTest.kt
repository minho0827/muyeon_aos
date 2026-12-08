package com.muyeon.app.ui.benefits

import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitClaim
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-08 혜택 ViewModel — 4상태 · 받기(두 번 누름 막기 · 알림 · 잔액) · 참여 동의. */
@OptIn(ExperimentalCoroutinesApi::class)
class BenefitsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(repo: FakeBenefitsRepo, access: BenefitsAccess = BenefitsAccess(FakePointsRepo(), repo, FakeTokens())) =
        BenefitsViewModel(repo, access)

    private fun TestScope.collect(vm: BenefitsViewModel): MutableList<BenefitsEvent> {
        val out = mutableListOf<BenefitsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { out += it } }
        return out
    }

    @Test fun enabled_maps_to_content_and_fills_access() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val access = BenefitsAccess(FakePointsRepo(), repo, FakeTokens())
        val v = vm(repo, access)
        advanceUntilIdle()
        val c = v.state.value.content as PointsUiState.Content
        assertEquals(1240L, c.data.balance)
        assertEquals(1240L, access.benefits.value?.balance)
    }

    @Test fun empty_events_is_still_content() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(BenefitsInfo(true, earn = true, balance = 0)) }
        val v = vm(repo)
        advanceUntilIdle()
        assertTrue((v.state.value.content as PointsUiState.Content).data.events.isEmpty())
    }

    @Test fun disabled_is_empty_and_error_is_error() = runTest(dispatcher) {
        val off = FakeBenefitsRepo().apply { info = ApiResult.Success(BenefitsInfo(false)) }
        val v1 = vm(off); advanceUntilIdle()
        assertEquals(PointsUiState.Empty, v1.state.value.content)

        val bad = FakeBenefitsRepo().apply { info = ApiResult.Error(RuntimeException(), "실패") }
        val v2 = vm(bad); advanceUntilIdle()
        assertEquals(PointsUiState.Error("실패"), v2.state.value.content)
    }

    @Test fun pull_failure_keeps_content() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val v = vm(repo); advanceUntilIdle()
        repo.info = ApiResult.Error(RuntimeException(), "실패")
        v.refresh(); advanceUntilIdle()
        assertTrue(v.state.value.content is PointsUiState.Content)
        assertEquals(false, v.state.value.refreshing)
    }

    @Test fun claim_once_toasts_and_updates_balance() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val access = BenefitsAccess(FakePointsRepo(), repo, FakeTokens())
        val v = vm(repo, access)
        val events = collect(v)
        advanceUntilIdle()
        val e = event(state = BenefitState.CLAIM, claimable = 30)
        repo.info = ApiResult.Success(BenefitsInfo(true, earn = true, balance = 1270, events = listOf(event())))
        val before = repo.benefitsCalls
        v.claim(e); v.claim(e) // 두 번 눌러도 한 번
        assertEquals(e.code, v.state.value.claiming)
        advanceUntilIdle()
        assertEquals(1, repo.claimCalls)
        assertNull(v.state.value.claiming)
        assertEquals(listOf<BenefitsEvent>(BenefitsEvent.Toast(BenefitsToast.Claimed(30))), events)
        assertEquals(1270L, (v.state.value.content as PointsUiState.Content).data.balance)
        assertEquals(1270L, access.benefits.value?.balance)
        assertEquals(before + 1, repo.benefitsCalls) // 받은 뒤 다시 받기
    }

    @Test fun claim_budget_out_toast() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { claimResult = ApiResult.Success(BenefitClaim(0, 0, true, null)) }
        val v = vm(repo)
        val events = collect(v)
        advanceUntilIdle()
        v.claim(event(state = BenefitState.CLAIM, claimable = 10)); advanceUntilIdle()
        assertEquals(listOf<BenefitsEvent>(BenefitsEvent.Toast(BenefitsToast.BudgetOut)), events)
    }

    @Test fun claim_ignored_when_not_claim_state() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val v = vm(repo); advanceUntilIdle()
        v.claim(event(state = BenefitState.PROGRESS)); advanceUntilIdle()
        assertEquals(0, repo.claimCalls)
    }

    @Test fun consent_agreed_closes_sheet_and_opens_style() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val v = vm(repo)
        val events = collect(v)
        advanceUntilIdle()
        v.openConsent(event(state = BenefitState.CONSENT))
        v.agree(); v.agree() // 두 번 눌러도 한 번
        assertTrue(v.state.value.consenting)
        v.dismissConsent() // 보내는 중에는 닫히지 않는다
        assertTrue(v.state.value.consent != null)
        advanceUntilIdle()
        assertEquals(1, repo.consentCalls)
        assertNull(v.state.value.consent)
        assertEquals(listOf<BenefitsEvent>(BenefitsEvent.OpenStyle), events)
    }

    @Test fun consent_ineligible_toasts_reason() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { consentResult = ApiResult.Success(BenefitConsentResult.Ineligible(BenefitIneligibleReason.AGE)) }
        val v = vm(repo)
        val events = collect(v)
        advanceUntilIdle()
        v.openConsent(event(state = BenefitState.CONSENT)); v.agree(); advanceUntilIdle()
        assertNull(v.state.value.consent)
        assertEquals(listOf<BenefitsEvent>(BenefitsEvent.Toast(BenefitsToast.Ineligible(BenefitIneligibleReason.AGE))), events)
    }

    @Test fun consent_error_keeps_sheet() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { consentResult = ApiResult.Error(RuntimeException(), "연결 실패") }
        val v = vm(repo)
        val events = collect(v)
        advanceUntilIdle()
        v.openConsent(event(state = BenefitState.CONSENT)); v.agree(); advanceUntilIdle()
        assertTrue(v.state.value.consent != null)
        assertEquals(false, v.state.value.consenting)
        assertEquals(listOf<BenefitsEvent>(BenefitsEvent.Toast(BenefitsToast.Failed("연결 실패"))), events)
    }
}
