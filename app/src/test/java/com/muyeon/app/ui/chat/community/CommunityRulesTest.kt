package com.muyeon.app.ui.chat.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 닉네임 검사 · 내 방 목록 고치기 · 보내는 중 말풍선 합치기 · 커서 페이징 · 임시 저장 · 연타 막기. */
class CommunityRulesTest {

    // ───────── 익명 닉네임(서버 cleanAnonName 과 같은 규칙) ─────────

    @Test fun `닉네임 — 20자까지`() {
        assertNull(CommunityAnonName.problem("가".repeat(20)))
        assertEquals(CommunityAnonName.Problem.TOO_LONG, CommunityAnonName.problem("가".repeat(21)))
        // 앞뒤 공백·연속 공백은 서버처럼 정리하고 센다.
        assertNull(CommunityAnonName.problem("  " + "가".repeat(20) + "  "))
        // 이모지는 한 글자(코드 포인트 기준 — 서버 [...s].length 와 같다).
        assertNull(CommunityAnonName.problem("😀".repeat(20)))
        assertEquals(CommunityAnonName.Problem.TOO_LONG, CommunityAnonName.problem("😀".repeat(21)))
        assertNull(CommunityAnonName.problem(""))
    }

    @Test fun `닉네임 — 링크·전화번호 금지`() {
        listOf("http://a.b", "HTTPS://x", "www.muyeon", "010-1234-5678", "01012345678", "1234 5678", "123.4567", "연락 010 1234 5678")
            .forEach { assertEquals(it, CommunityAnonName.Problem.INVALID, CommunityAnonName.problem(it)) }
        listOf("턴 도는 발레리나", "발레리나 12", "무용수123", "3기 연습생")
            .forEach { assertNull(it, CommunityAnonName.problem(it)) }
    }

    @Test fun `닉네임 — 자르기와 랜덤`() {
        assertEquals("가".repeat(20), CommunityAnonName.clip("가".repeat(25)))
        assertEquals("😀".repeat(20), CommunityAnonName.clip("😀".repeat(21)))
        val r = CommunityAnonName.random("턴 도는, 점프하는", "발레리나,댄서")
        assertTrue(r, r in setOf("턴 도는 발레리나", "턴 도는 댄서", "점프하는 발레리나", "점프하는 댄서"))
        assertNull(CommunityAnonName.problem(r))
    }

    // ───────── [내 방] 목록 고치기 ─────────

    private fun card(id: Int, unread: Int = 0, at: String? = null, muted: Boolean = false) =
        CommunityRoomCard(roomId = id, name = "방$id", unreadCount = unread, lastMessageAt = at, muted = muted, joined = true)

    private val rooms = listOf(card(1, 0, "t1"), card(2, 3, "t2"), card(3, 1, "t3", muted = true))

    @Test fun `신호 — 증분은 더하고 새 글 방은 맨 위로`() {
        val r = CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 2, lastMessage = "새 글", lastMessageAt = "t9", lastSeq = 4, unreadDelta = 2), activeRoomId = null)
        assertFalse(r.needsReload)
        assertEquals(listOf(2, 1, 3), r.rooms.map { it.roomId })
        assertEquals(5, r.rooms[0].unreadCount)
        assertEquals("새 글", r.rooms[0].lastMessage)
        assertEquals(4, r.rooms[0].lastSeq)
    }

    @Test fun `신호 — 절대값(읽음)은 그대로 자리 유지`() {
        val r = CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 2, unreadCount = 0), activeRoomId = null)
        assertEquals(listOf(1, 2, 3), r.rooms.map { it.roomId })
        assertEquals(0, r.rooms[1].unreadCount)
    }

    @Test fun `신호 — 보고 있는 방은 늘리지 않는다`() {
        val r = CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 2, lastMessageAt = "t9", unreadDelta = 4), activeRoomId = 2)
        assertEquals(0, r.rooms.first { it.roomId == 2 }.unreadCount)
    }

    @Test fun `신호 — 음수 증분은 무시, 목록에 없는 방은 다시 읽기`() {
        val neg = CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 1, unreadDelta = -3), activeRoomId = null)
        assertEquals(0, neg.rooms.first { it.roomId == 1 }.unreadCount)
        assertTrue(CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 99, lastMessageAt = "t", unreadDelta = 1), null).needsReload)
        // 모르는 방 읽음 신호는 다시 읽을 필요 없다.
        assertFalse(CommunityMineReducer.apply(rooms, CommunityRoomUpdate(roomId = 99, unreadCount = 0), null).needsReload)
    }

    private fun state(id: Int, name: String = "새 방", members: Int = 4) = CommunityRoomState(
        roomId = id, name = name, intro = "소개", topic = CommunityTopic.EXAM, coverUrl = null, memberCount = members, maxMembers = 30,
        entryMode = CommunityEntryMode.ANON, lastSeq = 0, me = CommunityMember(memberId = 1, name = "나", isMe = true), notice = null,
    )

    @Test fun `들어감·만듦 — 맨 위, 안 읽음 0, 중복 없음`() {
        val added = CommunityMineReducer.upsert(rooms, state(9))
        assertEquals(listOf(9, 1, 2, 3), added.map { it.roomId })
        val again = CommunityMineReducer.upsert(rooms, state(2, "이름 바뀜"))
        assertEquals(listOf(2, 1, 3), again.map { it.roomId })
        assertEquals(0, again[0].unreadCount)
        assertEquals("이름 바뀜", again[0].name)
        assertTrue(again[0].joined)
    }

    @Test fun `정보 수정 — 그 줄만, 자리 그대로`() {
        val r = CommunityMineReducer.update(rooms, state(2, "고친 이름", members = 7))
        assertEquals(listOf(1, 2, 3), r.map { it.roomId })
        assertEquals("고친 이름", r[1].name)
        assertEquals(7, r[1].memberCount)
        assertEquals(3, r[1].unreadCount)
        assertEquals(rooms[0], r[0])
    }

    @Test fun `나감·읽음·알림 — 변화 없으면 같은 목록`() {
        assertEquals(listOf(1, 3), CommunityMineReducer.remove(rooms, 2).map { it.roomId })
        assertEquals(0, CommunityMineReducer.markRead(rooms, 2)[1].unreadCount)
        assertSame(rooms, CommunityMineReducer.markRead(rooms, 1))     // 이미 0
        assertSame(rooms, CommunityMineReducer.markRead(rooms, 42))    // 없는 방
        assertTrue(CommunityMineReducer.setMuted(rooms, 1, true)[0].muted)
    }

    @Test fun `칩 배지 — 알림 끈 방은 세지 않는다`() {
        assertEquals(3, CommunityMineReducer.unreadTotal(rooms))
    }

    @Test fun `둘러보기 — 참여·나감·다음 쪽 중복 빼기`() {
        val list = listOf(card(1).copy(joined = false, memberCount = 3), card(2).copy(joined = false))
        val joined = CommunityBrowseReducer.markJoined(list, state(1, members = 4))
        assertTrue(joined[0].joined)
        assertEquals(4, joined[0].memberCount)
        val left = CommunityBrowseReducer.markLeft(joined, 1)
        assertFalse(left[0].joined)
        assertEquals(3, left[0].memberCount)
        assertEquals(listOf(1, 2, 3), CommunityBrowseReducer.append(list, listOf(card(2), card(3), card(3))).map { it.roomId })
    }

    // ───────── 보내는 중 말풍선 합치기 ─────────

    private val me = CommunityMember(memberId = 9, name = "나", isMe = true)
    private fun msg(id: Int, seq: Int?, cid: String? = null, senderId: Int = 1) =
        CommunityMessage(id = id, roomId = 77, content = "m$id", seq = seq, clientMsgId = cid, sender = CommunityMember(memberId = senderId, name = "s"))

    @Test fun `보내는 중 말풍선은 같은 clientMsgId 저장본으로 바뀐다`() {
        val pending = CommunityMessage.pending(-1, 77, "안녕", me, "cid-1", "2026-12-04T00:00:00.000Z")
        val current = listOf(msg(10, 1), pending)
        val saved = msg(11, 2, cid = "cid-1", senderId = 9)
        val r = CommunityMessageMerge.merge(current, listOf(saved))
        assertEquals(listOf(10, 11), r.messages.map { it.id })
        assertEquals(setOf(-1), r.resolvedPendingIds)
        // 같은 저장본이 소켓으로 또 와도(에코) 하나.
        val again = CommunityMessageMerge.merge(r.messages, listOf(saved))
        assertEquals(listOf(10, 11), again.messages.map { it.id })
        assertTrue(again.resolvedPendingIds.isEmpty())
    }

    @Test fun `순번 순서 — 보내는 중은 맨 아래, 이전 글은 위로`() {
        val pending = CommunityMessage.pending(-2, 77, "x", me, "c2", "t")
        val r = CommunityMessageMerge.merge(listOf(msg(5, 5), pending), listOf(msg(3, 3), msg(7, 7)))
        assertEquals(listOf(3, 5, 7, -2), r.messages.map { it.id })
        assertEquals(7, CommunityMessageMerge.lastSeq(r.messages))
        assertEquals(3, CommunityMessageMerge.firstSeq(r.messages))
    }

    @Test fun `수정·삭제 신호는 같은 id 만 바꾼다`() {
        val list = listOf(msg(1, 1), msg(2, 2))
        val changed = CommunityMessageMerge.replace(list, msg(2, 2).copy(deleted = true))!!
        assertTrue(changed[1].deleted)
        assertNull(CommunityMessageMerge.replace(list, msg(99, 9)))
    }

    @Test fun `얼굴·이름은 연속 묶음의 첫 줄만`() {
        val a1 = msg(1, 1, senderId = 1)
        val a2 = msg(2, 2, senderId = 1)
        val b = msg(3, 3, senderId = 2)
        val sys = CommunityMessage(id = 4, roomId = 77, type = "SYSTEM", seq = 4)
        assertTrue(CommunityMessageMerge.showsHead(null, a1))
        assertFalse(CommunityMessageMerge.showsHead(a1, a2))
        assertTrue(CommunityMessageMerge.showsHead(a2, b))
        assertTrue(CommunityMessageMerge.showsHead(sys, msg(5, 5, senderId = 2)))
    }

    // ───────── 커서 페이징 ─────────

    @Test fun `페이징 — 같은 커서 한 번만, 마지막 쪽에서 멈춤`() {
        val p = CommunityCursorPager()
        p.reset("c1", more = true)
        assertEquals("c1", p.begin())
        assertNull(p.begin())                    // 읽는 중
        p.succeed("c2", more = true)
        assertEquals("c2", p.begin())
        p.succeed(null, more = false)
        assertFalse(p.hasMore)
        assertNull(p.begin())                    // 마지막 쪽
    }

    @Test fun `페이징 — 실패하면 같은 커서 다시, 새로고침은 1쪽부터`() {
        val p = CommunityCursorPager()
        p.reset("c1", more = true)
        assertEquals("c1", p.begin())
        p.fail("c1")
        assertTrue(p.failed)
        assertEquals("c1", p.begin())            // 다시 시도
        p.succeed("c1", more = true)             // 서버가 같은 커서를 또 주면 멈춘다(무한 반복 방지)
        assertNull(p.begin())
        p.reset("c1", more = true)               // 새로고침 — 기록을 비운다
        assertEquals("c1", p.begin())
        p.reset(null, more = true)               // 커서 없이 hasMore=true 는 멈춘다
        assertNull(p.begin())
    }

    // ───────── 만들기 임시 저장 ─────────

    private class MemoryStore : CommunityDraftStore {
        var value: String? = null
        override fun read() = value
        override fun write(value: String?) { this.value = value }
    }

    @Test fun `임시 저장 — 쓴 내용이 있으면 남고, 없으면 지운다`() {
        val store = MemoryStore()
        val repo = CommunityDraftRepo(store)
        assertNull(repo.load())
        repo.save(CommunityCreateDraft(anonName = "닉", avatar = "c4"))      // 이름·소개 없음 → 저장 안 함
        assertNull(store.value)
        val d = CommunityCreateDraft(name = "발레 입시", intro = "규칙", topic = "EXAM", maxMembers = 30, entryMode = "ANON", display = "ANON", anonName = "댄서", avatar = "c5")
        repo.save(d)
        assertEquals(d, repo.load())                                       // 앱을 다시 켜도 같은 값
        repo.save(d.copy(name = "", intro = "  "))                         // 다 지우면 저장본도 지운다
        assertNull(store.value)
        repo.save(d)
        repo.clear()                                                       // 삭제하고 나가기·만들기 성공
        assertNull(repo.load())
    }

    @Test fun `임시 저장 — 깨진 값·범위 밖 값은 고쳐 읽는다`() {
        assertNull(CommunityCreateDraft.fromJson("not json"))
        val d = CommunityCreateDraft.fromJson("""{"name":"x","maxMembers":500,"topic":"??","entryMode":"zz","display":"WHAT","avatar":"c99"}""")!!
        assertEquals(CommunityLimits.MEMBERS_MAX, d.maxMembers)
        assertEquals("FREE", d.topic)
        assertEquals("BOTH", d.entryMode)
        assertEquals("ANON", d.display)
        assertEquals("c1", d.avatar)
        assertEquals("", d.intro)
    }

    // ───────── 연타 막기 ─────────

    @Test fun `연타 — 0_6초 안의 두 번째 누름은 버린다`() {
        var now = 1_000L
        val g = CommunityTapGuard(600L) { now }
        assertTrue(g.pass())
        now += 100
        assertFalse(g.pass())
        now += 600
        assertTrue(g.pass())
    }
}
