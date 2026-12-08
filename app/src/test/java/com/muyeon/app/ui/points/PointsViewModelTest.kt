package com.muyeon.app.ui.points

import androidx.lifecycle.SavedStateHandle
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointEntry
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-08 포인트 ViewModel — 꺼짐 · 칩 · 다음 쪽 · 저장된 탭. */
@OptIn(ExperimentalCoroutinesApi::class)
class PointsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Repo(var enabled: Boolean = true) : PointsRepository {
        val calls = mutableListOf<Pair<PointsHistoryType, String?>>()
        override suspend fun me(): ApiResult<PointsSummary> = ApiResult.Success(PointsSummary(enabled, balance = 1234))
        override suspend fun rules(): ApiResult<PointsRules> = ApiResult.Success(PointsRules(enabled, expiryYears = 2, minBalance = 1000, unit = 100, maxRate = 0.3))
        override suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage> {
            calls += type to cursor
            if (type == PointsHistoryType.EXPIRE) return ApiResult.Success(PointsHistoryPage(enabled, emptyList(), null))
            val start = cursor?.toLong() ?: 0
            val items = (start until start + 2).map { PointEntry(it, 10, "style_view", 10 * it, null, "2026-12-08T00:00:00Z") }
            return ApiResult.Success(PointsHistoryPage(enabled, items, if (start == 0L) "2" else null))
        }
    }

    @Test fun loads_summary_and_first_page() = runTest(dispatcher) {
        val vm = PointsViewModel(SavedStateHandle(), Repo())
        advanceUntilIdle()
        val s = vm.state.value
        assertEquals(1234L, (s.summary as PointsUiState.Content).data.balance)
        val c = s.list(PointsHistoryType.ALL).ui.dataOrNull()!!
        assertEquals(listOf(0L, 1L), c.items.map { it.id })
        vm.loadMore(); advanceUntilIdle()
        assertEquals(listOf(0L, 1L, 2L, 3L), vm.state.value.list(PointsHistoryType.ALL).ui.dataOrNull()!!.items.map { it.id })
    }

    @Test fun disabled_shows_empty() = runTest(dispatcher) {
        val vm = PointsViewModel(SavedStateHandle(), Repo(enabled = false))
        advanceUntilIdle()
        assertEquals(PointsUiState.Empty, vm.state.value.summary)
    }

    @Test fun chip_loads_once_and_is_saved() = runTest(dispatcher) {
        val repo = Repo()
        val handle = SavedStateHandle()
        val vm = PointsViewModel(handle, repo)
        advanceUntilIdle()
        vm.selectFilter(PointsHistoryType.EXPIRE); advanceUntilIdle()
        assertEquals(PointsUiState.Empty, vm.state.value.list(PointsHistoryType.EXPIRE).ui)
        vm.selectFilter(PointsHistoryType.ALL); vm.selectFilter(PointsHistoryType.EXPIRE); advanceUntilIdle()
        assertEquals(1, repo.calls.count { it.first == PointsHistoryType.EXPIRE })
        vm.selectTab(PointsTab.GUIDE)
        // 프로세스가 죽었다 살아난 것처럼 같은 handle 로 다시 만든다.
        val again = PointsViewModel(handle, repo)
        assertEquals(PointsHistoryType.EXPIRE, again.state.value.filter)
        assertEquals(PointsTab.GUIDE, again.state.value.tab)
        advanceUntilIdle()
        assertTrue(again.state.value.rules is PointsUiState.Content)
    }
}
