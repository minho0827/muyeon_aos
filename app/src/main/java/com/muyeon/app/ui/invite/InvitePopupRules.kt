package com.muyeon.app.ui.invite

/** ★ 2026-12-09 친구 초대 팝업 — 숨김 · 열림([goal] 목표 친구 수 · [qualified] 도와준 친구 수). */
sealed interface InvitePopupUiState {
    data object Hidden : InvitePopupUiState
    data class Open(val goal: Int, val qualified: Int) : InvitePopupUiState
}

/** 순수 규칙 — 단위 시험: InvitePopupRulesTest. */
object InvitePopupRules {
    /** 영상 장면 수 — 0 혼자 · 1 한쪽 다리 · 2 양쪽 다리 · 3 등 누르기. */
    const val SCENES = 4
    /** 사람 칸을 이보다 많이 그리지 않는다(목표가 커도 한 줄에 들어가게). */
    const val MAX_SLOTS = 5

    /** 도와준 친구 수 → 영상 장면(0·1·2, 3명 이상은 3). */
    fun scene(qualified: Int): Int = qualified.coerceIn(0, SCENES - 1)

    /** 사람 칸 수 — 목표 수(1..[MAX_SLOTS]). */
    fun slots(goal: Int): Int = goal.coerceIn(1, MAX_SLOTS)

    /** 주황으로 칠할 칸 수 — 도와준 수(0..칸 수). */
    fun filled(qualified: Int, goal: Int): Int = qualified.coerceIn(0, slots(goal))

    /** 서버를 부르기 전 — 로그인 · '다시 보지 않기' 안 누름 · 오늘 아직 안 띄움. */
    fun mayCheck(loggedIn: Boolean, neverShow: Boolean, lastShownDay: String?, today: String): Boolean =
        loggedIn && !neverShow && lastShownDay != today

    /** 띄울까 — [mayCheck] + 이벤트 열림 + 초대할 수 있는 회원. */
    fun shows(eventOpen: Boolean, canInvite: Boolean, loggedIn: Boolean, neverShow: Boolean, lastShownDay: String?, today: String): Boolean =
        eventOpen && canInvite && mayCheck(loggedIn, neverShow, lastShownDay, today)
}
