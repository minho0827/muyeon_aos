package com.muyeon.app.ui.bit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-15 RefineState → UiState / 줄 · JSON 파싱. */
class BitRefineReducerTest {
    private val opts = listOf(RefineOption("plie", "플리에"), RefineOption("turn", "턴아웃"))
    private val q1 = RefineQuestion("pain_motion", "어느 동작에서 아파요?", opts, allowOther = true, index = 1, max = 3)

    private fun asking(turns: List<RefineTurn> = emptyList(), current: RefineQuestion = q1) =
        RefineState(9, RefineStatus.ASKING, "think", turns, current, null, null)

    @Test fun `ASKING - 원래 글 + 열린 질문 카드`() {
        val ui = BitRefineReducer.reduce("무릎이 아파요", asking()) as BitRefineUiState.Asking
        assertEquals(BitRow.User(BitRefineReducer.KEY_ORIGINAL, "무릎이 아파요"), ui.rows.first())
        val card = ui.rows.last() as BitRow.Choice
        assertTrue(card.open)
        assertFalse(ui.sending)
    }

    @Test fun `보내는 중 - 고른 칩 잠금 + 내 말풍선 + •••`() {
        val ui = BitRefineReducer.reduce("글", asking()) as BitRefineUiState.Asking
        val s = BitRefineReducer.sending(ui, listOf("plie"), null)
        assertTrue(s.sending)
        assertTrue(s.rows.last() is BitRow.Typing)
        assertEquals("플리에", s.rows.filterIsInstance<BitRow.User>().last().text)
        assertTrue("보내는 중 돋보기가 ••• 위", s.rows[s.rows.size - 2].let { it is BitRow.Pose && it.pose == BitPose.EXPLORE })
        val card = s.rows.filterIsInstance<BitRow.Choice>().single()
        assertFalse(card.open)
        assertEquals(listOf("plie"), card.selectedIds)
    }

    @Test fun `다음 질문 - 지난 턴은 잠긴 카드 + 답 말풍선, 새 질문 열림`() {
        val t = RefineTurn("pain_motion", "어느 동작에서 아파요?", opts, true, RefineAnswer(listOf("plie"), "점프도"))
        val q2 = RefineQuestion("goal", "목표는?", listOf(RefineOption("pose", "자세")), false, 2, 3)
        val ui = BitRefineReducer.reduce("글", asking(listOf(t), q2)) as BitRefineUiState.Asking
        val cards = ui.rows.filterIsInstance<BitRow.Choice>()
        assertEquals(2, cards.size)
        assertFalse(cards[0].open)
        assertTrue(cards[1].open)
        assertEquals("플리에 · 점프도", ui.rows.filterIsInstance<BitRow.User>()[1].text)
    }

    @Test fun `DONE - 정리 글·안전 안내 말풍선, FAILED·이상한 조합은 Error`() {
        val long = (1..12).joinToString("\n") { "· 줄 $it " + "아주긴단어".repeat(10) }
        val done = BitRefineReducer.reduce("글", RefineState(9, RefineStatus.DONE, null, emptyList(), null, long, "진료 먼저")) as BitRefineUiState.Done
        assertEquals(long, done.resultText) // 12줄·긴 단어 그대로
        assertEquals(listOf(long, "진료 먼저"), done.rows.filterIsInstance<BitRow.Bit>().map { it.text })
        assertTrue(BitRefineReducer.reduce("글", RefineState(9, RefineStatus.FAILED, null, emptyList(), null, null, null)) is BitRefineUiState.Error)
        assertTrue(BitRefineReducer.reduce("글", RefineState(9, RefineStatus.ASKING, null, emptyList(), null, null, null)) is BitRefineUiState.Error)
        assertTrue(BitRefineReducer.reduce("글", RefineState(9, RefineStatus.DONE, null, emptyList(), null, " ", null)) is BitRefineUiState.Error)
    }

    @Test fun `JSON - RefineState·hints(weight·group·pageSize)·home·compose`() {
        val raw = """{"refineId":9,"status":"ASKING","mood":"think","turns":[{"questionKey":"a","title":"A?","options":[{"id":"x","label":"X"}],"allowOther":false,"answer":{"optionIds":["x"],"otherText":null}}],
            "current":{"questionKey":"b","title":"B?","options":[{"id":"y","label":"Y"}],"allowOther":true,"index":2,"max":3},"result":null,"safetyNote":null}"""
        val s = BitRefineJson.state(raw)!!
        assertEquals(9, s.refineId)
        assertEquals(RefineStatus.ASKING, s.status)
        assertEquals(listOf("x"), s.turns.single().answer!!.optionIds)
        assertEquals(null, s.turns.single().answer!!.otherText)
        assertEquals(2, s.current!!.index)
        assertTrue(s.current!!.allowOther)

        val pool = BitRefineJson.hints("""{"version":"2026-12-15","pageSize":8,"hints":[{"id":"ballet.pain.knee","group":"pain","label":"무릎이 아파요","text":"무릎이 아파요.","weight":2.5},{"id":"c","label":"L","text":"T"}]}""")
        assertEquals(8, pool.pageSize)
        assertEquals(2.5, pool.hints[0].weight, 0.0)
        assertEquals("pain", pool.hints[0].group)
        assertEquals(1.0, pool.hints[1].weight, 0.0)
        assertEquals(BitHintPool.EMPTY, BitRefineJson.hints("not json"))

        assertTrue(BitRefineJson.homeEnabled("""{"enabled":true,"name":"비트"}"""))
        assertFalse(BitRefineJson.homeEnabled("""{"enabled":false}"""))
        assertFalse(BitRefineJson.homeEnabled("""{}"""))
        assertEquals("원래\n\n· 동작: 플리에", BitRefineJson.composedText("""{"refineId":9,"text":"원래\n\n· 동작: 플리에"}"""))
    }

    @Test fun `시작 요청 본문 - 카테고리 키 문자열 그대로, direct·answers`() {
        val o = RefineStartRequest("u-1", "ballet", 12, "77", true, "GENERAL", "detail", """[{"questionId":"class","optionIds":["adult"]}]""", "무릎").toJson()
        assertEquals("ballet", o.getString("categoryId"))
        assertEquals(12, o.getInt("questionSetId"))
        assertEquals(77, o.getInt("targetTeacherId"))
        assertTrue(o.getBoolean("direct"))
        assertEquals("class", o.getJSONArray("answers").getJSONObject(0).getString("questionId"))
        val none = RefineStartRequest("u", "ballet", null, null, false, "GENERAL", "detail", "[]", "x").toJson()
        assertTrue(none.isNull("questionSetId"))
        assertTrue(none.isNull("targetTeacherId"))
    }

    private fun poseBefore(rows: List<BitRow>, pose: BitPose, next: (BitRow) -> Boolean): Boolean {
        val at = rows.indexOfFirst { it is BitRow.Pose && it.pose == pose }
        return at >= 0 && at + 1 < rows.size && next(rows[at + 1])
    }

    @Test fun `상황 그림 - 받는 중은 돋보기가 ••• 위`() {
        val rows = BitRefineReducer.loading("글").rows
        assertTrue(poseBefore(rows, BitPose.EXPLORE) { it is BitRow.Typing })
    }

    @Test fun `상황 그림 - 첫 질문(index 1)만 손 흔들기, 둘째 질문엔 없음`() {
        val first = BitRefineReducer.reduce("글", asking()) as BitRefineUiState.Asking
        assertTrue(poseBefore(first.rows, BitPose.HELLO) { it is BitRow.Choice && it.open })
        val q2 = RefineQuestion("goal", "이번 레슨 목표는요?", opts, allowOther = false, index = 2, max = 3)
        val second = BitRefineReducer.reduce("글", asking(listOf(RefineTurn("pain_motion", q1.title, opts, true, RefineAnswer(listOf("plie"), null))), q2)) as BitRefineUiState.Asking
        assertTrue(second.rows.none { it is BitRow.Pose })
    }

    @Test fun `상황 그림 - 정리 끝은 별이 정리 글 위, 실패 줄로 넘길 땐 그림 빠짐`() {
        val done = BitRefineReducer.reduce("글", RefineState(9, RefineStatus.DONE, null, emptyList(), null, "정리", null)) as BitRefineUiState.Done
        assertTrue(poseBefore(done.rows, BitPose.CELEBRATE) { it is BitRow.Bit && it.text == "정리" })
        assertTrue(BitRefineReducer.rowsOf(BitRefineReducer.loading("글")).none { it is BitRow.Pose })
    }
}
