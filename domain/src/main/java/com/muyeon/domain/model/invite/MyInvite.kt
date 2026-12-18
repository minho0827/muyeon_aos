package com.muyeon.domain.model.invite

/**
 * ★ 2026-12-09 내 초대 현황(GET /invites/me) 중 앱 팝업에 쓰는 칸만.
 *  [canInvite] 초대할 수 있는 회원(활성 · 초대 가능 유형) · [goal] 목표 친구 수 · [qualified] 조건을 채운(도와준) 친구 수.
 */
data class MyInvite(val canInvite: Boolean, val goal: Int, val qualified: Int) {
    companion object {
        /** 서버가 목표를 빠뜨렸을 때(이벤트 기본 3명). */
        const val DEFAULT_GOAL = 3
    }
}
