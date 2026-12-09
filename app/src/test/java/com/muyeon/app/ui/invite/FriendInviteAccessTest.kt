package com.muyeon.app.ui.invite

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 MY '친구 초대' 줄 — 이벤트 열림이면 있음, 닫힘·실패면 없음. */
class FriendInviteAccessTest {
    private fun info(open: Boolean) = GiftEventStatus(
        "friend_invite", "", 3, null, null, open = open, state = GiftEventState.values().first(),
        ineligibleReason = null, best = null, phoneMasked = null, popup = false,
    )

    private class Repo(var result: ApiResult<GiftEventStatus>) : GiftEventsRepository {
        override suspend fun styleOpen(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun styleOpenInfo(): ApiResult<GiftEventStatus> = error("unused")
        override suspend fun friendInviteInfo(): ApiResult<GiftEventStatus> = result
        override suspend fun request(): ApiResult<GiftRequestResult> = error("unused")
        override suspend fun popupSeen(): ApiResult<Unit> = error("unused")
        override suspend fun cards() = error("unused")
    }

    @Test fun `처음엔 줄 없음`() {
        assertFalse(FriendInviteAccess(Repo(ApiResult.Success(info(true)))).visible.value)
    }

    @Test fun `열림이면 줄 있음`() = runTest {
        val a = FriendInviteAccess(Repo(ApiResult.Success(info(true))))
        a.refresh()
        assertTrue(a.visible.value)
    }

    @Test fun `닫힘이면 줄 없음 — 켜져 있다가 꺼져도 숨김`() = runTest {
        val repo = Repo(ApiResult.Success(info(true)))
        val a = FriendInviteAccess(repo)
        a.refresh()
        repo.result = ApiResult.Success(info(false))
        a.refresh()
        assertFalse(a.visible.value)
    }

    @Test fun `읽기 실패면 줄 없음 — 켜져 있다가 실패해도 숨김`() = runTest {
        val repo = Repo(ApiResult.Success(info(true)))
        val a = FriendInviteAccess(repo)
        a.refresh()
        repo.result = ApiResult.Error(IllegalStateException("network"), "x")
        a.refresh()
        assertFalse(a.visible.value)
    }
}
