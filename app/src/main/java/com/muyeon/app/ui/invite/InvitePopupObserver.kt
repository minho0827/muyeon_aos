package com.muyeon.app.ui.invite

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.repository.GiftEventsRepository
import com.muyeon.domain.repository.InvitesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-09 친구 초대 이벤트 팝업 — 앱에 하나(Koin single). 메인 화면이 앞으로 올 때 [check].
 *   띄우는 조건(InvitePopupRules.shows): 이벤트 열림(GET /gift-events/friend-invite/info) · 로그인 ·
 *   GET /invites/me 의 canInvite · '다시 보지 않기' 안 누름 · 오늘(KST) 아직 안 띄움 — 뒤 두 값은 기기 저장(KeyValueStore).
 *   실패(네트워크·서버 오류)면 조용히 안 띄운다. 스타일탭 기프티콘 팝업과 겹치지 않게 그리는 쪽(InvitePopupHost)이 그 뒤로 미룬다.
 */
class InvitePopupObserver(
    private val gifts: GiftEventsRepository,
    private val invites: InvitesRepository,
    private val tokens: TokenStore,
    private val store: KeyValueStore,
    private val today: () -> String = { java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _popup = MutableStateFlow<InvitePopupUiState>(InvitePopupUiState.Hidden)
    val popup: StateFlow<InvitePopupUiState> = _popup.asStateFlow()

    private var job: Job? = null

    /** 메인 화면이 앞으로 옴 — 이미 확인 중이거나 떠 있으면 그대로. */
    fun check() {
        if (job?.isActive == true || _popup.value is InvitePopupUiState.Open) return
        job = scope.launch { load() }
    }

    private suspend fun load() {
        if (!InvitePopupRules.mayCheck(tokens.isLoggedIn, neverShow(), lastShownDay(), today())) return
        val epoch = SessionEvents.state.value.epoch
        val info = (gifts.friendInviteInfo() as? ApiResult.Success)?.data ?: return
        if (!info.open) return
        val me = (invites.me() as? ApiResult.Success)?.data ?: return
        // 받는 사이 로그아웃·계정 바뀜이면 버린다.
        if (epoch != SessionEvents.state.value.epoch) return
        if (!InvitePopupRules.shows(info.open, me.canInvite, tokens.isLoggedIn, neverShow(), lastShownDay(), today())) return
        store.putString(KEY_LAST_DAY, today())
        _popup.value = InvitePopupUiState.Open(me.goal, me.qualified)
    }

    /** X · 바깥 누름 · 뒤로 — 다음 날 다시. */
    fun close() {
        _popup.value = InvitePopupUiState.Hidden
    }

    /** '다시 보지 않기' — 기기에 남기고 닫는다. */
    fun neverShowAgain() {
        store.putString(KEY_NEVER, "1")
        close()
    }

    /** [친구 부르기] — 열려 있을 때 한 번만 true(먼저 닫아 두 번 눌러도 한 번 이동). */
    fun takeInvite(): Boolean {
        if (_popup.value !is InvitePopupUiState.Open) return false
        close()
        return true
    }

    /** 디버그 빌드 기기 시험 전용 — 서버·로그인 없이 가짜 수치로 띄운다. MainActivity 가 BuildConfig.DEBUG 일 때만 부른다. */
    fun debugShow(qualified: Int, goal: Int = DEBUG_GOAL) {
        job?.cancel()
        _popup.value = InvitePopupUiState.Open(goal, qualified.coerceAtLeast(0))
    }

    /** 디버그 빌드 기기 시험 전용 — 기기에 남긴 '다시 보지 않기' · 오늘 띄움 기록을 지운다. */
    fun debugReset() {
        store.putString(KEY_NEVER, null)
        store.putString(KEY_LAST_DAY, null)
    }

    private fun neverShow(): Boolean = store.getString(KEY_NEVER) == "1"
    private fun lastShownDay(): String? = store.getString(KEY_LAST_DAY)

    companion object {
        const val KEY_NEVER = "invite.popup.never"
        const val KEY_LAST_DAY = "invite.popup.lastDay"
        private const val DEBUG_GOAL = 3
    }
}
