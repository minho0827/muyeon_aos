package com.muyeon.app.ui.shopdm

import com.muyeon.app.ui.chat.ChatMessage
import com.muyeon.app.ui.chat.ChatRoomDetail
import com.muyeon.app.ui.chat.ChatRoomSummary
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 서버 약속 모양 파싱(STYLE_DM_BRIEF). */
class ShopDmModelsTest {
    private val target = """{"recipient":{"userId":7,"name":"페어리","image":null,"kind":"AUTHOR"},
        "responseLabel":"보통 1시간 이내 응답","responseRateLabel":null,"canMessage":true,"reason":null,
        "greeting":"안녕하세요! 무엇이 궁금하세요?","suggestions":["사이즈를 알 수 있을까요?","어디서 살 수 있나요?"]}"""

    @Test fun `dm-target 보통 모양`() {
        val t = StyleDmTarget.from(JSONObject(target))!!
        assertEquals(7, t.recipient.userId)
        assertEquals("페어리", t.recipient.name)
        assertNull(t.recipient.image)
        assertEquals("보통 1시간 이내 응답", t.responseLabel)
        assertNull(t.responseRateLabel)
        assertTrue(t.canMessage)
        assertTrue(t.showsBar)
        assertFalse(t.needsLogin)
        assertEquals(2, t.suggestions.size)
    }

    @Test fun `비로그인은 줄은 보이고 누르면 로그인`() {
        val t = StyleDmTarget.from(JSONObject(target.replace("\"canMessage\":true,\"reason\":null", "\"canMessage\":false,\"reason\":\"guest\"")))!!
        assertTrue(t.showsBar)
        assertTrue(t.needsLogin)
    }

    @Test fun `내 글·차단·탈퇴는 줄을 안 그린다`() {
        listOf("mine", "blocked", "withdrawn").forEach { r ->
            val t = StyleDmTarget.from(JSONObject(target.replace("\"canMessage\":true,\"reason\":null", "\"canMessage\":false,\"reason\":\"$r\"")))!!
            assertFalse(r, t.showsBar)
        }
    }

    @Test fun `data 로 감싸여 와도 읽는다, 받는 사람이 없으면 null`() {
        assertEquals(7, StyleDmTarget.from(JSONObject("""{"data":$target}"""))!!.recipient.userId)
        assertNull(StyleDmTarget.from(JSONObject("""{"canMessage":true}""")))
    }

    @Test fun `style-dm 결과`() {
        val r = StyleDmSendResult.from(JSONObject("""{"roomId":12,"recipientName":"페어리","recipientImage":"a.jpg","requestState":"PENDING"}"""))!!
        assertEquals(12, r.roomId)
        assertEquals("PENDING", r.requestState)
        assertNull(StyleDmSendResult.from(JSONObject("{}")))
    }

    @Test fun `링크 카드 - 나가기 주소 우선, 없으면 원래 주소`() {
        val c = ChatLinkCardContent.parse("""{"url":"https://m.fairyroom.shop/p/1","goUrl":"https://muyeon.co.kr/go/3","title":"페어리룸","image":null,"domain":"fairyroom.shop","postId":5,"tagId":9,"text":"링크: https://m.fairyroom.shop/p/1"}""")!!
        assertEquals("https://muyeon.co.kr/go/3", c.openUrl)
        assertEquals(5L, c.postId)
        assertEquals(9L, c.tagId)
        val noGo = ChatLinkCardContent.parse("""{"url":"https://www.shop.com/a","goUrl":null,"title":null,"image":null,"postId":null,"tagId":null}""")!!
        assertEquals("https://www.shop.com/a", noGo.openUrl)
        assertEquals("shop.com", noGo.domain) // domain 이 없으면 주소에서
        assertNull(noGo.postId)
    }

    @Test fun `링크 카드 파싱 실패면 null, 글은 text 또는 원문`() {
        assertNull(ChatLinkCardContent.parse("링크: https://a.com"))
        assertNull(ChatLinkCardContent.parse("""{"url":"javascript:alert(1)"}"""))
        assertEquals("링크: https://a.com", ChatLinkCardContent.fallbackText("""{"text":"링크: https://a.com"}"""))
        assertEquals("그냥 글", ChatLinkCardContent.fallbackText("그냥 글"))
    }

    @Test fun `방 상세 - 요청 상태와 출처, 옛 서버는 NONE·null`() {
        val d = ChatRoomDetail.from(JSONObject("""{"roomId":3,"myRequestState":"PENDING","origin":{"kind":"STYLE","postId":5,"tagId":null,"postThumb":"t.jpg"}}"""))
        assertEquals(ChatRequestStates.PENDING, d.myRequestState)
        assertTrue(d.origin!!.isStyle)
        assertEquals(5L, d.origin!!.postId)
        assertNull(d.origin!!.tagId)
        val old = ChatRoomDetail.from(JSONObject("""{"roomId":3}"""))
        assertEquals(ChatRequestStates.NONE, old.myRequestState)
        assertNull(old.origin)
        assertEquals(ChatRequestStates.NONE, ChatRequestStates.of("WEIRD"))
    }

    @Test fun `요청함 쪽과 목록 줄 요청 상태`() {
        val p = ChatRequestPage.from(JSONObject("""{"items":[{"roomId":4,"requestState":"PENDING"}],"nextCursor":null}"""))
        assertEquals(1, p.items.size)
        assertEquals("PENDING", p.items[0].requestState)
        assertNull(p.nextCursor)
        assertEquals(ChatRequestStates.NONE, ChatRoomSummary.from(JSONObject("""{"roomId":4}""")).requestState)
    }

    @Test fun `전달 결과와 전달된 메시지 표시`() {
        val r = ChatForwardResult.from(JSONObject("""{"forwarded":[{"roomId":1,"messageId":10},{"roomId":2,"messageId":11}]}"""))
        assertEquals(listOf(1 to 10, 2 to 11), r.forwarded)
        assertEquals(99, ChatMessage.from(JSONObject("""{"id":1,"roomId":1,"senderId":1,"type":"LINK_CARD","content":"{}","forwardedFromId":99}""")).forwardedFromId)
        assertNull(ChatMessage.from(JSONObject("""{"id":1,"roomId":1,"senderId":1,"content":"x"}""")).forwardedFromId)
    }
}
