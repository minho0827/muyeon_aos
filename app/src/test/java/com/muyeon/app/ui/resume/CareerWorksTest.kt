package com.muyeon.app.ui.resume

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 12-19 공연 이력 펼침 · 정보 수정 요청 — 계약 dev-1219-api 4절 모양 읽기 · 보내기 규칙. */
class CareerWorksTest {
    @Test fun perfItemKeepsLinkKeyOnlyWhenLinked() {
        assertFalse(PerfItem("2024", "호두").toJson().has("performanceId"))
        assertEquals(231, PerfItem("2024", "호두", "", 231).toJson().getInt("performanceId"))
        assertEquals(231, PerfItem.from(JSONObject("""{"year":"2024","title":"호두","role":"","performanceId":231}""")).performanceId)
        assertNull(PerfItem.from(JSONObject("""{"year":"2024","title":"호두","performanceId":null}""")).performanceId)
    }

    @Test fun worksDropEtcGenreAndEmptyDescription() {
        val w = CareerWork.list("""{"items":[{"id":231,"title":"호두까기인형","posterUrl":null,"posterCredit":"출처: KOPIS","genre":"기타","company":"국립발레단","venue":"예술의전당","year":"2024","description":"","fellows":[{"userId":205,"name":"이서준","image":null,"role":"왕자 역","memberType":"TEACHER"}]}]}""").single()
        assertNull(w.genre); assertNull(w.description); assertNull(w.posterUrl)
        assertEquals("출처: KOPIS", w.posterCredit)
        assertEquals(205, w.fellows.single().userId)
    }

    @Test fun summaryMissingIsNullAndMoreOnlyWhenDiffers() {
        val l = CareerWork.list("""{"items":[
            {"id":1,"title":"a","description":"긴 소개"},
            {"id":2,"title":"b","summary":"한 줄 요약","description":"긴 소개"},
            {"id":3,"title":"c","summary":"같은 글","description":"같은 글"},
            {"id":4,"title":"d","summary":"요약만","description":null},
            {"id":5,"title":"e","summary":null,"description":"소개"}]}""")
        assertNull(l[0].summary); assertFalse(l[0].hasMore)
        assertEquals("한 줄 요약", l[1].summary); assertTrue(l[1].hasMore)
        assertFalse(l[2].hasMore)
        assertFalse(l[3].hasMore)
        assertNull(l[4].summary); assertFalse(l[4].hasMore)
    }

    @Test fun fellowGenresMaxTwoAndMissingIsEmpty() {
        val l = CareerWork.list("""{"items":[{"id":1,"title":"지젤","fellows":[{"userId":3,"name":"김하늘","genres":["발레","현대무용","한국무용"],"memberType":"DANCER"},{"userId":4,"name":"박서윤"}]}]}""").single().fellows
        assertEquals(listOf("발레", "현대무용"), l[0].genres)
        assertTrue(l[1].genres.isEmpty())
    }

    @Test fun pendingStatuses() {
        val l = FixRequest.list("""{"items":[{"id":1,"targetUserId":161,"section":"performance","lineYear":"2018","lineTitle":"겨울","status":"REVIEWING"},{"id":2,"targetUserId":161,"section":"performance","lineYear":"2016","lineTitle":"학교","status":"REJECTED"}]}""")
        assertTrue(l[0].pending); assertFalse(l[1].pending)
    }

    @Test fun canSendRules() {
        assertTrue(FixRequestRules.canSend(owner = true, message = "", images = 1, uploading = false))
        assertFalse(FixRequestRules.canSend(owner = true, message = "", images = 0, uploading = false))
        assertFalse(FixRequestRules.canSend(owner = true, message = "", images = 1, uploading = true))
        assertFalse(FixRequestRules.canSend(owner = false, message = "짧음", images = 3, uploading = false))
        assertTrue(FixRequestRules.canSend(owner = false, message = "연도가 다름요", images = 0, uploading = false))
        assertFalse(FixRequestRules.canSend(owner = false, message = "가".repeat(301), images = 0, uploading = false))
    }

    @Test fun draftOmitsEmptyOptionalFields() {
        val j = FixRequestDraft(161, "performance", "2018", "겨울", "2018 겨울 · 군무", " ", images = List(7) { "u$it" }).toJson()
        assertFalse(j.has("workTitle"))
        assertEquals(5, j.getJSONArray("images").length())
        assertEquals("", j.getString("message"))
    }

    @Test fun lineText() = assertEquals("2024 호두까기인형 · 클라라 역", FixRequestRules.lineText(PerfItem("2024", "호두까기인형", "클라라 역")))

    @Test fun seenIdsAddDedupAndCap() {
        assertEquals(listOf(1, 2, 3), CareerSeenIds.decode("1,2,x,3,2"))
        assertEquals(emptyList<Int>(), CareerSeenIds.decode(null))
        assertEquals(listOf(2, 3, 1), CareerSeenIds.add(listOf(1, 2, 3), 1))
        assertEquals(listOf(2, 3, 4), CareerSeenIds.add(listOf(1, 2, 3), 4, cap = 3))
        assertEquals((2..501).toList(), CareerSeenIds.add((1..500).toList(), 501))
        assertEquals("5,6", CareerSeenIds.encode(listOf(5, 6)))
    }
}
