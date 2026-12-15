package com.muyeon.app.ui.chat

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

/** ★ 2026-12-15 길게 누르기 [복사] — 카드 · 안내 줄 → 보이는 순서대로 한 줄에 하나. */
class ChatCardCopyTextTest {
    private lateinit var zone: TimeZone

    @Before fun setUp() {
        zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul")) // 약속 카드 시각은 기기 시간대로 보인다
    }

    @After fun tearDown() = TimeZone.setDefault(zone)

    private fun msg(
        type: String, content: String, deleted: Boolean = false,
        surveyDone: Boolean? = null, surveySeq: Int? = null, surveySentAt: String? = null, surveyRevision: Int? = null,
    ) = ChatMessage(
        id = 1, roomId = 1, senderId = 7, type = type, content = content, imageUrl = null, replyToId = null, editedAt = null,
        deletedAt = if (deleted) "2026-12-15T00:00:00Z" else null, replyTo = null, createdAt = "2026-12-15T00:00:00Z", sender = null,
        surveyDone = surveyDone, surveySeq = surveySeq, surveySentAt = surveySentAt, surveyRevision = surveyRevision,
        surveyRespondedAt = null, surveyUpdatedAt = null, reactions = null,
    )

    @Test fun `글은 본문 그대로`() {
        assertEquals("안녕하세요\n내일 봬요", ChatCardCopyText.of(msg("TEXT", "안녕하세요\n내일 봬요")))
    }

    @Test fun `회색 안내 줄은 보이는 글`() {
        assertEquals("레슨 예약이 확정됐어요", ChatCardCopyText.of(msg("SYSTEM", "레슨 예약이 확정됐어요")))
        assertEquals("📩 발레 레슨 견적을 요청했어요", ChatCardCopyText.of(msg("QUOTE_REQUEST", """{"quoteId":1,"category":"ballet"}""")))
        assertEquals("📩 견적을 요청했어요", ChatCardCopyText.of(msg("QUOTE_REQUEST", "not json")))
        assertEquals("회원이 레슨 전 설문에 응답했어요", ChatCardCopyText.of(msg("SURVEY_UPDATE", """{"dispatchId":3}""")))
        assertEquals(
            "회원이 레슨 전 설문을 수정했어요 (3번째)",
            ChatCardCopyText.of(msg("SURVEY_UPDATE", """{"dispatchId":3,"action":"EDIT","revision":3}""")),
        )
    }

    @Test fun `예약금 카드 - 제목 상태 금액 레슨비`() {
        val c = """{"depositId":9,"amount":30000,"lessonFee":80000,"remainingAmount":50000,"status":"REQUESTED"}"""
        assertEquals("예약금\n결제 대기\n30,000원\n1회 레슨비 80,000원 · 레슨 날 50,000원", ChatCardCopyText.of(msg("DEPOSIT_REQUEST", c)))
        val paid = """{"depositId":9,"amount":30000,"status":"PAID"}"""
        assertEquals("예약금\n결제 완료\n30,000원", ChatCardCopyText.of(msg("DEPOSIT_REQUEST", paid)))
        // 모양이 틀리면 화면처럼 한 줄
        assertEquals("예약금", ChatCardCopyText.of(msg("DEPOSIT_REQUEST", "{}")))
    }

    @Test fun `약속 제안 카드 - 제목 상태 날짜 장소 메모 결제 금액, 버튼 · 안내 문장은 없음`() {
        val c = """{"proposalId":5,"startAt":"2026-12-20T06:00:00.000Z","durationMin":90,"place":"강남 연습실","memo":"토슈즈 지참",
            |"status":"AWAITING_PAYMENT","totalPrice":80000,"depositAmount":30000}""".trimMargin()
        assertEquals(
            "레슨 약속 제안\n결제 대기\n12월 20일(일) 오후 3:00 · 90분\n강남 연습실\n토슈즈 지참\n총 레슨비 80,000원 · 예약금 30,000원",
            ChatCardCopyText.of(msg("LESSON_PROPOSAL", c)),
        )
        val accepted = """{"proposalId":5,"startAt":"2026-12-20T06:00:00.000Z","status":"ACCEPTED","place":null,"memo":""}"""
        assertEquals("레슨 약속 제안\n수락됨\n12월 20일(일) 오후 3:00 · 60분", ChatCardCopyText.of(msg("LESSON_PROPOSAL", accepted)))
    }

    @Test fun `레슨 일정 카드 - 머리 시각 장소`() {
        val c = """{"lessonId":2,"verb":"변경","by":"jay","when":"12월 20일(일) 오후 3:00","place":"강남 연습실"}"""
        assertEquals("jay님이 변경한 레슨 일정\n12월 20일(일) 오후 3:00\n강남 연습실", ChatCardCopyText.of(msg("LESSON_CARD", c)))
        assertEquals("레슨 일정 등록\n레슨 일정", ChatCardCopyText.of(msg("LESSON_CARD", """{"lessonId":2}""")))
    }

    @Test fun `설문 카드 - 머리 응답 완료 제목 회차`() {
        val c = """{"dispatchId":3,"title":"첫 레슨 전 설문"}"""
        assertEquals(
            "2차 · 12월 5일 발송\n응답 완료\n첫 레슨 전 설문\n3번째 응답본이에요",
            ChatCardCopyText.of(msg("SURVEY_CARD", c, surveyDone = true, surveySeq = 2, surveySentAt = "2026-12-05T01:00:00Z", surveyRevision = 3)),
        )
        assertEquals("레슨 전 설문\n첫 레슨 전 설문", ChatCardCopyText.of(msg("SURVEY_CARD", c)))
    }

    @Test fun `견적 카드 - 보이는 순서, 버튼 글자 없음`() {
        val c = """{"id":12,"name":"김무용","career":"Y5_10","region":"서울 강남구","service":"발레",
            |"priceAmount":50000,"priceUnit":"PER_SESSION","price":"회당 50,000원","hallFee":"SEPARATE","durationMin":60,"place":"강남 연습실",
            |"paymentMode":"DEPOSIT","depositAmount":20000,
            |"attachment":{"type":"RESUME","title":"발레 강사 이력서","intro":"","oneLiner":"기초부터 차근차근","career":"Y5_10","school":"한예종",
            |"highlights":["국립발레단 객원"]}}""".trimMargin()
        assertEquals(
            listOf(
                "서비스 견적", "김무용", "5~10년 · 서울 강남구", "서비스 발레 레슨", "회당 50,000원", "홀비 별도",
                "수업 60분 · 강남 연습실", "예약금 20,000원",
                "이력서 · 발레 강사 이력서", "기초부터 차근차근", "5~10년 · 한예종", "· 국립발레단 객원",
            ).joinToString("\n"),
            ChatCardCopyText.of(msg("QUOTE_CARD", c)),
        )
    }

    @Test fun `금액 없는 견적 - 메모가 금액 자리, null 칸은 빠진다`() {
        val c = """{"name":"","career":null,"region":null,"service":"현대무용","price":"상담 후 결정","paymentMode":"FULL"}"""
        assertEquals("서비스 견적\n강사\n서비스 현대무용 레슨\n상담 후 결정", ChatCardCopyText.of(msg("QUOTE_CARD", c)))
    }

    @Test fun `복사할 것이 없으면 null`() {
        assertNull(ChatCardCopyText.of(msg("IMAGE", "")))
        assertNull(ChatCardCopyText.of(msg("TEXT", "   ")))
        assertNull(ChatCardCopyText.of(msg("QUOTE_CARD", "not json")))
        assertNull(ChatCardCopyText.of(msg("LESSON_PROPOSAL", "oops")))
        assertNull(ChatCardCopyText.of(msg("SYSTEM", "안내", deleted = true)))
    }
}
