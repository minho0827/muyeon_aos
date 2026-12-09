package com.muyeon.app.ui.quote.price

import com.muyeon.app.R
import com.muyeon.app.ui.chat.ChatQuoteContext
import com.muyeon.app.ui.chat.QuoteCardExtras
import com.muyeon.app.ui.chat.proposal.LessonTerms
import com.muyeon.app.ui.quote.QuoteResponseItem
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.owner.QuoteResponseDraft
import com.muyeon.app.ui.quote.price.components.QuoteCardTerms
import com.muyeon.app.ui.quote.price.components.QuoteTermLine
import com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput
import com.muyeon.app.ui.quote.respond.QuoteRespondApi
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-09 견적 금액 단위 · 홀비 · 금액 메모 · 금액 안내. */
class QuotePriceTest {

    // ── 금액 표시 ──
    @Test fun `priceText — 회당·월·전체는 총 · 금액 없으면 메모 · 둘 다 없으면 협의 가능`() {
        assertEquals("회당 40,000원", QuoteUi.priceText(40000, "PER_SESSION", null))
        assertEquals("회당 40,000원", QuoteUi.priceText(40000, null, null))
        assertEquals("월 200,000원", QuoteUi.priceText(200000, "PER_MONTH", "메모"))
        assertEquals("총 600,000원", QuoteUi.priceText(600000, "TOTAL", null))
        assertEquals("4회 15만 원", QuoteUi.priceText(null, null, "4회 15만 원"))
        assertEquals("협의 가능", QuoteUi.priceText(null, null, ""))
        assertEquals("총" to "600,000원", QuoteUi.priceParts(600000, "TOTAL"))
        assertNull(QuoteUi.priceParts(null, "TOTAL"))
    }

    @Test fun `채팅방 금액 요약도 전체는 총`() {
        val ctx = ChatQuoteContext.from(JSONObject("""{"quoteId":1,"responseId":2,"priceAmount":300000,"priceUnit":"TOTAL","hallFee":"SEPARATE"}"""))!!
        assertEquals("총 300,000원", ctx.priceText)
        assertEquals("SEPARATE", ctx.hallFee)
    }

    // ── 홀비 알약 ──
    @Test fun `홀비 알약 — 포함·별도만 · 필요 없음·null·모르는 값은 없음`() {
        assertEquals(R.string.quote_hall_fee_pill_included, HallFee.pillOf("INCLUDED"))
        assertEquals(R.string.quote_hall_fee_pill_separate, HallFee.pillOf("SEPARATE"))
        assertNull(HallFee.pillOf("NONE"))
        assertNull(HallFee.pillOf(null))
        assertNull(HallFee.pillOf("FREE"))
    }

    // ── 금액 안내 ──
    @Test fun `금액 안내 — null·실패면 null, 같으면 하나, 다르면 범위`() {
        assertNull(QuotePriceHint.parse("""{"hint":null}"""))
        assertNull(QuotePriceHint.parse("not json"))
        assertNull(QuotePriceHint.parse(null))
        assertNull(QuotePriceHint.parse("""{"hint":{"count":6,"low":0,"high":0,"median":0}}"""))

        val single: (String) -> String = { "${it}만 원" }
        val range: (String, String) -> String = { a, b -> "$a~${b}만 원" }
        val h = QuotePriceHint.parse("""{"hint":{"count":6,"low":40000,"high":50000,"median":45000}}""")!!
        assertEquals(6, h.count)
        assertEquals("4~5만 원", h.rangeText(single, range))
        val same = QuotePriceHint.parse("""{"hint":{"count":5,"low":40000,"high":40000,"median":40000}}""")!!
        assertEquals("4만 원", same.rangeText(single, range))
        assertEquals("4.5", QuotePriceHint.manwon(45000))
        assertEquals("10", QuotePriceHint.manwon(100000))
    }

    // ── 보내기 본문 ──
    @Test fun `보내기 본문 — 단위·메모·홀비를 담고 금액이 없으면 단위도 안 보낸다`() {
        val body = QuoteRespondApi.responseBody(
            QuotePriceInput(200000, PriceUnit.PER_MONTH, "  4회 등록 시 15만 원 ", HallFee.SEPARATE), 10000, "안녕하세요", "TEACHER",
            QuoteLessonTermsInput(60, null),
        )
        assertEquals(200000, body.getInt("priceAmount"))
        assertEquals("PER_MONTH", body.getString("priceUnit"))
        assertEquals("4회 등록 시 15만 원", body.getString("price"))
        assertEquals("SEPARATE", body.getString("hallFee"))
        assertEquals("DEPOSIT", body.getString("paymentMode"))
        assertEquals(60, body.getInt("durationMin"))

        val empty = QuoteRespondApi.responseBody(QuotePriceInput(null), null, "m", "NONE", null)
        assertFalse(empty.has("priceAmount"))
        assertFalse(empty.has("priceUnit"))
        assertFalse(empty.has("price"))
        assertFalse(empty.has("hallFee"))
        assertEquals("NONE", empty.getString("paymentMode"))

        val long = QuotePriceInput(null, memo = "가".repeat(60)).putInto(JSONObject())
        assertEquals(QuotePriceInput.MEMO_MAX, long.getString("price").length)
    }

    // ── 메모 · 고치기 ──
    @Test fun `서버가 넣은 금액 글자는 메모가 아니다`() {
        assertNull(QuotePriceMemo.of("회당 50,000원", 50000, "PER_SESSION"))
        assertNull(QuotePriceMemo.of("300,000원", 300000, "TOTAL"))
        assertNull(QuotePriceMemo.of("총 300,000원", 300000, "TOTAL"))
        assertEquals("4회 15만 원", QuotePriceMemo.of("4회 15만 원", 50000, "PER_SESSION"))
        assertEquals("협의", QuotePriceMemo.of("협의", null, null))
        assertNull(QuotePriceMemo.of(" ", null, null))
    }

    @Test fun `고치기 — 단위만 바꿔도 보내고 홀비를 풀면 null · 메모를 지우면 빈 글자`() {
        val sent = QuoteResponseDraft.of(50000, "PER_SESSION", "NONE", 0, "m", price = "4회 15만 원", hallFee = "INCLUDED")
        assertEquals("4회 15만 원", sent.priceMemo)
        assertEquals("INCLUDED", sent.hallFee)
        assertNull(sent.patchFrom(sent))

        val unit = sent.copy(priceUnit = "PER_MONTH").patchFrom(sent)!!
        assertEquals("PER_MONTH", unit.getString("priceUnit"))
        assertEquals(50000, unit.getInt("priceAmount"))

        val cleared = sent.copy(hallFee = null, priceMemo = null).patchFrom(sent)!!
        assertTrue(cleared.isNull("hallFee"))
        assertEquals("", cleared.getString("price"))
        assertFalse(cleared.has("priceAmount"))
    }

    // ── 회원 카드 · 채팅 카드 ──
    @Test fun `받은 견적 — 홀비·조건·예약금을 읽고 메모는 금액이 있을 때만 줄로`() {
        val r = QuoteResponseItem.from(JSONObject(
            """{"id":1,"priceAmount":40000,"priceUnit":"PER_SESSION","price":"4회 15만 원","hallFee":"INCLUDED",
               "paymentMode":"DEPOSIT","depositAmount":10000,"durationMin":60,"place":"강남 스튜디오"}""",
        ))
        assertEquals("INCLUDED", r.hallFee)
        assertEquals(10000, r.depositAmount)
        assertEquals("DEPOSIT", r.paymentMode)
        assertEquals(60, r.terms.durationMin)
        assertEquals("강남 스튜디오", r.terms.place)
        assertEquals("4회 15만 원", QuoteCardTerms.memoLine(r.priceAmount, r.priceMemo))
        assertNull(QuoteCardTerms.memoLine(null, "4회 15만 원"))
        assertNull(QuoteCardTerms.memoLine(40000, ""))
        assertNull(QuoteResponseItem.from(JSONObject("""{"id":2,"priceAmount":40000,"priceUnit":"PER_SESSION","price":"회당 40,000원"}""")).priceMemo)
    }

    @Test fun `예약금 줄 — DEPOSIT 이고 금액이 있을 때만`() {
        assertEquals(10000, QuoteCardTerms.depositLine("DEPOSIT", 10000))
        assertNull(QuoteCardTerms.depositLine("DEPOSIT", 0))
        assertNull(QuoteCardTerms.depositLine("DEPOSIT", null))
        assertNull(QuoteCardTerms.depositLine("NONE", 10000))
        assertNull(QuoteCardTerms.depositLine(null, 10000))
    }

    @Test fun `조건 줄 — 빈 값은 빼고, 긴 장소·10줄 글도 그대로 한 줄 값`() {
        val longPlace = "서울특별시 강남구 테헤란로 ".repeat(10)
        val tenLines = (1..12).joinToString("\n") { "줄 $it" }
        val lines = QuoteCardTerms.lines("수업" to "60분", "장소" to longPlace, "메모" to "", "예약금" to null, "글" to tenLines)
        assertEquals(listOf("수업", "장소", "글"), lines.map(QuoteTermLine::label))
        assertEquals(longPlace.trim(), lines[1].value)
        assertTrue(QuoteCardTerms.lines("메모" to " ").isEmpty())
    }

    @Test fun `채팅 견적 카드 — JSON 값 우선, 없으면 방 견적 값`() {
        val ctx = ChatQuoteContext(
            quoteId = 1, responseId = 2, quoteStatus = "OPEN", responseStatus = "SENT", isTeacher = false, matched = false,
            categoryId = "ballet", priceAmount = null, priceUnit = null, price = null, quoteCount = 1,
            lessonTerms = LessonTerms(durationMin = 90, place = "방 장소"), hallFee = "SEPARATE",
        )
        val fresh = QuoteCardExtras.from(JSONObject("""{"hallFee":"INCLUDED","durationMin":60,"place":"카드 장소"}"""), ctx)
        assertEquals(QuoteCardExtras("INCLUDED", 60, "카드 장소"), fresh)
        val cleared = QuoteCardExtras.from(JSONObject("""{"hallFee":null,"durationMin":null,"place":null}"""), ctx)
        assertEquals(QuoteCardExtras(null, null, null), cleared)
        val old = QuoteCardExtras.from(JSONObject("""{"name":"강사"}"""), ctx)
        assertEquals(QuoteCardExtras("SEPARATE", 90, "방 장소"), old)
        assertEquals(QuoteCardExtras(null, null, null), QuoteCardExtras.from(JSONObject("{}"), null))
    }
}
