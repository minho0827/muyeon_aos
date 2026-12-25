package com.muyeon.network.dto.reqlist

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-18 GET /quotes/available?v=2 응답(req-list-api.md 2절) → 카드 모델. */
class ReqListDtoTest {
    private val adapter = Moshi.Builder().build().adapter(ReqListPageDto::class.java)

    @Test fun `카드 칸 · 남긴 말 · 학원 요청 · id 없는 칸 버림`() {
        val json = """{"needsGenre":false,"total":3,"page":0,"hasMore":true,"myCategoryIds":["ballet"],"hiddenCount":2,
            "sidoCounts":{"11":5,"28":1},
            "items":[
              {"id":178,"requesterId":412,"expiresAt":"2027-06-15T15:01:04.108Z","mySent":false,"cardTitle":"주 2회 · 오전 · 개인 레슨",
               "targetSummary":"성인 · 40대 이상 · 여성","categoryId":"ballet","categoryLabel":"발레","regionLabel":"인천 계양구 외 2곳","sidoCodes":["28"],
               "method":"visitThem","methodLabel":"강사 위치로","when":"negotiable","whenLabel":"시작 협의","days":["tue","fri"],"dayLabels":["화","금"],
               "timeLabels":["오전"],"formatLabels":["개인 레슨"],"requesterKind":"GENERAL","guestRequest":true,
               "answers":[{"questionId":"method","optionIds":["visitThem"]},{"questionId":"detail","text":"  허리가 안 좋아요  "}]},
              {"id":179,"requesterKind":"ACADEMY","academyName":"무용연 학원","payLabel":"시급 4~5만 원","employmentLabel":"파트타임","mySent":true,"hiddenBy":"requester"},
              {"cardTitle":"id 없음"}
            ]}"""
        val page = adapter.fromJson(json)!!.toDomain(0)
        assertEquals(2, page.items.size)
        assertEquals(3, page.total)
        assertTrue(page.hasMore)
        assertEquals(2, page.hiddenCount)
        assertEquals(mapOf("11" to 5, "28" to 1), page.sidoCounts)
        val a = page.items[0]
        assertEquals(412L, a.requesterId)
        assertEquals("negotiable", a.whenCode)
        assertEquals("허리가 안 좋아요", a.memo)
        assertTrue(a.guestRequest)
        assertFalse(a.isAcademy)
        assertEquals(listOf("tue", "fri"), a.dayCodes)
        val b = page.items[1]
        assertTrue(b.isAcademy)
        assertTrue(b.mySent)
        assertEquals("requester", b.hiddenBy)
        assertNull(b.memo)
        assertEquals(emptyList<String>(), b.dayLabels)
    }

    @Test fun `예전 칸만 와도 — requesterType 으로 학원 판별 · 지역은 region`() {
        val json = """{"items":[{"id":5,"requesterType":"ACADEMY","region":"서울 강남구"}]}"""
        val item = adapter.fromJson(json)!!.toDomain(1).items.single()
        assertTrue(item.isAcademy)
        assertEquals("서울 강남구", item.regionLabel)
        assertEquals(1, adapter.fromJson(json)!!.toDomain(1).page)
    }

    @Test fun `남긴 말 — 문의 글과 추가 요청 글을 둘 다, 줄을 바꿔서`() {
        val detail = "detail" to "무릎이 아파요"
        assertEquals("레슨비가 얼마예요?\n무릎이 아파요", ReqMemo.of(listOf(detail, "inquiry" to " 레슨비가 얼마예요? ")))
        assertEquals("무릎이 아파요", ReqMemo.of(listOf("inquiry" to null, detail)))
        assertEquals("같은 글", ReqMemo.of(listOf("inquiry" to "같은 글", "detail" to "같은 글")))
        assertNull(ReqMemo.of(listOf("academyName" to "라온")))
        val json = """{"items":[{"id":7,"answers":[{"questionId":"inquiry","text":"문의"},{"questionId":"detail","text":"요청"}]}]}"""
        assertEquals("문의\n요청", adapter.fromJson(json)!!.toDomain(0).items.single().memo)
    }

    @Test fun `iOS 와 같은 규칙 — 신규 번호 · 남긴 말은 학원 이름 · 지역 뺀 첫 글`() {
        val json = """{"newIds":[7],"items":[{"id":7,"answers":[{"questionId":"academyName","text":"라온"},{"questionId":"region","text":"서울"},
            {"questionId":"memo","text":"주말 가능"}]}]}"""
        val page = adapter.fromJson(json)!!.toDomain(0)
        assertEquals(setOf(7L), page.newIds)
        assertEquals("주말 가능", page.items.single().memo)
    }
}
