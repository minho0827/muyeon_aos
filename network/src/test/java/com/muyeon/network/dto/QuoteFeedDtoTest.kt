package com.muyeon.network.dto

import com.muyeon.network.dto.quotefeed.QuoteFeedAvailableDto
import com.muyeon.network.dto.quotefeed.QuoteFeedHomePageDto
import com.muyeon.network.dto.quotefeed.QuoteFeedItemDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-11-08 '레슨을 찾는 회원들' — quotes home · available 응답 → 앱 모델. */
class QuoteFeedDtoTest {
    private val moshi = Moshi.Builder().build()

    @Test fun `홈 — 요일 순서 맞춤 · id 없는 칸 버림 · isMine·canRespond 그대로`() {
        val type = Types.newParameterizedType(List::class.java, QuoteFeedItemDto::class.java)
        val json = """[
            {"id":7,"categoryId":"ballet","region":"서울 강남구","answers":[{"questionId":"days","optionIds":["sat","mon"]},{"questionId":"time","optionIds":["evening"]},{"questionId":"format","optionIds":["private"]}],
             "createdAt":"2026-11-08T01:00:00.000Z","isDemo":false,"isMine":true,"canRespond":false},
            {"categoryId":"korean"}]"""
        val items = moshi.adapter<List<QuoteFeedItemDto>>(type).fromJson(json)!!.mapNotNull { it.toDomain() }
        assertEquals(1, items.size)
        assertEquals(listOf("mon", "sat"), items[0].days)
        assertEquals(listOf("evening"), items[0].times)
        assertTrue(items[0].isMine)
        assertFalse(items[0].canRespond)
    }

    @Test fun `강사 목록 — 보낼 수 있는 요청만 오므로 canRespond, 비회원 요청 표시`() {
        val json = """{"needsGenre":false,"items":[{"id":3,"categoryId":"modern","region":"","answers":[{"questionId":"detail","text":"비공개"}],"guestRequest":true}],"total":21,"page":0,"hasMore":true}"""
        val p = moshi.adapter(QuoteFeedAvailableDto::class.java).fromJson(json)!!.toDomain(0)
        assertTrue(p.hasMore)
        assertEquals("1", p.next)
        assertTrue(p.items[0].canRespond)
        assertTrue(p.items[0].guestRequest)
        assertEquals(null, p.items[0].region)
    }

    @Test fun `전체 목록(home·page) — 홈 카드 그대로, 커서는 다음 장 있을 때만`() {
        val json = """{"items":[{"id":5,"categoryId":"ballet","isMine":false,"canRespond":false}],"hasMore":true,"nextCursor":"abc"}"""
        val p = moshi.adapter(QuoteFeedHomePageDto::class.java).fromJson(json)!!.toDomain()
        assertEquals("abc", p.next)
        assertTrue(p.hasMore)
        assertFalse(p.items[0].canRespond)
        val end = moshi.adapter(QuoteFeedHomePageDto::class.java).fromJson("""{"items":[],"hasMore":false,"nextCursor":null}""")!!.toDomain()
        assertFalse(end.hasMore)
        assertEquals(null, end.next)
    }

    @Test fun `홈 — 새 카드 칸이 있으면 목록 카드(card) · 없으면 null`() {
        val type = Types.newParameterizedType(List::class.java, QuoteFeedItemDto::class.java)
        val json = """[
            {"id":9,"categoryId":"ballet","region":"서울 마포구","answers":[{"questionId":"days","optionIds":["sat"]},{"questionId":"detail","text":"주말 원해요"}],
             "createdAt":"2026-12-18T01:00:00.000Z","isMine":false,"canRespond":true,
             "cardTitle":"주 1회 · 오후 · 개인 레슨","targetSummary":"성인 · 30대","regionLabel":"서울 마포구","when":"asap","days":["sat"],
             "dayLabels":["토"],"timeLabels":["오후"],"formatLabels":["개인 레슨"],"requesterKind":"GENERAL","mySent":true,"expiresAt":"2026-12-24T03:00:00Z"},
            {"id":10,"categoryId":"korean"}]"""
        val items = moshi.adapter<List<QuoteFeedItemDto>>(type).fromJson(json)!!.mapNotNull { it.toDomain() }
        val c = items[0].card!!
        assertEquals("주 1회 · 오후 · 개인 레슨", c.cardTitle)
        assertEquals("asap", c.whenCode)
        assertEquals(listOf("sat"), c.dayCodes)
        assertEquals("주말 원해요", c.memo)
        assertTrue(c.mySent)
        assertEquals("2026-12-24T03:00:00Z", c.expiresAt)
        assertEquals(null, items[1].card)
    }
}
