package com.muyeon.app.ui.gift

import com.muyeon.app.ui.style.realtime.StyleRealtimeEvent
import com.muyeon.app.ui.style.realtime.StyleRealtimeSource
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftGoalSignal
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 달성 팝업 관찰자 — 한 번만 띄움 · popup-seen · 실시간 달성 · 요청 잠금 · 소켓 잡기/놓기. */
@OptIn(ExperimentalCoroutinesApi::class)
class GiftGoalObserverTest {
    private fun status(state: GiftEventState, popup: Boolean = false) = GiftEventStatus(
        "style_open", "", 10, null, null, open = true, state = state, ineligibleReason = null, best = null, phoneMasked = "010-****-1234", popup = popup,
    )

    private class Repo(var status: GiftEventStatus) : GiftEventsRepository {
        var statusCalls = 0
        var infoCalls = 0
        var seen = 0
        var requests = 0
        var gate: CompletableDeferred<ApiResult<GiftRequestResult>>? = null
        override suspend fun styleOpen(): ApiResult<GiftEventStatus> { statusCalls++; return ApiResult.Success(status) }
        override suspend fun styleOpenInfo(): ApiResult<GiftEventStatus> { infoCalls++; return ApiResult.Success(status.copy(popup = false)) }
        override suspend fun friendInviteInfo(): ApiResult<GiftEventStatus> = ApiResult.Success(status.copy(popup = false))
        override suspend fun request(): ApiResult<GiftRequestResult> { requests++; return gate?.await() ?: ApiResult.Success(GiftRequestResult.Requested) }
        override suspend fun popupSeen(): ApiResult<Unit> { seen++; return ApiResult.Success(Unit) }
        override suspend fun cards(): ApiResult<List<com.muyeon.domain.model.gift.GiftEventCard>> = ApiResult.Success(emptyList())
    }

    private class Socket : StyleRealtimeSource {
        override val events: SharedFlow<StyleRealtimeEvent> = MutableSharedFlow()
        val owners = HashSet<String>()
        override fun start(owner: String) { owners += owner }
        override fun stop(owner: String) { owners -= owner }
    }

    private class Tokens(var logged: Boolean = true) : TokenStore {
        override fun accessToken(): String? = if (logged) "t" else null
        override fun myUserId(): Long? = if (logged) 7 else null
    }

    private fun TestScope.observer(repo: Repo, socket: Socket = Socket(), tokens: Tokens = Tokens()) =
        GiftGoalObserver(repo, socket, tokens, TestScope(UnconfinedTestDispatcher(testScheduler)))

    @Test fun `달성 + 안 봄이면 한 번만 띄우고 popup-seen`() = runTest {
        val repo = Repo(status(GiftEventState.REACHED, popup = true))
        val o = observer(repo)
        o.onForeground(true)
        assertEquals(GiftPopupUiState.Open(10, "010-****-1234"), o.popup.value)
        assertEquals(1, repo.seen)
        o.dismiss()
        o.refresh() // 서버가 popup-seen 을 못 적었어도 다시 안 띄운다
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
        assertEquals(1, repo.seen)
    }

    @Test fun `진행 중이면 소켓을 잡고, 달성 신호에 바로 팝업, 앱이 뒤로 가면 놓는다`() = runTest {
        val repo = Repo(status(GiftEventState.PROGRESS))
        val socket = Socket()
        val o = observer(repo, socket)
        o.onForeground(true)
        assertTrue(GiftGoalObserver.OWNER in socket.owners)
        o.onRealtime(StyleRealtimeEvent.GiftProgress(GiftGoalSignal("style_open", 3, 6, 10)))
        assertEquals(6, o.status.value?.best?.likes)
        repo.status = status(GiftEventState.REACHED, popup = false)
        o.onRealtime(StyleRealtimeEvent.GiftReached(GiftGoalSignal("style_open", 3, 10, 10)))
        assertTrue(o.popup.value is GiftPopupUiState.Open)
        assertEquals(1, repo.seen)
        // 달성 뒤에는 소켓을 놓는다
        assertFalse(GiftGoalObserver.OWNER in socket.owners)
        // 같은 신호가 또 와도 다시 안 띄운다
        o.dismiss()
        o.onRealtime(StyleRealtimeEvent.GiftReached(GiftGoalSignal("style_open", 3, 11, 10)))
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
        o.onForeground(false)
        assertFalse(GiftGoalObserver.OWNER in socket.owners)
    }

    @Test fun `다른 이벤트 코드 신호는 무시`() = runTest {
        val o = observer(Repo(status(GiftEventState.PROGRESS)))
        o.onForeground(true)
        o.onRealtime(StyleRealtimeEvent.GiftReached(GiftGoalSignal("other", 3, 10, 10)))
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
    }

    @Test fun `비회원은 info 만 · 팝업 없음 · 소켓 안 잡음`() = runTest {
        val repo = Repo(status(GiftEventState.REACHED, popup = true))
        val socket = Socket()
        val o = observer(repo, socket, Tokens(logged = false))
        o.onForeground(true)
        assertEquals(1, repo.infoCalls)
        assertEquals(0, repo.statusCalls)
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
        assertTrue(socket.owners.isEmpty())
    }

    @Test fun `요청 중에는 잠기고 두 번 눌러도 한 번, 끝나면 닫고 알림`() = runTest {
        val repo = Repo(status(GiftEventState.REACHED, popup = true))
        val o = observer(repo)
        o.onForeground(true)
        val gate = CompletableDeferred<ApiResult<GiftRequestResult>>()
        repo.gate = gate
        o.request()
        o.request()
        o.dismiss() // 요청 중에는 닫히지 않는다
        assertEquals(GiftPopupUiState.Open(10, "010-****-1234", requesting = true), o.popup.value)
        assertEquals(1, repo.requests)
        repo.status = status(GiftEventState.REQUESTED)
        gate.complete(ApiResult.Success(GiftRequestResult.Requested))
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
        assertEquals(GiftToast.Kind.REQUESTED, o.toast.value?.kind)
        assertEquals(GiftEventState.REQUESTED, o.status.value?.state)
    }

    @Test fun `번호 없음 · 마감 · 연결 실패`() = runTest {
        val repo = Repo(status(GiftEventState.REACHED, popup = true))
        val o = observer(repo)
        o.onForeground(true)
        repo.gate = CompletableDeferred(ApiResult.Error(RuntimeException(), "끊김"))
        o.request()
        assertEquals(GiftPopupUiState.Open(10, "010-****-1234", requesting = false), o.popup.value)
        assertEquals(GiftToast.Kind.FAILED, o.toast.value?.kind)
        assertEquals("끊김", o.toast.value?.message)
        repo.gate = CompletableDeferred(ApiResult.Success(GiftRequestResult.PhoneRequired))
        o.request()
        assertEquals(GiftPopupUiState.Hidden, o.popup.value)
        assertEquals(GiftToast.Kind.PHONE_REQUIRED, o.toast.value?.kind)
    }
}
