package com.muyeon.app.ui.quote

import com.muyeon.app.ui.bit.BitDetailRules
import com.muyeon.app.ui.bit.BitHint
import com.muyeon.app.ui.bit.BitHintDeck
import com.muyeon.app.ui.bit.BitHintPicker
import com.muyeon.app.ui.bit.BitHintPool
import com.muyeon.app.ui.bit.BitRefineOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * ★ 2026-12-15 POST /quotes 본문 — 긴 글(10줄 이상·긴 단어·500자)이 잘리지 않고 그대로,
 *   비트 refineId · hintIds · shownHintIds(최대 300), 위저드 VM 의 칸·링크 규칙.
 */
class QuoteCreateBodyBitTest {
    private val ballet = QuoteCategory.all.first { it.id == "ballet" }

    private fun body(answers: Map<String, QuoteAnswer>, refineId: Int? = null, hintIds: List<String> = emptyList(), shown: List<String> = emptyList()) =
        QuoteCreateBody.build(answers, "ballet", "", "ASK", "GENERAL", 12, emptyList(), refineId, hintIds, shown)

    private fun detailText(o: org.json.JSONObject): String {
        val arr = o.getJSONArray("answers")
        return (0 until arr.length()).map { arr.getJSONObject(it) }.first { it.getString("questionId") == "detail" }.getString("text")
    }

    @Test fun `긴 글 - 12줄·줄바꿈·긴 단어·500자 그대로`() {
        val lines = (1..12).joinToString("\n") { "· $it 번째 줄 " + "슈퍼울트라롱단어".repeat(4) }
        val text500 = (lines + "\n" + "가".repeat(500)).take(500)
        assertEquals(500, text500.length)
        val o = body(mapOf("detail" to QuoteAnswer("detail", text = text500)))
        assertEquals(text500, detailText(o))
        // 직렬화 → 다시 읽어도 같다(보낼 문자열에서 잘림 없음).
        assertEquals(text500, detailText(org.json.JSONObject(o.toString())))
        assertTrue(o.toString().contains("\\n"))
    }

    @Test fun `기존 키 유지 + 비트 값`() {
        val o = body(
            mapOf(
                "class" to QuoteAnswer("class", selectedOptionIds = listOf("adult")),
                "region" to QuoteAnswer("region", region = "서울 강남구", regionCode = "1168"),
                "detail" to QuoteAnswer("detail", text = "무릎"),
            ),
            refineId = 9, hintIds = listOf("ballet.pain.knee"), shown = (1..400).map { "h$it" },
        )
        assertEquals("ballet", o.getString("categoryId"))
        assertEquals("서울 강남구", o.getString("region"))
        assertEquals("1168", o.getString("regionCode"))
        assertEquals("ASK", o.getString("recruitCheck"))
        assertEquals("GENERAL", o.getString("requesterType"))
        assertEquals(12, o.getInt("questionSetId"))
        assertEquals(9, o.getInt("refineId"))
        assertEquals("ballet.pain.knee", o.getJSONArray("hintIds").getString(0))
        assertEquals(300, o.getJSONArray("shownHintIds").length())
    }

    @Test fun `비트 값이 없으면 키도 없다`() {
        val o = body(mapOf("detail" to QuoteAnswer("detail", text = "x")))
        assertFalse(o.has("refineId"))
        assertFalse(o.has("hintIds"))
        assertFalse(o.has("shownHintIds"))
    }

    @Test fun `refine 시작용 answers - 추가 작성 칸 제외`() {
        val arr = QuoteCreateBody.answers(
            mapOf("class" to QuoteAnswer("class", selectedOptionIds = listOf("adult")), "detail" to QuoteAnswer("detail", text = "x")),
            excludeQuestionId = "detail",
        )
        assertEquals(1, arr.length())
        assertEquals("class", arr.getJSONObject(0).getString("questionId"))
    }

    @Test fun `칩 선택 → 칸 글·hintIds 가 본문까지`() {
        val pool = BitHintPool((0 until 20).map { BitHint("h$it", "칩$it", "문장$it.", "g$it") })
        var deck = BitHintDeck().filled(pool, BitHintPicker(Random(3)))
        val chip = deck.visible(pool)[0]
        val (d2, text) = deck.toggle(chip, "무릎이 아파요")
        deck = d2
        val o = body(mapOf("detail" to QuoteAnswer("detail", text = text)), hintIds = deck.hintIds, shown = deck.shownHintIds)
        assertEquals("무릎이 아파요 ${chip.text}", detailText(o))
        assertEquals(chip.id, o.getJSONArray("hintIds").getString(0))
        assertEquals(8, o.getJSONArray("shownHintIds").length())
    }

    // MARK: - 위저드 VM(하드코딩 설문 — 서버 없이)

    private fun wizardOnDetail(): QuoteWizardViewModel {
        val vm = QuoteWizardViewModel(ballet)
        vm.editStep("detail")
        assertEquals("detail", vm.currentQuestion.id)
        return vm
    }

    @Test fun `위저드 - 채우기 뒤엔 고쳐도 refineId 유지, 다시 누르면 새로 시작`() {
        val vm = wizardOnDetail()
        vm.setText("무릎이 아파요")
        vm.applyBitOutcome(BitRefineOutcome.Fill("· 무릎 통증\n· 자세 교정", 9))
        assertEquals("· 무릎 통증\n· 자세 교정", vm.detailText)
        vm.setText(vm.detailText + " 주말만")
        assertEquals(9, vm.bitLink?.refineId)
        assertNull(BitDetailRules.resumeId(vm.bitLink))
        // 보낼 답에 고친 글이 그대로.
        assertEquals("· 무릎 통증\n· 자세 교정 주말만", vm.submitAnswers()["detail"]?.text)
    }

    @Test fun `위저드 - 나가기 뒤 고치면 refineId 버림, 안 고치면 이어가기`() {
        val vm = wizardOnDetail()
        vm.setText("원래 글")
        vm.applyBitOutcome(BitRefineOutcome.Keep(9))
        assertEquals("원래 글", vm.detailText)
        assertEquals(9, BitDetailRules.resumeId(vm.bitLink))
        vm.setText("원래 글 수정")
        assertNull(vm.bitLink)
    }

    @Test fun `위저드 - Disabled 면 버튼 숨김 · 칸은 500자 한도`() {
        val vm = wizardOnDetail()
        vm.onBitHome(true)
        vm.applyBitOutcome(BitRefineOutcome.Disabled)
        assertFalse(vm.bitEnabled)
        vm.setText("다".repeat(800))
        assertEquals(500, vm.detailText.length)
        assertTrue(vm.isBitTarget(vm.currentQuestion))
    }

    @Test fun `꺼짐 - home false 면 버튼 없음, 칩 대상은 그대로`() {
        val vm = wizardOnDetail()
        vm.onBitHome(false)
        assertFalse(vm.bitEnabled)
        vm.setText("무릎")
        assertFalse(BitDetailRules.showBitButton(vm.detailText, loggedIn = true, enabled = vm.bitEnabled))
        // 칩은 AI 와 무관 — detail(GENERAL) 이면 여전히 대상.
        assertTrue(vm.isBitTarget(vm.currentQuestion))
    }

    @Test fun `꺼짐 - 503 Disabled 뒤엔 늦게 온 home true 도 버튼을 켜지 못한다(이번 위저드 동안)`() {
        val vm = wizardOnDetail()
        vm.onBitHome(true)
        vm.setText("원래 글")
        vm.applyBitOutcome(BitRefineOutcome.Disabled)
        assertFalse(vm.bitEnabled)
        assertEquals("원래 글", vm.detailText)
        vm.onBitHome(true)
        assertFalse(vm.bitEnabled)
        vm.applyBitOutcome(BitRefineOutcome.Keep(null))
        assertFalse(vm.bitEnabled)
    }
}
