package com.muyeon.app.ui.chat

import com.muyeon.app.BuildConfig
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-06 브랜드 간판(counterpartBrand·senderBrand) 파싱 · 목록 이름·사진 규칙. */
class ChatBrandLabelTest {
    private val base = BuildConfig.API_BASE_URL.trimEnd('/')

    @Test fun `옛 서버·null·빈 이름이면 null 이고 종전 이름·사진 그대로`() {
        val room = ChatRoomSummary.from(JSONObject("""{"roomId":1,"opponent":{"id":7,"nickname":"민지","image":"/a.png"}}"""))
        assertNull(room.counterpartBrand)
        assertEquals("민지", room.displayTitle)
        assertEquals("/a.png", room.displayImage)
        assertNull(ChatRoomSummary.from(JSONObject("""{"roomId":1,"counterpartBrand":null}""")).counterpartBrand)
        assertNull(ChatRoomDetail.from(JSONObject("""{"roomId":1,"counterpartBrand":{"id":3,"name":" "}}""")).counterpartBrand)
        assertNull(ChatMessage.from(JSONObject("""{"id":1,"senderBrand":null}""")).senderBrand)
    }

    @Test fun `브랜드가 오면 목록 이름·사진은 브랜드, 로고는 풀 주소`() {
        val room = ChatRoomSummary.from(JSONObject(
            """{"roomId":1,"opponent":{"id":7,"nickname":"민지","image":"/a.png"},"counterpartBrand":{"id":3,"name":"하글링","logo":"/api/uploads/view?key=b.png"}}""",
        ))
        assertEquals("하글링", room.displayTitle)
        assertEquals("$base/api/uploads/view?key=b.png", room.displayImage)
    }

    @Test fun `브랜드 로고가 없으면 개인 사진 대신 null`() {
        val room = ChatRoomSummary.from(JSONObject(
            """{"roomId":1,"opponent":{"id":7,"nickname":"민지","image":"/a.png"},"counterpartBrand":{"id":3,"name":"하글링","logo":null}}""",
        ))
        assertEquals("하글링", room.displayTitle)
        assertNull(room.displayImage)
    }

    @Test fun `방 상세·메시지 파싱, 보낸 사람 이름은 브랜드 먼저`() {
        val d = ChatRoomDetail.from(JSONObject("""{"roomId":1,"counterpartBrand":{"id":3,"name":"하글링","logo":"https://cdn.x/l.png"}}"""))
        assertEquals(ChatBrand(3, "하글링", "https://cdn.x/l.png"), d.counterpartBrand)
        val m = ChatMessage.from(JSONObject("""{"id":1,"sender":{"id":7,"nickname":"민지"},"senderBrand":{"id":3,"name":"하글링"}}"""))
        assertEquals("하글링", m.senderLabel)
        assertNull(m.senderBrand?.logo)
        val plain = ChatMessage.from(JSONObject("""{"id":2,"sender":{"id":7,"nickname":"민지"}}"""))
        assertEquals("민지", plain.senderLabel)
    }
}
