package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.chat.ChatReaction
import com.muyeon.app.ui.chat.community.poll.CommunityPoll
import com.muyeon.app.ui.chat.community.poll.CommunityPollOption
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 PACERA 방 규칙 — 사진 격자 · 읽음 수 · 답장·보내는 중 합치기 · 길게 누르기 행동 · 방 링크 · 참여자 순서 · 새 응답 값. */
class CommunityRoomRulesTest {

    private val me = CommunityMember(memberId = 1, name = "나", isMe = true)

    private fun msg(id: Int, sender: Int, seq: Int?, type: String = "TEXT", content: String = "m$id", cid: String? = null, imageUrl: String? = null) =
        CommunityMessage(
            id = id, roomId = 7, type = type, content = content, createdAt = "2026-12-05T01:00:00.000Z", seq = seq, clientMsgId = cid,
            imageUrl = imageUrl, sender = if (type == "SYSTEM") null else CommunityMember(memberId = sender, name = "s$sender"),
        )

    // ───────── 사진 격자 ─────────

    @Test fun `격자 줄 구성 — PACERA 표 그대로`() {
        val want = mapOf(
            1 to listOf(1), 2 to listOf(2), 3 to listOf(3), 4 to listOf(2, 2), 5 to listOf(3, 2), 6 to listOf(3, 3),
            7 to listOf(3, 2, 2), 8 to listOf(3, 3, 2), 9 to listOf(3, 3, 3), 10 to listOf(4, 3, 3),
        )
        want.forEach { (n, rows) -> assertEquals("n=$n", rows, CommunityImageGrid.rows(n)) }
        // 칸 합 = 장 수.
        (1..10).forEach { assertEquals(it, CommunityImageGrid.rows(it).sum()) }
        assertTrue(CommunityImageGrid.rows(0).isEmpty())
    }

    @Test fun `격자 줄 높이 — 가장 많은 칸 기준 정사각`() {
        assertEquals((240f - 1f) / 2, CommunityImageGrid.cellHeight(4), 0.001f)
        assertEquals((240f - 3f) / 4, CommunityImageGrid.cellHeight(10), 0.001f)
    }

    @Test fun `한 장 — 220x280 안, 비율 0_75~2 로 자름, 모르면 정사각`() {
        assertEquals(220f to 220f, CommunityImageGrid.singleBox(null))
        assertEquals(220f to 110f, CommunityImageGrid.singleBox(2f))
        assertEquals(220f to 110f, CommunityImageGrid.singleBox(5f))      // 너무 넓으면 2:1
        assertEquals(210f to 280f, CommunityImageGrid.singleBox(0.75f))   // 세로는 280 까지
        assertEquals(210f to 280f, CommunityImageGrid.singleBox(0.2f))    // 너무 길면 3:4
    }

    @Test fun `사진 주소 — 쉼표로 나누고 최대 10장`() {
        val urls = (1..12).joinToString(", ") { "u$it" }
        val m = msg(1, 2, 1, type = "IMAGE", imageUrl = urls)
        assertEquals(10, m.imageUrls.size)
        assertEquals("u1", m.imageUrls.first())
        assertTrue(m.isImage)
    }

    // ───────── 읽음 수 ─────────

    @Test fun `안 읽은 수 — 보낸 사람 빼고 읽은 순번이 작은 사람`() {
        val reads = mapOf(1 to 10, 2 to 5, 3 to 9, 4 to 10)
        assertEquals(2, CommunityReadRules.unread(reads, msg(100, 1, 10)))   // 2,3 이 안 읽음
        assertEquals(0, CommunityReadRules.unread(reads, msg(100, 1, 5)))
        // 보낸 사람 자신은 세지 않는다.
        assertEquals(1, CommunityReadRules.unread(reads, msg(100, 2, 10)))
    }

    @Test fun `안 읽은 수 — 시스템·보내는 중·순번 없음은 0`() {
        val reads = mapOf(2 to 0)
        assertEquals(0, CommunityReadRules.unread(reads, msg(1, 0, 5, type = "SYSTEM")))
        assertEquals(0, CommunityReadRules.unread(reads, msg(-1, 1, null)))
        assertEquals(0, CommunityReadRules.unread(reads, msg(3, 1, null)))
    }

    @Test fun `읽음 신호 — 올라갈 때만, 그대로면 같은 맵`() {
        val reads = mapOf(2 to 5)
        assertEquals(mapOf(2 to 8), CommunityReadRules.apply(reads, 2, 8))
        assertSame(reads, CommunityReadRules.apply(reads, 2, 3))
        assertSame(reads, CommunityReadRules.apply(reads, 2, 5))
        assertSame(reads, CommunityReadRules.apply(reads, 0, 9))
        assertEquals(mapOf(2 to 5, 3 to 1), CommunityReadRules.apply(reads, 3, 1))
    }

    // ───────── 답장·보내는 중 ─────────

    @Test fun `답장 한 줄 — 사진·투표·빈 글`() {
        val l = CommunityReplyRules.Labels("사진", "투표", "메시지")
        assertEquals("사진", CommunityReplyRules.snippet("IMAGE", "", l))
        assertEquals("투표", CommunityReplyRules.snippet("POLL", "12", l))
        assertEquals("안녕", CommunityReplyRules.snippet("TEXT", "안녕", l))
        assertEquals("메시지", CommunityReplyRules.snippet("TEXT", "  ", l))
    }

    @Test fun `답장 가능 — 저장된 보통 글만`() {
        assertTrue(CommunityReplyRules.canReply(msg(5, 2, 5)))
        assertFalse(CommunityReplyRules.canReply(msg(-1, 1, null)))
        assertFalse(CommunityReplyRules.canReply(msg(5, 0, 5, type = "SYSTEM")))
        assertFalse(CommunityReplyRules.canReply(msg(5, 2, 5).copy(deleted = true)))
    }

    @Test fun `사진 보내는 중 말풍선 — 같은 clientMsgId 저장본이 오면 바꿔 끼운다(인용 유지)`() {
        val reply = CommunityReplyRef(id = 3, senderName = "s2", content = "원문", type = "TEXT")
        val pending = CommunityMessage.pending(-1, 7, "", me, "c-1", "2026-12-05T01:00:00.000Z", type = "IMAGE", localUris = listOf("content://a"), replyTo = reply)
        assertTrue(pending.isPending && pending.isImage)
        assertEquals(3, pending.replyTo?.id)
        val saved = msg(50, 1, 50, type = "IMAGE", cid = "c-1", imageUrl = "https://x/a.jpg").copy(replyTo = reply)
        val r = CommunityMessageMerge.merge(listOf(msg(3, 2, 3), pending), listOf(saved))
        assertEquals(listOf(3, 50), r.messages.map { it.id })
        assertEquals(setOf(-1), r.resolvedPendingIds)
        assertTrue(r.messages.last().localUris.isEmpty())
        assertEquals("원문", r.messages.last().replyContent)
    }

    @Test fun `인용 원문 찾기`() {
        val list = listOf(msg(3, 2, 3), msg(4, 2, 4))
        assertEquals(1, CommunityReplyRules.indexOf(list, 4))
        assertEquals(-1, CommunityReplyRules.indexOf(list, 99))
    }

    // ───────── 길게 누르기 ─────────

    @Test fun `행동 — 남의 글은 신고, 내 글은 삭제, 방장만 공지, 사진은 복사 없음`() {
        val other = msg(5, 2, 5).copy(reactions = listOf(ChatReaction("👍", 2, true)))
        val a = CommunityMessageActions.of(other, mine = false, amOwner = false)
        assertTrue(a.canReact && a.canReply && a.canCopy && a.canReport)
        assertFalse(a.canDelete || a.canSetNotice)
        assertEquals("👍", a.myReaction)

        val mineImg = msg(6, 1, 6, type = "IMAGE", imageUrl = "u")
        val b = CommunityMessageActions.of(mineImg, mine = true, amOwner = true)
        assertTrue(b.canDelete && b.canReply)
        assertFalse(b.canCopy || b.canReport || b.canSetNotice)

        val c = CommunityMessageActions.of(msg(7, 1, 7), mine = true, amOwner = true)
        assertTrue(c.canSetNotice)
    }

    @Test fun `행동 — 보내는 중·지운 글은 반응·답장 없음`() {
        val p = CommunityMessageActions.of(msg(-2, 1, null), mine = true, amOwner = false)
        assertFalse(p.canReact || p.canReply || p.canDelete)
        val d = CommunityMessageActions.of(msg(8, 2, 8).copy(deleted = true), mine = false, amOwner = true)
        assertFalse(d.canReact || d.canReply || d.canReport)
    }

    // ───────── 방 링크·참여자 ─────────

    @Test fun `방 링크 — 만들기와 읽기`() {
        assertEquals("https://muyeon.co.kr/chat/community/12", CommunityRoomLink.of(12))
        assertEquals(12, CommunityRoomLink.roomIdOf("/chat/community/12"))
        assertEquals(12, CommunityRoomLink.roomIdOf("/chat/community/12/?x=1"))
        // 1:1 방 주소·잘못된 주소는 아님.
        assertNull(CommunityRoomLink.roomIdOf("/chat/12"))
        assertNull(CommunityRoomLink.roomIdOf("/chat/community/abc"))
        assertNull(CommunityRoomLink.roomIdOf("/chat/community/0"))
    }

    @Test fun `참여자 순서 — 방장, 나, 나머지 받은 순`() {
        val a = CommunityMember(memberId = 3, name = "a")
        val owner = CommunityMember(memberId = 4, name = "o", isOwner = true)
        val b = CommunityMember(memberId = 5, name = "b")
        assertEquals(listOf(4, 1, 3, 5), CommunityMemberOrder.sort(listOf(a, me, owner, b)).map { it.memberId })
    }

    // ───────── 투표 메시지 합치기 ─────────

    private fun poll(id: Int, mine: List<Int> = emptyList(), votes: Int = 0) = CommunityPoll(
        id = id, roomId = 7, messageId = 40, question = "q", myOptionIds = mine,
        options = listOf(CommunityPollOption(id = 1, text = "a", voteCount = votes), CommunityPollOption(id = 2, text = "b")),
    )

    @Test fun `poll-updated — 집계는 새 값, 내 표는 지킨다, 없으면 같은 목록`() {
        val m = msg(40, 2, 40, type = "POLL", content = "9").copy(poll = poll(9, mine = listOf(1)))
        val out = CommunityPollMerge.apply(listOf(m), poll(9, votes = 3))
        assertEquals(3, out[0].poll!!.options[0].voteCount)
        assertEquals(listOf(1), out[0].poll!!.myOptionIds)
        val list = listOf(m)
        assertSame(list, CommunityPollMerge.apply(list, poll(10)))
    }

    @Test fun `상세에서 투표 — 그 투표 내 표만`() {
        val m = msg(40, 2, 40, type = "POLL").copy(poll = poll(9))
        assertEquals(listOf(2), CommunityPollMerge.applyMine(listOf(m), 9, listOf(2))[0].poll!!.myOptionIds)
    }

    // ───────── 새 응답 값 ─────────

    @Test fun `방 상태 — visibleFromSeq(me 우선)·reads·createdAt`() {
        val s = CommunityRoomState.from(
            JSONObject(
                """{"roomId":7,"name":"방","createdAt":"2026-12-01T00:00:00.000Z","visibleFromSeq":3,
                   "me":{"memberId":1,"name":"나","visibleFromSeq":5},
                   "reads":[{"memberId":1,"seq":9},{"memberId":"2","seq":"4"},{"seq":1}]}""",
            ),
        )!!
        assertEquals(5, s.visibleFromSeq)
        assertEquals(mapOf(1 to 9, 2 to 4), s.reads)
        assertEquals("2026-12-01T00:00:00.000Z", s.createdAt)
    }

    @Test fun `메시지 — 답장 인용·반응·투표`() {
        val m = CommunityMessage.from(
            JSONObject(
                """{"id":11,"roomId":7,"type":"POLL","content":"9","seq":11,
                   "replyTo":{"id":3,"senderName":"익명1","content":"","type":"IMAGE","imageUrl":"a.jpg,b.jpg"},
                   "reactions":[{"emoji":"👍","count":2,"mine":true},{"emoji":"x","count":0}],
                   "poll":{"id":9,"question":"점심","kind":"DATE","closedAt":"2026-12-05T00:00:00.000Z","options":[{"id":1,"date":"2026-12-06","voteCount":"2"}]}}""",
            ),
        )!!
        assertEquals(3, m.replyTo?.id)
        assertEquals("a.jpg", m.replyTo?.firstImage)
        assertEquals(1, m.reactions.size)
        assertTrue(m.reactions[0].mine)
        assertTrue(m.isPoll)
        assertTrue(m.poll!!.closed)   // 마감 시각이 지나면 서버가 closedAt 을 채운다
        assertEquals("2026-12-06", m.poll!!.options[0].date)
        assertEquals(2, m.poll!!.options[0].voteCount)
    }

    @Test fun `거절 사유 — 사진·투표 코드는 앱 문구`() {
        val e = CommunityError.from(409, """{"code":"COMMUNITY_POLL_CLOSED","message":"closed"}""")
        assertEquals(CommunityError.POLL_CLOSED, e.code)
        assertNull(e.serverMessage)
        assertEquals(com.muyeon.app.R.string.community_err_poll_closed, CommunityError.textRes(e.code))
        assertEquals(com.muyeon.app.R.string.community_err_image_invalid, CommunityError.textRes(CommunityError.IMAGE_INVALID))
    }
}
