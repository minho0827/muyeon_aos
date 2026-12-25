package com.muyeon.app.ui.quote.ai

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.domain.model.points.PointShortage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-20 견적 메시지 AI로 쓰기 — 응답 읽기 · 상태 흐름 · 남은 번 · 오류(웹 quoteAi.test.js 와 같은 규칙). */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteAiStateTest {

    private val infoJson = """{"enabled":true,"cost":200,
        "profile":[{"key":"career","label":"경력 8년"},{"key":"style","label":"바른 자세부터"},{"key":"","label":"x"}],
        "request":{"genre":"발레","region":"서울 강북구","lines":[{"label":"대상","value":"초등"},{"label":"빈","value":""}],"texts":["자세 교정"," "]},
        "bundle":null}"""

    // ───── 읽기 ─────

    @Test fun `시트 정보 읽기`() {
        val i = QuoteAi.readInfo(infoJson)
        assertTrue(i.enabled)
        assertEquals(200L, i.cost)
        assertEquals(listOf("career", "style"), i.profile.map { it.key })
        assertEquals(listOf("대상 · 초등"), i.request!!.lines.map { it.text })
        assertEquals(listOf("자세 교정"), i.request!!.texts)
        assertNull(i.bundle)
    }

    @Test fun `꺼짐 · 모르는 모양은 꺼짐`() {
        assertFalse(QuoteAi.readInfo("""{"enabled":false,"cost":200}""").enabled)
        assertFalse(QuoteAi.readInfo("not json").enabled)
        assertFalse(QuoteAi.readInfo(null).enabled)
    }

    @Test fun `글 없는 묶음은 다시 열지 않음 · 글 있는 묶음은 다시 열기`() {
        assertNull(QuoteAi.readInfo("""{"enabled":true,"cost":200,"bundle":{"bundleId":3,"left":1,"tone":"SHORT","runId":null,"text":null}}""").bundle)
        val b = QuoteAi.readInfo("""{"enabled":true,"cost":200,"bundle":{"bundleId":3,"left":1,"tone":"SHORT","runId":9,"text":"글"}}""").bundle!!
        assertEquals(QuoteAiBundle(3, 1, QuoteAiTone.SHORT, 9, "글"), b)
    }

    @Test fun `버튼 문구 종류`() {
        assertEquals(QuoteAi.ChipLabel.Make(200), QuoteAi.chipLabel(200, null))
        assertEquals(QuoteAi.ChipLabel.MakeFree, QuoteAi.chipLabel(0, null))
        assertEquals(QuoteAi.ChipLabel.Reopen(1), QuoteAi.chipLabel(200, QuoteAiBundle(1, 1, QuoteAiTone.POLITE, 2, "t")))
    }

    @Test fun `미리 막기 · 넣기 · aiRunId 규칙`() {
        assertEquals(PointShortage("AI_QUOTE", 200, 50, 150, emptyList()), QuoteAi.precheckShortage(200, 50, null))
        assertNull(QuoteAi.precheckShortage(200, 200, null))
        assertNull(QuoteAi.precheckShortage(200, null, null))
        assertNull("열린 묶음은 추가 포인트 없음", QuoteAi.precheckShortage(200, 0, QuoteAiBundle(1, 1, QuoteAiTone.POLITE, 1, "t")))
        assertTrue(QuoteAi.needsReplaceConfirm("내 글", "AI 글"))
        assertFalse(QuoteAi.needsReplaceConfirm("  ", "AI 글"))
        assertFalse(QuoteAi.needsReplaceConfirm("AI 글", "AI 글"))
        assertNull(QuoteAi.bundleAfterPut(QuoteAiBundle(1, 0, QuoteAiTone.POLITE, 1, "t")))
        assertEquals(5, QuoteAi.aiRunIdFor(5, "글"))
        assertNull(QuoteAi.aiRunIdFor(5, " "))
        assertNull(QuoteAi.aiRunIdFor(null, "글"))
    }

    @Test fun `오류 나누기`() {
        fun err(status: Int, code: String, msg: String = "m") = ApiMessageError(msg, status, code)
        assertEquals(QuoteAiError.Failed("AI 생성 실패 · 포인트 미차감"), QuoteAi.errorOf(err(503, "AI_FAILED", "AI 생성 실패 · 포인트 미차감")))
        assertEquals(QuoteAiError.NoLeft("m"), QuoteAi.errorOf(err(400, "AI_QUOTE_NO_LEFT")))
        assertEquals(QuoteAiError.Busy, QuoteAi.errorOf(err(409, "AI_QUOTE_BUSY")))
        assertEquals(QuoteAiError.Disabled, QuoteAi.errorOf(err(403, "QUOTE_AI_DISABLED")))
        assertTrue(QuoteAi.errorOf(err(403, "PROFILE_REQUIRED")) is QuoteAiError.Profile)
        val s = QuoteAi.errorOf(ApiMessageError("부족", 402, "POINT_INSUFFICIENT", shortage = PointShortage(null, 200, 50, 150, emptyList())))
        assertEquals("기능 코드 없으면 AI_QUOTE", "AI_QUOTE", (s as QuoteAiError.Shortage).shortage.feature)
        assertTrue(QuoteAi.errorOf(RuntimeException("x")) is QuoteAiError.Other)
    }

    // ───── 상태 흐름 ─────

    private class Fake(var info: QuoteAiInfo) : QuoteAiSource {
        var balance = 1000L
        var left: Int? = null
        var fail: Throwable? = null
        val makes = mutableListOf<Triple<QuoteAiTone, List<String>, Int?>>()
        val inserted = mutableListOf<Int>()
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun info(quoteId: Int) = Result.success(info)
        override suspend fun make(quoteId: Int, tone: QuoteAiTone, exclude: List<String>, bundleId: Int?): Result<QuoteAiResult?> {
            makes += Triple(tone, exclude, bundleId)
            gate?.await()
            fail?.let { return Result.failure(it) }
            // 서버 규칙 — 성공했을 때만 차감(새 묶음만), 다시 만들기는 남은 번만 줄인다.
            if (bundleId == null) { balance -= 200; left = 1 } else left = (left ?: 0) - 1
            return Result.success(QuoteAiResult(31, 900 + makes.size, "글 ${makes.size}", left!!, balance))
        }
        override suspend fun inserted(quoteId: Int, runId: Int): Result<Unit> { inserted += runId; return Result.success(Unit) }
    }

    private fun TestScope.setup(info: QuoteAiInfo = QuoteAi.readInfo(infoJson)): Triple<QuoteAiState, Fake, MutableList<QuoteAiEffect>> {
        val fake = Fake(info)
        val st = QuoteAiState(101, fake, backgroundScope)
        val effects = mutableListOf<QuoteAiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { st.effects.collect { effects += it } }
        st.load()
        testScheduler.advanceUntilIdle()
        return Triple(st, fake, effects)
    }

    @Test fun `만들기 → 결과 → 넣기 · 한 번 더 만들기 0번이면 묶음 닫힘`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, effects) = setup()
        st.open(1000)
        assertEquals(QuoteAiView.PICK, st.state.value.view)
        st.setTone(QuoteAiTone.FRIENDLY)
        st.toggleProfile("style")
        st.make(); advanceUntilIdle()
        assertEquals(Triple(QuoteAiTone.FRIENDLY, listOf("style"), null as Int?), fake.makes.single())
        assertEquals(QuoteAiView.RESULT, st.state.value.view)
        assertEquals(1, st.state.value.bundle!!.left)
        assertTrue(effects.contains(QuoteAiEffect.Balance(800)))
        // 다시 만들기 — 같은 묶음, 포인트 그대로, 남은 0번
        st.remake(); advanceUntilIdle()
        assertEquals(31, fake.makes[1].third)
        assertEquals(800L, fake.balance)
        assertEquals(0, st.state.value.bundle!!.left)
        // 0번이면 더 누를 수 없다
        st.remake(); advanceUntilIdle()
        assertEquals(2, fake.makes.size)
        // 빈 메시지에 넣기 → 바로 채움 · 기록 · 묶음 닫힘(다음은 새로 만들기)
        st.put("")
        val fill = effects.filterIsInstance<QuoteAiEffect.Fill>().single()
        assertEquals(QuoteAiEffect.Fill("글 2", 902), fill)
        assertEquals(listOf(902), fake.inserted)
        assertNull(st.state.value.bundle)
        assertEquals(QuoteAiView.CLOSED, st.state.value.view)
    }

    @Test fun `넣기 — 다른 글이 있으면 바꾸기 확인부터 · 남은 번 있으면 다시 열기`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, effects) = setup()
        st.open(1000); st.make(); advanceUntilIdle()
        st.put("내가 쓴 글")
        assertTrue(st.state.value.replaceAsk)
        assertTrue(effects.none { it is QuoteAiEffect.Fill })
        st.cancelReplace()
        assertFalse(st.state.value.replaceAsk)
        st.put("내가 쓴 글"); st.fill()
        assertEquals(1, effects.filterIsInstance<QuoteAiEffect.Fill>().size)
        assertEquals(1, st.state.value.bundle!!.left)
        // 다시 열기 — 추가 포인트 없음(서버 부르지 않음), 잔액이 0이어도 부족 팝업 없음
        st.open(0)
        assertEquals(QuoteAiView.RESULT, st.state.value.view)
        assertEquals(1, fake.makes.size)
        assertTrue(effects.none { it is QuoteAiEffect.Shortage })
    }

    @Test fun `말투마다 글이 따로 — 탭을 옮기면 그 글, 넣기도 그 글`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, effects) = setup()
        st.open(1000); st.make(); advanceUntilIdle()
        st.setTone(QuoteAiTone.FRIENDLY)
        assertNull("아직 안 만든 말투", st.state.value.draft)
        st.put(""); assertTrue("빈 탭은 넣을 글이 없다", effects.none { it is QuoteAiEffect.Fill })
        st.remake(); advanceUntilIdle()
        assertEquals("글 2", st.state.value.draft!!.text)
        st.setTone(QuoteAiTone.POLITE); assertEquals("글 1", st.state.value.draft!!.text)
        st.setTone(QuoteAiTone.SHORT); assertNull(st.state.value.draft)
        st.setTone(QuoteAiTone.POLITE)
        // 닫았다 열어도 두 글 모두 그대로
        st.close(); st.open(0)
        assertEquals("글 1", st.state.value.draft!!.text)
        st.put("내 글"); assertTrue(st.state.value.replaceAsk); st.fill()
        assertEquals(QuoteAiEffect.Fill("글 1", 901), effects.filterIsInstance<QuoteAiEffect.Fill>().single())
        assertEquals(listOf(901), fake.inserted)
        assertTrue("다 쓰고 넣으면 비운다", st.state.value.drafts.isEmpty())
    }

    @Test fun `같은 말투로 다시 만들면 새 글 · 실패하면 만든 글은 그대로`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, _) = setup()
        st.open(1000); st.make(); advanceUntilIdle()
        fake.fail = ApiMessageError("실패", 503, "AI_FAILED")
        st.setTone(QuoteAiTone.SHORT); st.remake(); advanceUntilIdle()
        assertNull(st.state.value.draft)
        st.setTone(QuoteAiTone.POLITE); assertEquals("글 1", st.state.value.draft!!.text)
        fake.fail = null; st.remake(); advanceUntilIdle()
        assertEquals("글 3", st.state.value.draft!!.text)
        assertEquals(1, st.state.value.drafts.size)
    }

    @Test fun `AI 실패 — 처음이면 닫고 알림 · 다시 만들기면 결과 그대로 · 남은 번 그대로`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, effects) = setup()
        fake.fail = ApiMessageError("AI 생성 실패 · 포인트 미차감", 503, "AI_FAILED")
        st.open(1000); st.make(); advanceUntilIdle()
        assertEquals(QuoteAiView.CLOSED, st.state.value.view)
        assertNull("실패면 묶음 없음", st.state.value.bundle)
        assertEquals(QuoteAiEffect.Failed("AI 생성 실패 · 포인트 미차감", false), effects.last())
        assertEquals(1000L, fake.balance)
        // 성공 뒤 다시 만들기 실패
        fake.fail = null
        st.open(1000); st.make(); advanceUntilIdle()
        fake.fail = ApiMessageError("AI 생성 실패 · 횟수 미차감", 503, "AI_FAILED")
        st.remake(); advanceUntilIdle()
        assertEquals(QuoteAiView.RESULT, st.state.value.view)
        assertEquals(1, st.state.value.bundle!!.left)
        assertEquals(QuoteAiEffect.Failed("AI 생성 실패 · 횟수 미차감", true), effects.last())
    }

    @Test fun `부족 · 다 씀 · 바쁨 · 꺼짐 · 프로필`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, effects) = setup()
        // 미리 막기 — 서버 부르지 않고 팝업
        st.open(50)
        assertEquals(QuoteAiView.CLOSED, st.state.value.view)
        assertEquals(PointShortage("AI_QUOTE", 200, 50, 150, emptyList()), (effects.last() as QuoteAiEffect.Shortage).shortage)
        assertTrue(fake.makes.isEmpty())
        // 서버 402
        fake.fail = ApiMessageError("부족", 402, "POINT_INSUFFICIENT", shortage = PointShortage("AI_QUOTE", 200, 10, 190, emptyList()))
        st.open(null); st.make(); advanceUntilIdle()
        assertEquals(QuoteAiView.CLOSED, st.state.value.view)
        assertEquals(10L, (effects.last() as QuoteAiEffect.Shortage).shortage.balance)
        // 바쁨 — 그대로(고르기 화면)
        fake.fail = ApiMessageError("만드는 중", 409, "AI_QUOTE_BUSY")
        st.open(null); st.make(); advanceUntilIdle()
        assertEquals(QuoteAiView.PICK, st.state.value.view)
        // 프로필 막힘
        val profile = ApiMessageError("프로필", 403, "PROFILE_REQUIRED")
        fake.fail = profile
        st.make(); advanceUntilIdle()
        assertEquals(QuoteAiEffect.Profile(profile), effects.last())
        // 다 씀 — 묶음 비움
        fake.fail = null
        st.open(null); st.make(); advanceUntilIdle()
        fake.fail = ApiMessageError("다시 만들기 횟수 모두 사용 · 새로 만들기 200P", 400, "AI_QUOTE_NO_LEFT")
        st.remake(); advanceUntilIdle()
        assertNull(st.state.value.bundle)
        assertEquals(QuoteAiEffect.Toast("다시 만들기 횟수 모두 사용 · 새로 만들기 200P"), effects.last())
        // 꺼짐 — 버튼 숨김
        fake.fail = ApiMessageError("준비 중", 403, "QUOTE_AI_DISABLED")
        st.open(null); st.make(); advanceUntilIdle()
        assertFalse(st.state.value.enabled)
        assertEquals(QuoteAiLoad.Off, st.state.value.load)
    }

    @Test fun `만드는 중에는 닫히지 않고 두 번 부르지 않음`() = runTest(UnconfinedTestDispatcher()) {
        val (st, fake, _) = setup()
        fake.gate = CompletableDeferred()
        st.open(1000); st.make()
        assertEquals(QuoteAiView.LOADING, st.state.value.view)
        assertFalse(st.state.value.again)
        st.close(); st.make()
        assertEquals(QuoteAiView.LOADING, st.state.value.view)
        assertEquals(1, fake.makes.size)
        fake.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(QuoteAiView.RESULT, st.state.value.view)
    }

    @Test fun `꺼진 시트는 열리지 않음`() = runTest(UnconfinedTestDispatcher()) {
        val (st, _, _) = setup(QuoteAiInfo.OFF)
        assertEquals(QuoteAiLoad.Off, st.state.value.load)
        st.open(1000)
        assertEquals(QuoteAiView.CLOSED, st.state.value.view)
    }
}
