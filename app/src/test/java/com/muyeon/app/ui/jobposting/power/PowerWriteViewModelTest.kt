package com.muyeon.app.ui.jobposting.power

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.model.recruit.PowerAnim
import com.muyeon.domain.model.recruit.PowerStyle
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class PowerWriteViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Repo(var seen: Result<Boolean> = Result.success(false)) : PowerRepository {
        var marks = 0
        override suspend fun guideSeen() = seen
        override suspend fun markGuideSeen(): Result<Unit> { marks++; return Result.success(Unit) }
        override suspend fun repost(jobId: Int, style: PowerStyle): Result<PowerResult> = error("x")
        override suspend fun changeStyle(jobId: Int, style: PowerStyle): Result<PowerResult> = error("x")
    }

    private class Points(val balance: Long = 1624) : PointsRepository {
        override suspend fun me(): ApiResult<PointsSummary> = ApiResult.Success(PointsSummary(enabled = true, balance = balance))
        override suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage> = error("x")
        override suspend fun rules(): ApiResult<PointsRules> = error("x")
    }

    private fun vm(repo: Repo, saved: SavedStateHandle = SavedStateHandle()) = PowerWriteViewModel(saved, repo, Points())

    @Test fun 처음_켜면_안내_1장_끝까지_확인하면_본_적_저장() = runTest(dispatcher) {
        val repo = Repo()
        val v = vm(repo); v.start(); advanceUntilIdle()
        assertTrue(v.state.value.available); assertEquals(PointsUiState.Content(1624L), v.state.value.balance)
        v.toggle()
        assertTrue(v.state.value.on); assertEquals(0, v.state.value.guidePage)
        v.guideNext(); v.guideNext(); assertEquals(2, v.state.value.guidePage)
        v.guidePrev(); assertEquals(1, v.state.value.guidePage)
        v.guideNext(); v.guideNext(); advanceUntilIdle()
        assertNull(v.state.value.guidePage); assertEquals(1, repo.marks); assertTrue(v.state.value.seen)
        v.toggle(); v.toggle(); assertNull(v.state.value.guidePage)
    }

    @Test fun 다시_보지_않기는_저장_중간에_닫으면_저장_안_함() = runTest(dispatcher) {
        val repo = Repo()
        val v = vm(repo); v.start(); advanceUntilIdle()
        v.toggle(); v.guideNext(); v.guideDismiss(); advanceUntilIdle()
        assertEquals(0, repo.marks); assertFalse(v.state.value.seen)
        v.toggle(); v.toggle()
        assertEquals(0, v.state.value.guidePage)
        v.guideSkip(); advanceUntilIdle()
        assertEquals(1, repo.marks); assertNull(v.state.value.guidePage)
    }

    @Test fun 본_적_있으면_안내_없이_켜진다() = runTest(dispatcher) {
        val v = vm(Repo(Result.success(true))); v.start(); advanceUntilIdle()
        v.toggle(); assertTrue(v.state.value.on); assertNull(v.state.value.guidePage)
        v.openGuide(); assertEquals(0, v.state.value.guidePage)
    }

    @Test fun 스위치_꺼짐_404면_칸_숨김_켜지지_않음() = runTest(dispatcher) {
        val v = vm(Repo(Result.failure(ApiMessageError("Not Found", 404))))
        v.start(); advanceUntilIdle()
        assertEquals(PointsUiState.Empty, v.state.value.guide); assertFalse(v.state.value.available)
        v.toggle(); assertFalse(v.state.value.on); assertNull(v.state.value.sendStyle)
    }

    @Test fun 확인_실패도_칸_숨김() = runTest(dispatcher) {
        val v = vm(Repo(Result.failure(ApiMessageError("오류", 500))))
        v.start(); advanceUntilIdle()
        assertTrue(v.state.value.guide is PointsUiState.Error); assertFalse(v.state.value.available)
    }

    @Test fun 고른_모양과_켬은_화면이_다시_만들어져도_그대로() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val v = vm(Repo(Result.success(true)), saved); v.start(); advanceUntilIdle()
        v.toggle(); v.setStyle(PowerStyle(anim = PowerAnim.C))
        val again = vm(Repo(Result.success(true)), saved)
        assertTrue(again.state.value.on); assertEquals(PowerAnim.C, again.state.value.style.anim)
    }
}
