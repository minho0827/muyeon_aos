package com.muyeon.app.ui.benefits

import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitsInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

/** ★ 2026-12-19 혜택 화면은 지금 유형 기준 — 유형이 바뀌면 다시 받는다(같은 유형이면 안 받음). */
@OptIn(ExperimentalCoroutinesApi::class)
class BenefitsTypeChangeTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun refetches_when_active_type_changes() = runTest(dispatcher) {
        val repo = FakeBenefitsRepo()
        val type = MutableStateFlow("GENERAL")
        val v = BenefitsViewModel(
            androidx.lifecycle.SavedStateHandle(), repo, BenefitsAccess(FakePointsRepo(), repo, FakeTokens()),
            ProofImageUploader { ApiResult.Success("x") }, activeType = type,
        )
        advanceUntilIdle()
        assertEquals(1, repo.benefitsCalls)

        type.value = "GENERAL"
        advanceUntilIdle()
        assertEquals(1, repo.benefitsCalls)

        repo.info = ApiResult.Success(BenefitsInfo(balance = 500))
        type.value = "TEACHER"
        advanceUntilIdle()
        assertEquals(2, repo.benefitsCalls)
        val c = v.state.value.content
        assertTrue(c is PointsUiState.Content)
        assertEquals(500L, (c as PointsUiState.Content).data.balance)
    }
}
