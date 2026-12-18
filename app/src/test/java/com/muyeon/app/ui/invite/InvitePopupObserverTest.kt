package com.muyeon.app.ui.invite

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.model.invite.MyInvite
import com.muyeon.domain.repository.GiftEventsRepository
import com.muyeon.domain.repository.InvitesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-09 친구 초대 팝업 관찰자 — 하루 한 번 · 다시 보지 않기 · 실패면 조용히 · [친구 부르기] 한 번만. */
@OptIn(ExperimentalCoroutinesApi::class)
class InvitePopupObserverTest {
    private class Gifts(var open: Boolean = true, var fail: Boolean = false) : GiftEventsRepository {
        var infoCalls = 0
        override suspend fun styleOpen(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun styleOpenInfo(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun friendInviteInfo(): ApiResult<GiftEventStatus> {
            infoCalls++
            if (fail) return ApiResult.Error(IllegalStateException("network"), "x")
            return ApiResult.Success(GiftEventStatus("friend_invite", "", 3, null, null, open = open, state = GiftEventState.values().first(),
                ineligibleReason = null, best = null, phoneMasked = null, popup = false))
        }
        override suspend fun request(): ApiResult<GiftRequestResult> = error("unused")
        override suspend fun popupSeen(): ApiResult<Unit> = error("unused")
        override suspend fun cards(): ApiResult<List<com.muyeon.domain.model.gift.GiftEventCard>> = error("unused")
    }

    private class Invites(var me: ApiResult<MyInvite> = ApiResult.Success(MyInvite(true, 3, 1))) : InvitesRepository {
        override suspend fun me(): ApiResult<MyInvite> = me
    }

    private class Tokens(var logged: Boolean = true) : TokenStore {
        override fun accessToken(): String? = if (logged) "t" else null
        override fun myUserId(): Long? = if (logged) 7 else null
    }

    private class MapStore : KeyValueStore {
        val m = mutableMapOf<String, String>()
        override fun getString(key: String) = m[key]
        override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    }

    private var day = "2026-12-09"

    private fun TestScope.observer(gifts: Gifts = Gifts(), invites: Invites = Invites(), tokens: Tokens = Tokens(), store: MapStore = MapStore()) =
        InvitePopupObserver(gifts, invites, tokens, store, today = { day }, scope = TestScope(UnconfinedTestDispatcher(testScheduler)))

    @Test fun `조건이 맞으면 띄우고 하루 한 번`() = runTest {
        val store = MapStore()
        val o = observer(store = store)
        o.check()
        assertEquals(InvitePopupUiState.Open(3, 1), o.popup.value)
        assertEquals(day, store.m[InvitePopupObserver.KEY_LAST_DAY])
        o.close()
        o.check()
        assertEquals(InvitePopupUiState.Hidden, o.popup.value)
        day = "2026-12-10" // 다음 날 다시
        o.check()
        assertTrue(o.popup.value is InvitePopupUiState.Open)
    }

    @Test fun `다시 보지 않기면 서버도 안 부르고 안 띄움`() = runTest {
        val gifts = Gifts()
        val o = observer(gifts = gifts)
        o.check()
        o.neverShowAgain()
        assertEquals(InvitePopupUiState.Hidden, o.popup.value)
        day = "2026-12-10"
        o.check()
        assertEquals(InvitePopupUiState.Hidden, o.popup.value)
        assertEquals(1, gifts.infoCalls)
    }

    @Test fun `비회원·이벤트 꺼짐·초대 못 함·실패면 조용히 안 띄움`() = runTest {
        observer(tokens = Tokens(false)).also { it.check() }.let { assertEquals(InvitePopupUiState.Hidden, it.popup.value) }
        observer(gifts = Gifts(open = false)).also { it.check() }.let { assertEquals(InvitePopupUiState.Hidden, it.popup.value) }
        observer(gifts = Gifts(fail = true)).also { it.check() }.let { assertEquals(InvitePopupUiState.Hidden, it.popup.value) }
        observer(invites = Invites(ApiResult.Success(MyInvite(false, 3, 0)))).also { it.check() }.let { assertEquals(InvitePopupUiState.Hidden, it.popup.value) }
        observer(invites = Invites(ApiResult.Error(IllegalStateException("500"), "x"))).also { it.check() }.let { assertEquals(InvitePopupUiState.Hidden, it.popup.value) }
    }

    @Test fun `실패한 날은 기록하지 않아 다음에 다시 확인`() = runTest {
        val store = MapStore()
        val gifts = Gifts(fail = true)
        val o = observer(gifts = gifts, store = store)
        o.check()
        assertFalse(store.m.containsKey(InvitePopupObserver.KEY_LAST_DAY))
        gifts.fail = false
        o.check()
        assertTrue(o.popup.value is InvitePopupUiState.Open)
    }

    @Test fun `친구 부르기는 열려 있을 때 한 번만`() = runTest {
        val o = observer()
        o.check()
        assertTrue(o.takeInvite())
        assertFalse(o.takeInvite())
        assertEquals(InvitePopupUiState.Hidden, o.popup.value)
    }

    @Test fun `디버그 강제 표시는 로그인·서버 없이 열리고 기록을 남기지 않음`() = runTest {
        val store = MapStore()
        val gifts = Gifts()
        val o = observer(gifts = gifts, tokens = Tokens(false), store = store)
        o.debugShow(2)
        assertEquals(InvitePopupUiState.Open(3, 2), o.popup.value)
        assertEquals(0, gifts.infoCalls)
        assertTrue(store.m.isEmpty())
    }
}
