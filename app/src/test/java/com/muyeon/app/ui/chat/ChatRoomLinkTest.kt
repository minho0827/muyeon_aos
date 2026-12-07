package com.muyeon.app.ui.chat

import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.app.navigation.NativeRoutes.Target
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ★ 2026-12-07 1:1 방 링크(https://muyeon.co.kr/chat/{id} — 채팅 푸시 url 과 같다) → 방 번호 → 채팅 화면 시작 경로.
 *  예전엔 시작 경로에 방 번호를 박아("room/99") 방 화면이 번호 0 을 받아 빈 방이 떴다.
 */
class ChatRoomLinkTest {

    /** 링크 경로 → openChatRoom(roomId) — NativeActionRouter 가 이 값을 정수로 바꿔 ChatActivity.startRoom 에 넘긴다. */
    private fun roomIdFromLink(path: String): Int? {
        val t = NativeRoutes.resolve(path) as? Target.Action ?: return null
        if (t.action != "openChatRoom") return null
        return t.data["roomId"]?.toIntOrNull()
    }

    @Test fun linkGivesRoomId() {
        assertEquals(Target.Action("openChatRoom", mapOf("roomId" to "99")), NativeRoutes.resolve("/chat/99"))
        assertEquals(99, roomIdFromLink("/chat/99"))
        assertEquals(99, roomIdFromLink("/chat/99/"))
    }

    @Test fun communityLinkIsNotOneToOneRoom() {
        assertEquals(Target.Action("openCommunityRoom", mapOf("roomId" to "5")), NativeRoutes.resolve("/chat/community/5"))
        assertEquals(null, roomIdFromLink("/chat/community/5"))
    }

    /** 핵심 — 방으로 시작할 때 시작 경로는 선언한 경로 그대로, 방 번호는 인자 기본값으로 화면까지 간다. */
    @Test fun roomStartKeepsRoomId() {
        val rid = roomIdFromLink("/chat/99")!!
        assertEquals(ChatRoomStart.ROOM, ChatRoomStart.startDestination(rid))
        assertEquals("99", ChatRoomStart.defaultArg(rid))
        assertEquals(99, ChatRoomStart.roomIdOf(ChatRoomStart.defaultArg(rid)))
    }

    @Test fun noRoomStartsAtList() {
        assertEquals(ChatRoomStart.LIST, ChatRoomStart.startDestination(0))
        assertEquals(0, ChatRoomStart.roomIdOf(null))
        assertEquals(0, ChatRoomStart.roomIdOf("abc"))
        assertEquals(0, ChatRoomStart.roomIdOf("0"))
    }
}
