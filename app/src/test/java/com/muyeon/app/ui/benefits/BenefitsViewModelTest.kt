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

    private fun vm(
        repo: FakeBenefitsRepo,
        access: BenefitsAccess = BenefitsAccess(FakePointsRepo(), repo, FakeTokens()),
        saved: androidx.lifecycle.SavedStateHandle = androidx.lifecycle.SavedStateHandle(),
        uploader: ProofImageUploader = ProofImageUploader { ApiResult.Success("https://img/x.jpg") },
    ) = BenefitsViewModel(saved, repo, access, uploader)

    private fun phase2(balance: Long = 1240, missions: List<com.muyeon.domain.model.points.BenefitMission> = listOf(mission())) = BenefitsInfo(
        balance = balance, missions = missions,
        attendance = com.muyeon.domain.model.points.BenefitAttendance(false, 2, 20),
        draw = com.muyeon.domain.model.points.BenefitDraw(false, null, 3),
    )

    // ★ 2026-12-16 2차 — 출석 · 뽑기 · 미션 받기 · 연타 · 동전 뒤 숫자 · 모으기 목표 팝업
    @Test fun attend_once_flies_coins_then_shows_new_balance() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2()) }
        val v = vm(repo)
        advanceUntilIdle()
        v.attend(); v.attend()
        advanceUntilIdle()
        assertEquals(1, repo.attendanceCalls)
        val fly = v.state.value.reward!!
        assertEquals(1240L, v.state.value.shownBalance)
        v.rewardShown(fly.id)
        assertEquals(1250L, v.state.value.shownBalance)
        assertNull(v.state.value.reward)
    }

    @Test fun draw_opens_sheet_and_ok_flies() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2()) }
        val v = vm(repo)
        advanceUntilIdle()
        v.draw(); v.draw()
        advanceUntilIdle()
        assertEquals(1, repo.drawCalls)
        assertEquals(110L, v.state.value.drawSheet?.amount)
        v.closeDraw()
        assertNull(v.state.value.drawSheet)
        assertEquals(RewardAnchor.DRAW, v.state.value.reward?.from)
    }

    @Test fun mission_claim_marks_done_and_blocks_double_tap() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2()) }
        val v = vm(repo)
        advanceUntilIdle()
        repo.info = ApiResult.Success(phase2(1340, listOf(mission(state = com.muyeon.domain.model.points.MissionState.DONE))))
        val m = mission()
        v.claimMission(m); v.claimMission(m)
        advanceUntilIdle()
        assertEquals(1, repo.missionCalls)
        val info = (v.state.value.content as PointsUiState.Content).data
        assertEquals(com.muyeon.domain.model.points.MissionState.DONE, info.missions.first().state)
    }

    @Test fun goal_prompt_after_coins_once() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2(balance = 1240)) }
        val saved = androidx.lifecycle.SavedStateHandle(mapOf(BenefitsViewModel.ARG_REQUIRED to 1300L, BenefitsViewModel.ARG_LABEL to "견적 보내기"))
        val v = vm(repo, saved = saved)
        advanceUntilIdle()
        assertEquals(false, v.state.value.continuePrompt)
        repo.info = ApiResult.Success(phase2(balance = 1340))
        v.claimMission(mission())
        advanceUntilIdle()
        // 동전이 도착하기 전에는 묻지 않는다.
        assertEquals(false, v.state.value.continuePrompt)
        v.rewardShown(v.state.value.reward!!.id)
        assertEquals(true, v.state.value.continuePrompt)
        v.dismissContinue()
        v.refresh(); advanceUntilIdle()
        assertEquals(false, v.state.value.continuePrompt)
    }

    @Test fun go_blocks_double_within_a_second_and_sns_opens_sheet() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2()) }
        val v = vm(repo)
        var now = 10_000L
        v.clock = { now }
        advanceUntilIdle()
        val go = mission(state = com.muyeon.domain.model.points.MissionState.GO)
        assertTrue(v.go(go))
        assertEquals(false, v.go(go))
        // ★ 12-18 화면이 안 바뀐 채(토스트만)여도 1초 뒤엔 다른 [참여]가 눌린다.
        now += 1_000L
        assertTrue(v.go(go))
        now += 1_000L
        v.onResumed()
        assertTrue(v.go(go))
        val sns = mission("sns_instagram", com.muyeon.domain.model.points.MissionState.GO, com.muyeon.domain.model.points.MissionGroup.SNS)
        assertEquals(false, v.go(sns))
        assertEquals("sns_instagram", v.state.value.sns?.code)
        // ★ 12-18 1안 — 고르기만으로는 안 올린다. [확인] 이 올린다.
        v.pickProof("content://x")
        advanceUntilIdle()
        assertEquals(0, repo.proofCalls)
        assertEquals("content://x", v.state.value.snsPicked)
        v.confirmProof(); v.confirmProof() // 연타 — 한 번만
        advanceUntilIdle()
        assertEquals(1, repo.proofCalls)
        assertNull(v.state.value.sns)
        assertNull(v.state.value.snsPicked)
    }

    @Test fun sns_confirm_failure_stays_on_preview_with_toast() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(phase2()); proofResult = ApiResult.Error(IllegalStateException("x"), "서버 오류") }
        val v = vm(repo)
        val events = collect(v)
        advanceUntilIdle()
        val sns = mission("sns_instagram", com.muyeon.domain.model.points.MissionState.GO, com.muyeon.domain.model.points.MissionGroup.SNS)
            .copy(rejected = true, rejectedNote = "팔로우 표시가 안 보임")
        assertEquals(false, v.go(sns))
        v.pickProof("content://y")
        v.confirmProof()
        advanceUntilIdle()
        assertEquals("sns_instagram", v.state.value.sns?.code)
        assertEquals("content://y", v.state.value.snsPicked)
        assertEquals(false, v.state.value.snsUploading)
        assertTrue(events.any { (it as? BenefitsEvent.Toast)?.toast == BenefitsToast.Res(com.muyeon.app.R.string.benefits_sns_send_failed) })
        v.dismissSns()
        assertNull(v.state.value.snsPicked)
    }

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
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(BenefitsInfo(balance = 0)) }
        val v = vm(repo)
        advanceUntilIdle()
        assertTrue((v.state.value.content as PointsUiState.Content).data.events.isEmpty())
    }

    @Test fun always_content_and_error_is_error() = runTest(dispatcher) {
        val off = FakeBenefitsRepo().apply { info = ApiResult.Success(BenefitsInfo()) }
        val v1 = vm(off); advanceUntilIdle()
        assertTrue(v1.state.value.content is PointsUiState.Content)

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
        repo.info = ApiResult.Success(BenefitsInfo(balance = 1270, events = listOf(event())))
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
