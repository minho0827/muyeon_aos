package com.muyeon.app.ui.chat

/**
 * ★ 2026-12-07 채팅 화면(ChatActivity) 시작 경로 — 방 직행(링크 https://muyeon.co.kr/chat/{id}·채팅 푸시 탭·견적 채택)과 목록.
 *
 * ⚠️ 시작 경로에 방 번호를 박아 넣으면("room/99") 안 된다. navigation-compose 2.7 은 시작 화면 경로에서
 *  인자를 뽑아 주지 않아 방 화면의 arguments 가 null → 방 번호 0 → 방 조회 요청 없이 빈 방("채팅")이 떴다.
 *  시작 경로는 선언한 경로 그대로([ROOM]) 두고, 방 번호는 인자 기본값([NAV_ARG] defaultValue)으로 넘긴다.
 */
internal object ChatRoomStart {
    /** 방 직행 화면 경로(설문·약속 카드 직행도 같은 경로). */
    const val ROOM = "room/{roomId}"
    const val NAV_ARG = "roomId"
    const val LIST = "list"

    /** 시작 화면 — 방 번호가 있으면 방 경로(선언 그대로), 없으면 목록. */
    fun startDestination(startRoomId: Int): String = if (startRoomId > 0) ROOM else LIST

    /** 방 경로 인자 기본값 — 시작 화면이 방일 때만 의미가 있다(그 밖에는 navigate("room/$id")가 값을 싣는다). */
    fun defaultArg(startRoomId: Int): String = startRoomId.coerceAtLeast(0).toString()

    /** 경로 인자 → 방 번호. 숫자가 아니거나 0 이하면 0. */
    fun roomIdOf(arg: String?): Int = arg?.toIntOrNull()?.takeIf { it > 0 } ?: 0
}
