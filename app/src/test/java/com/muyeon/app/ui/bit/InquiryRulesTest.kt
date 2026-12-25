package com.muyeon.app.ui.bit

import com.muyeon.app.ui.quote.QuoteAnswer
import com.muyeon.app.ui.quote.QuoteAnswerType
import com.muyeon.app.ui.quote.QuoteOption
import com.muyeon.app.ui.quote.QuoteQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** ★ 2026-12-25 문의 칩 · 맞춘 칩 규칙 — 웹 inquiryRules.test.js 와 같은 경우. */
class InquiryRulesTest {
    private fun h(id: String, text: String = "질문$id?") = BitHint(id, text, text, group = id)
    private val cost = h("ask.cost", "레슨비가 얼마예요?")
    private val start = h("ask.start", "언제부터 시작할 수 있나요?")
    private val many = InquiryPool((0 until 20).map { h("q$it") })

    @Test fun `없으면 later, 있으면 now 와 글(고른 순서 + 직접 쓴 글)`() {
        val none = InquiryRules.answers(InquiryChoice(free = "  "))
        assertEquals(listOf("later"), none["inquiry"]!!.selectedOptionIds)
        assertEquals("", none["inquiryText"]!!.text)
        val c = InquiryRules.toggle(InquiryRules.toggle(InquiryChoice(), cost), start).copy(free = "주차도 돼요?")
        val a = InquiryRules.answers(c)
        assertEquals(listOf("now"), a["inquiry"]!!.selectedOptionIds)
        assertEquals("레슨비가 얼마예요? 언제부터 시작할 수 있나요? 주차도 돼요?", a["inquiryText"]!!.text)
        assertEquals(listOf(start.id), InquiryRules.toggle(c, cost).chips.map { it.id })
    }

    @Test fun `500자를 넘는 칩은 고를 수 없고 직접 쓰는 칸은 남은 만큼만`() {
        val full = InquiryChoice(free = "가".repeat(InquiryRules.MAX_LEN - 5))
        assertTrue(InquiryRules.overflows(full, cost))
        assertEquals(full, InquiryRules.toggle(full, cost))
        val chips = listOf(InquiryPick(cost.id, cost.text))
        assertEquals(500, InquiryRules.compose(InquiryChoice(chips, "가".repeat(InquiryRules.freeRoom(chips)))).length)
    }

    @Test fun `고른 칩은 맨 앞 · 새로고침은 서버 순서로 다음 묶음 · 끝나면 처음부터`() {
        fun ids(chips: List<InquiryPick>, page: Int) = InquiryRules.page(many, chips, page).map { it.id }
        assertEquals((0 until 8).map { "q$it" }, ids(emptyList(), 0))
        assertEquals((8 until 16).map { "q$it" }, ids(emptyList(), 1))
        assertEquals(listOf("q16", "q17", "q18", "q19", "q0", "q1", "q2", "q3"), ids(emptyList(), 2))
        assertEquals(listOf("q10") + (0 until 7).map { "q$it" }, ids(listOf(InquiryPick("q10", "x")), 0))
        assertEquals(listOf(cost.text), InquiryRules.page(InquiryPool(), listOf(InquiryPick(cost.id, cost.text)), 0).map { it.label })
    }

    @Test fun `나중에 · 지금 두 선택지와 글 질문이 있을 때만 칩 화면`() {
        val q = QuoteQuestion("inquiry", QuoteAnswerType.SINGLE, "문의", listOf(QuoteOption("later", "a"), QuoteOption("now", "b")))
        val t = QuoteQuestion("inquiryText", QuoteAnswerType.TEXT, "글")
        assertTrue(InquiryRules.canUse(listOf(q, t)))
        assertFalse(InquiryRules.canUse(listOf(q)))
        assertFalse(InquiryRules.canUse(listOf(q.copy(options = q.options.take(1)), t)))
        assertFalse(InquiryRules.canUse(listOf(q.copy(type = QuoteAnswerType.MULTI), t)))
    }

    @Test fun `보내는 답 - 여러 개는 쉼표, 없는 답은 뺀다, 40s+ 는 이스케이프`() {
        val p = HintProfile.of(
            mapOf(
                "class" to QuoteAnswer("class", listOf("kid", "adult")), "age" to QuoteAnswer("age", listOf("40s+")),
                "gender" to QuoteAnswer("gender"), "region" to QuoteAnswer("region", region = "x"),
            ),
        )
        assertEquals("categoryId=ballet&class=adult%2Ckid&age=40s%2B", p.query("ballet"))
        assertEquals("categoryId=ballet", HintProfile.EMPTY.query("ballet"))
    }

    @Test fun `응답 읽기 - 새 칸과 예전 서버`() {
        val n = BitRefineJson.hints(
            """{"pageSize":8,"hints":[{"id":"a","label":"A","text":"A.","front":true,"related":["b"]},{"id":"x"}],
               "inquiry":{"pageSize":6,"hints":[{"id":"ask.1","group":"cost","label":"얼마?","text":"얼마예요?"}]}}""",
        )
        assertEquals(1, n.hints.size)
        assertTrue(n.hints[0].front)
        assertEquals(listOf("b"), n.hints[0].related)
        assertEquals(6, n.inquiry.pageSize)
        assertEquals("ask.1", n.inquiry.hints.single().id)
        val old = BitRefineJson.hints("""{"pageSize":8,"hints":[{"id":"a","label":"A","text":"A."}]}""")
        assertFalse(old.hints[0].front)
        assertTrue(old.inquiry.hints.isEmpty())
    }

    // MARK: - 추가 요청 칩

    private fun pool(key: String = "k", from: Int = 0) = BitHintPool(
        (from until from + 20).map { BitHint("h$it", "칩$it", "문장$it.", "g$it", front = it >= from + 17, related = if (it == 0) listOf("h14", "h15", "h16") else emptyList()) },
        key = key,
    )

    @Test fun `첫 묶음 앞 두 칸은 front · 새로고침은 고른 칩의 관련 칩 먼저`() {
        repeat(20) { seed ->
            val p = pool()
            val pk = BitHintPicker(Random(seed))
            assertTrue(BitHintDeck().filled(p, pk).shownIds.take(2).all { it in listOf("h17", "h18", "h19") })
            val d = BitHintDeck(selectedIds = listOf("h0"), shownIds = listOf("h1"), poolKey = "k").refreshed(p, pk)
            assertEquals(7, d.shownIds.size)
            assertTrue(d.shownIds.take(2).all { it in listOf("h14", "h15", "h16") })
        }
    }

    @Test fun `답을 바꿔 새 칩이 오면 새로 뽑고, 없어진 칩도 고른 것 · 글은 그대로`() {
        val pk = BitHintPicker(Random(1))
        val a = pool()
        val first = BitHintDeck().filled(a, pk)
        val chip = first.visible(a)[3]
        val (picked, text) = first.toggle(chip, "")
        assertEquals(picked.visible(a), picked.filled(a, pk).visible(a)) // 같은 풀(회전) = 그대로
        val b = pool("k2", from = 100)
        val d = picked.filled(b, pk).syncWithText(text, b)
        assertEquals(listOf(chip.id), d.hintIds)
        assertEquals(8, d.visible(b).size)
        assertTrue(d.shownIds.take(2).all { it in listOf("h117", "h118", "h119") })
    }

    @Test fun `보낼 칩 id - 문의 + 추가 요청, 고른 것 50 · 보여 준 것 300`() {
        val deck = BitHintDeck(selectedIds = (0 until 60).map { "h$it" }, shownLog = (0 until 400).map { "h$it" })
        val m = RequestHintIds.merge(listOf("ask.1"), listOf("ask.1", "ask.2"), deck)
        assertEquals(50, m.picked.size)
        assertEquals("ask.1", m.picked.first())
        assertEquals(300, m.shown.size)
        assertEquals(300, m.shown.toSet().size)
        assertTrue("ask.2" in m.shown)
        assertTrue(m.shown.containsAll(m.picked))
    }
}
