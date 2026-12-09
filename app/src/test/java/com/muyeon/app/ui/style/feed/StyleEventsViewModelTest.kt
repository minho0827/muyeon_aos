package com.muyeon.app.ui.style.feed

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventCard
import com.muyeon.domain.model.gift.GiftEventCardState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-09 스타일 탭 '이벤트' 칩 — 카드 목록 상태 4가지 · 한 번만 받기 · 당겨서 실패하면 내용 유지. */
@OptIn(ExperimentalCoroutinesApi::class)
class StyleEventsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val card = GiftEventCard("style_open", "스타일탭 오픈 이벤트", null, null, GiftEventCardState.OFF, "/events/style-open", null)

    private class Repo(var result: ApiResult<List<GiftEventCard>>) : GiftEventsRepository {
        var calls = 0
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun styleOpen(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun styleOpenInfo(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun friendInviteInfo(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun request(): ApiResult<GiftRequestResult> = error("unused")
        override suspend fun popupSeen(): ApiResult<Unit> = error("unused")
        override suspend fun cards(): ApiResult<List<GiftEventCard>> { calls++; gate?.await(); return result }
    }

    @Test fun `처음은 뼈대, 받으면 내용 — 다시 보여도 한 번만 받는다`() = runTest(dispatcher) {
        val repo = Repo(ApiResult.Success(listOf(card)))
        val vm = StyleEventsViewModel(repo)
        assertEquals(StyleEventsUiState.Loading, vm.state.value.ui)
        vm.ensureLoaded()
        advanceUntilIdle()
        assertEquals(StyleEventsUiState.Content(listOf(card)), vm.state.value.ui)
        vm.ensureLoaded()
        advanceUntilIdle()
        assertEquals(1, repo.calls)
    }

    @Test fun `빈 목록이면 빈 화면, 실패면 오류 — 다시 시도로 내용`() = runTest(dispatcher) {
        val repo = Repo(ApiResult.Success(emptyList()))
        val vm = StyleEventsViewModel(repo)
        vm.ensureLoaded(); advanceUntilIdle()
        assertEquals(StyleEventsUiState.Empty, vm.state.value.ui)

        val vm2 = StyleEventsViewModel(Repo(ApiResult.Error(RuntimeException("x"), message = "안 됨"))).also { it.ensureLoaded() }
        advanceUntilIdle()
        assertEquals(StyleEventsUiState.Error("안 됨"), vm2.state.value.ui)
    }

    @Test fun `당겨서 새로 고침 — 동그라미만, 실패해도 받아 둔 카드는 그대로`() = runTest(dispatcher) {
        val repo = Repo(ApiResult.Success(listOf(card)))
        val vm = StyleEventsViewModel(repo)
        vm.ensureLoaded(); advanceUntilIdle()
        repo.result = ApiResult.Error(RuntimeException("x"))
        repo.gate = CompletableDeferred()
        vm.refresh(pull = true)
        advanceUntilIdle()
        assertTrue(vm.state.value.refreshing)
        assertEquals(StyleEventsUiState.Content(listOf(card)), vm.state.value.ui)
        repo.gate!!.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.refreshing)
        assertEquals(StyleEventsUiState.Content(listOf(card)), vm.state.value.ui)
    }
}
