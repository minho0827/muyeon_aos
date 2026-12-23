package com.muyeon.app.ui.quote.draft

import com.muyeon.app.ui.quote.QuoteAnswer
import com.muyeon.app.ui.quote.QuoteAnswerType
import com.muyeon.app.ui.quote.QuoteOption
import com.muyeon.app.ui.quote.QuoteQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-19 레슨 요청 이어쓰기 — 초안 읽고 쓰기 · 바뀐 설문에 맞는 답만 · 이어 쓸 위치 · 여는 길. */
class QuoteDraftRulesTest {

    private val qClass = QuoteQuestion("class", QuoteAnswerType.MULTI, "수업", listOf(QuoteOption("a", "A"), QuoteOption("b", "B")))
    private val qAge = QuoteQuestion("age", QuoteAnswerType.SINGLE, "나이", listOf(QuoteOption("20", "20대"), QuoteOption("30", "30대")))
    private val qRegion = QuoteQuestion("region", QuoteAnswerType.REGION, "지역")
    private val qDetail = QuoteQuestion("detail", QuoteAnswerType.TEXT, "추가", required = false)
    private val questions = listOf(qClass, qAge, qRegion, qDetail)

    @Test fun `초안 JSON 을 쓰고 다시 읽으면 같다`() {
        val d = LessonQuoteDraft(
            answers = mapOf(
                "class" to QuoteAnswer("class", selectedOptionIds = listOf("a", "b")),
                "region" to QuoteAnswer("region", region = "서울 강남구", regionCode = "11680"),
            ),
            step = "age", stepIndex = 1, categoryId = "ballet", requesterType = "GENERAL", direct = true, target = "42",
        )
        val json = d.toJson()
        assertEquals(1, json.getInt("step"))
        assertEquals(42, json.getJSONObject("target").getInt("teacherId"))
        val back = LessonQuoteDraft.parse("""{"draft":$json}""")!!
        assertEquals(d.answers, back.answers)
        assertEquals(1, back.stepIndex)
        assertEquals("ballet", back.categoryId)
        assertTrue(back.direct)
        assertEquals("42", back.target)
    }

    @Test fun `초안 없음 · 빈 답 · 숫자 step`() {
        assertNull(LessonQuoteDraft.parse("""{"draft":null}"""))
        assertNull(LessonQuoteDraft.parse("""{"draft":{"answers":{}}}"""))
        assertNull(LessonQuoteDraft.parse(""))
        val d = LessonQuoteDraft.parse("""{"answers":[{"questionId":"age","selectedOptionIds":["20"]}],"step":2,"target":7}""")!!
        assertNull(d.step)
        assertEquals(2, d.stepIndex)
        assertEquals("7", d.target)
    }

    @Test fun `설문이 바뀌면 맞는 답만 남긴다`() {
        val saved = mapOf(
            "class" to QuoteAnswer("class", selectedOptionIds = listOf("a", "zz")),
            "age" to QuoteAnswer("age", selectedOptionIds = listOf("old", "30", "20")),
            "gone" to QuoteAnswer("gone", text = "없어진 질문"),
            "region" to QuoteAnswer("region", region = "부산", regionCode = "26"),
            "detail" to QuoteAnswer("detail", selectedOptionIds = listOf("x")),
        )
        val v = QuoteDraftRules.validAnswers(saved, questions)
        assertEquals(listOf("a"), v["class"]!!.selectedOptionIds)
        assertEquals(listOf("30"), v["age"]!!.selectedOptionIds)
        assertEquals("부산", v["region"]!!.region)
        assertFalse(v.containsKey("gone"))
        assertFalse(v.containsKey("detail"))
    }

    @Test fun `지나간 날짜는 버리고 오늘부터는 남긴다`() {
        val qs = listOf(QuoteQuestion("whenDate", QuoteAnswerType.DATE, "날짜"))
        fun kept(date: String) = QuoteDraftRules.validAnswers(
            mapOf("whenDate" to QuoteAnswer("whenDate", dateText = date, dateValue = date)), qs, today = "2026-12-23",
        )["whenDate"]?.dateValue
        assertNull(kept("2026-12-22"))
        assertEquals("2026-12-23", kept("2026-12-23"))
        assertEquals("2027-01-15", kept("2027-01-15"))
    }

    @Test fun `이어 쓸 위치 - 저장 위치, 그 앞 빈 필수 질문이 먼저`() {
        val full = mapOf(
            "class" to QuoteAnswer("class", selectedOptionIds = listOf("a")),
            "age" to QuoteAnswer("age", selectedOptionIds = listOf("20")),
        )
        assertEquals(2, QuoteDraftRules.resumeIndex(questions, full, "region", null))
        assertEquals(1, QuoteDraftRules.resumeIndex(questions, full - "age", "region", null))
        assertEquals(3, QuoteDraftRules.resumeIndex(questions, full + ("region" to QuoteAnswer("region", region = "서울")), "nope", 3))
        assertEquals(2, QuoteDraftRules.resumeIndex(questions, full, "nope", null))
        assertEquals(0, QuoteDraftRules.resumeIndex(emptyList(), full, "x", 3))
    }

    @Test fun `여는 길 - 알림은 바로 이어 쓰기, 그냥 열면 묻기, 없으면 처음부터`() {
        val d = LessonQuoteDraft(mapOf("age" to QuoteAnswer("age", selectedOptionIds = listOf("20"))), "age", 1, "ballet", null, false, null)
        assertEquals(QuoteDraftGate.Resume(d), QuoteDraftGate.decide(d, fromPush = true))
        assertEquals(QuoteDraftGate.Ask(d), QuoteDraftGate.decide(d, fromPush = false, categoryId = "ballet"))
        assertEquals(QuoteDraftGate.None, QuoteDraftGate.decide(null, fromPush = true))
    }

    @Test fun `그냥 열면 같은 종류 · 같은 지정 강사일 때만 묻고, 미리 채운 마법사는 안 묻기`() {
        val a = mapOf("age" to QuoteAnswer("age", selectedOptionIds = listOf("20")))
        val open = LessonQuoteDraft(a, null, 1, "ballet", null, direct = false, target = null)
        val direct = LessonQuoteDraft(a, null, 1, "ballet", null, direct = true, target = "42")
        assertEquals(QuoteDraftGate.None, QuoteDraftGate.decide(open, false, categoryId = "jazz"))
        // 종류 없이(종류 고르기부터) 열면 초안이 있으면 묻는다
        assertEquals(QuoteDraftGate.Ask(open), QuoteDraftGate.decide(open, false, categoryId = ""))
        assertEquals(QuoteDraftGate.Ask(direct), QuoteDraftGate.decide(direct, false, categoryId = null))
        assertEquals(QuoteDraftGate.None, QuoteDraftGate.decide(open, false, categoryId = "ballet", targetTeacherId = "42"))
        assertEquals(QuoteDraftGate.Ask(direct), QuoteDraftGate.decide(direct, false, categoryId = "ballet", targetTeacherId = "42"))
        assertEquals(QuoteDraftGate.None, QuoteDraftGate.decide(direct, false, categoryId = "ballet", targetTeacherId = "7"))
        assertEquals(QuoteDraftGate.None, QuoteDraftGate.decide(open, false, categoryId = "ballet", prefilled = true))
        // 알림으로 들어오면 조건 없이 바로 이어 쓰기
        assertEquals(QuoteDraftGate.Resume(open), QuoteDraftGate.decide(open, true, categoryId = "jazz", prefilled = true))
    }
}
