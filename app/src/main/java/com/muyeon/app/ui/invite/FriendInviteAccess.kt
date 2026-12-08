package com.muyeon.app.ui.invite

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ★ 2026-12-08 MY '친구 초대' 줄 표시 — 관리자가 켠 이벤트일 때만(GET /gift-events/friend-invite/info 의 open).
 *   앱 한 벌(BenefitsAccess·ShopManageAccess 와 같은 자리). MY 를 볼 때마다 다시 읽는다.
 *   실패(네트워크·서버 오류)는 숨김 — 꺼진 이벤트로 들어가는 줄을 남기지 않는다.
 */
class FriendInviteAccess(private val repo: GiftEventsRepository) {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    suspend fun refresh() {
        _visible.value = when (val r = repo.friendInviteInfo()) {
            is ApiResult.Success -> r.data.open
            is ApiResult.Error -> false
        }
    }
}
