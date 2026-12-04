package com.muyeon.app.ui.chat.community

import com.muyeon.app.R
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 커뮤니티 오픈채팅 응답 너그러운 읽기 — 빠진 값·글자 숫자·익명 보낸 사람·SYSTEM·깨진 줄. */
class CommunityModelsTest {

    @Test fun `방 카드 — 빠진 값은 기본값`() {
        val c = CommunityRoomCard.from(JSONObject("""{"roomId":7}"""))!!
        assertEquals(7, c.roomId)
        assertEquals("", c.name)
        assertEquals(CommunityTopic.FREE, c.topic)
        assertEquals(CommunityEntryMode.BOTH, c.entryMode)
        assertEquals(0, c.unreadCount)
        assertFalse(c.joined)
        assertFalse(c.muted)
        assertNull(c.owner)
        assertNull(c.blockedReason)
    }

    @Test fun `방 카드 — 글자 숫자·0 1 참거짓·null 글자`() {
        val c = CommunityRoomCard.from(JSONObject(
            """{"roomId":"12","name":"발레 입시","intro":null,"topic":"ballet","memberCount":"3","maxMembers":10.0,
               "entryMode":"anon","joined":1,"muted":"true","unreadCount":4,"blockedReason":"FULL"}""",
        ))!!
        assertEquals(12, c.roomId)
        assertNull(c.intro)
        assertEquals(CommunityTopic.BALLET, c.topic)
        assertEquals(3, c.memberCount)
        assertEquals(10, c.maxMembers)
        assertEquals(CommunityEntryMode.ANON, c.entryMode)
        assertTrue(c.joined)
        assertTrue(c.muted)
        assertEquals("FULL", c.blockedReason)
    }

    @Test fun `방 카드 — roomId 가 없거나 0 이면 그 줄만 뺀다`() {
        assertNull(CommunityRoomCard.from(JSONObject("""{"name":"x"}""")))
        assertNull(CommunityRoomCard.from(JSONObject("""{"roomId":0}""")))
        val page = CommunityPage.from(
            JSONObject("""{"items":[{"roomId":1},{"name":"broken"},"oops",{"roomId":2}],"hasMore":true,"nextCursor":"abc"}"""),
            CommunityRoomCard::from,
        )
        assertEquals(listOf(1, 2), page.items.map { it.roomId })
        assertTrue(page.hasMore)
        assertEquals("abc", page.nextCursor)
    }

    @Test fun `내 방 — items 가 없어도 빈 목록`() {
        val m = CommunityMine.from(JSONObject("""{"unreadTotal":"5"}"""))
        assertTrue(m.items.isEmpty())
        assertEquals(5, m.unreadTotal)
    }

    @Test fun `참여자 — 익명은 userId·사진 없음, 빠진 값 기본`() {
        val anon = CommunityMember.from(JSONObject(
            """{"memberId":31,"role":"MEMBER","isOwner":false,"isMe":false,"isAnon":true,"name":"턴 도는 발레리나","avatar":"c3","profileImage":null,"userId":null}""",
        ))
        assertEquals(31, anon.memberId)
        assertTrue(anon.isAnon)
        assertNull(anon.userId)
        assertNull(anon.profileImage)
        assertEquals("c3", anon.avatar)

        val bare = CommunityMember.from(JSONObject("""{"role":"OWNER"}"""))
        assertEquals(0, bare.memberId)
        assertTrue(bare.isOwner)        // isOwner 가 없으면 role 로
        assertTrue(bare.isAnon)         // 모르면 익명으로(사진·실명을 보이지 않게)
        assertEquals("", bare.name)     // 화면이 '알 수 없음'으로

        val profile = CommunityMember.from(JSONObject("""{"memberId":"5","isAnon":0,"name":"김무용","userId":"88","profileImage":"/u/1.jpg"}"""))
        assertFalse(profile.isAnon)
        assertEquals(88, profile.userId)
        assertEquals(5, profile.memberId)
    }

    @Test fun `메시지 — 익명 보낸 사람(memberView, userId 없음)`() {
        val m = CommunityMessage.from(JSONObject(
            """{"id":101,"roomId":77,"senderId":-31,"type":"TEXT","content":"안녕하세요","createdAt":"2026-12-04T01:00:00.000Z","seq":"9",
               "clientMsgId":null,"deletedAt":null,"hidden":false,
               "sender":{"memberId":31,"name":"턴 도는 발레리나","isAnon":true,"avatar":"c3","userId":null,"isOwner":false,"isMe":false,"role":"MEMBER"}}""",
        ))!!
        assertEquals(101, m.id)
        assertEquals(9, m.seq)
        assertNull(m.clientMsgId)
        assertEquals(31, m.sender!!.memberId)
        assertNull(m.sender!!.userId)
        assertFalse(m.deleted)
        assertFalse(m.isSystem)
    }

    @Test fun `메시지 — SYSTEM 은 sender 없음, 삭제·가림·차단·답장`() {
        val sys = CommunityMessage.from(JSONObject("""{"id":1,"type":"SYSTEM","content":"• 안내\n• 둘째 줄","sender":null}"""))!!
        assertTrue(sys.isSystem)
        assertNull(sys.sender)
        assertNull(sys.seq)

        val del = CommunityMessage.from(JSONObject(
            """{"id":2,"deletedAt":"2026-12-04T00:00:00Z","hidden":1,"blocked":true,"replyTo":{"content":"원문","senderName":"댄서"}}""",
        ))!!
        assertEquals("TEXT", del.type)
        assertTrue(del.deleted)
        assertTrue(del.hidden)
        assertTrue(del.blocked)
        assertEquals("댄서", del.replyName)
        assertEquals("원문", del.replyContent)
    }

    @Test fun `메시지 — id 가 없으면 그 줄만 뺀다`() {
        assertNull(CommunityMessage.from(JSONObject("""{"content":"x"}""")))
        val page = CommunityMessagePage.from(JSONObject("""{"messages":[{"id":1,"seq":1},{"content":"no id"},{"id":2,"seq":2}],"hasMore":"1","lastSeq":2}"""))
        assertEquals(listOf(1, 2), page.messages.map { it.id })
        assertTrue(page.hasMore)
        assertEquals(2, page.lastSeq)
    }

    @Test fun `방 상태 — me 가 없으면 읽지 못한 것`() {
        assertNull(CommunityRoomState.from(JSONObject("""{"roomId":1,"name":"x"}""")))
        val s = CommunityRoomState.from(JSONObject(
            """{"roomId":77,"name":"발레","entryMode":"PROFILE","memberCount":3,"maxMembers":50,"lastSeq":12,
               "me":{"memberId":9,"isOwner":true,"isMe":true,"isAnon":true,"name":"나"},"notice":{"id":7703,"content":"공지"}}""",
        ))!!
        assertTrue(s.amOwner)
        assertEquals(9, s.me.memberId)
        assertEquals(7703, s.notice!!.id)
        assertEquals(CommunityEntryMode.PROFILE, s.entryMode)
    }

    @Test fun `목록 신호 — 증분과 절대값`() {
        val delta = CommunityRoomUpdate.from(JSONObject("""{"roomId":5,"lastMessage":"hi","lastMessageAt":"t","lastSeq":3,"unreadDelta":2}"""))!!
        assertEquals(2, delta.unreadDelta)
        assertNull(delta.unreadCount)
        val read = CommunityRoomUpdate.from(JSONObject("""{"roomId":5,"unreadCount":0}"""))!!
        assertEquals(0, read.unreadCount)
        assertNull(read.lastMessageAt)
        assertNull(CommunityRoomUpdate.from(JSONObject("""{"unreadCount":0}""")))
    }

    @Test fun `거절 — 알려진 사유·5xx 는 앱 문구, 4xx 그 밖은 서버 문구`() {
        val full = CommunityError.from(409, """{"message":"인원이 가득 찼어요.","code":"COMMUNITY_FULL"}""")
        assertEquals(CommunityError.FULL, full.code)
        assertNull(full.serverMessage)
        assertEquals(R.string.community_err_full, CommunityError.textRes(full.code))

        val server = CommunityError.from(500, """{"message":"Internal server error"}""")
        assertNull(server.serverMessage)
        assertEquals(R.string.community_err_network, CommunityError.textRes(server.code))

        val owned = CommunityError.from(409, """{"message":"방장인 방은 5개까지예요.","code":"COMMUNITY_OWNED_LIMIT"}""")
        assertEquals("방장인 방은 5개까지예요.", owned.serverMessage)

        val arr = CommunityError.from(400, """{"message":["첫 줄","둘째"]}""")
        assertEquals("첫 줄", arr.serverMessage)

        val html = CommunityError.from(502, "<html>bad gateway</html>")
        assertEquals("HTTP_502", html.code)
        assertNull(html.serverMessage)

        assertEquals(R.string.community_err_closed, CommunityError.textRes(CommunityError.NOT_FOUND))
        assertEquals(R.string.community_err_kicked, CommunityError.textRes("KICKED"))
        assertEquals(R.string.community_err_not_member, CommunityError.textRes(CommunityError.NOT_MEMBER))
    }

    @Test fun `입장 방식 — 방이 허용하는 모습만`() {
        assertEquals(listOf(CommunityDisplayMode.ANON, CommunityDisplayMode.PROFILE), CommunityEntryMode.BOTH.displayModes)
        assertEquals(listOf(CommunityDisplayMode.ANON), CommunityEntryMode.ANON.displayModes)
        assertEquals(listOf(CommunityDisplayMode.PROFILE), CommunityEntryMode.PROFILE.displayModes)
        assertFalse(CommunityEntryMode.ANON.allows(CommunityDisplayMode.PROFILE))
        assertEquals("c1", CommunityAvatarKey.normalized("c9"))
        assertEquals("c8", CommunityAvatarKey.normalized("c8"))
    }
}
