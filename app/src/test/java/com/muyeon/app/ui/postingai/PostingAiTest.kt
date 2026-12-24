package com.muyeon.app.ui.postingai

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-24 공고 AI 쓰기 — 칩 넘기기 · 응답 읽기 · 오류 · 작성 흐름. */
@OptIn(ExperimentalCoroutinesApi::class)
class PostingAiTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun group(n: Int, key: String = "a", base: Int = 1) = PostingChipGroup(key, key, (base until base + n).map { PostingChip(it, "칩$it") })

    @Test fun `칩 넘기기 — 한 바퀴에 모든 칩이 꼭 한 번, 고른 칩은 앞에 남는다`() {
        val g = group(20)
        var p = ChipPager().next(g, emptySet())
        val seen = p.shown.getValue("a").toMutableList()
        repeat(3) { p = p.next(g, emptySet()); seen += p.shown.getValue("a") }
        assertEquals((1..20).toList(), seen)
        assertEquals("다 보면 처음부터", (1..6).toList(), p.next(g, emptySet()).shown.getValue("a"))
        val q = ChipPager().next(g, emptySet()).next(g, setOf(3))
        assertEquals(listOf(3, 7, 8, 9, 10, 11, 12), q.shown.getValue("a"))
        assertEquals("고른 칩만 있는 묶음", listOf(1, 2), ChipPager().next(group(2), setOf(1, 2)).shown.getValue("a"))
    }

    @Test fun `응답 읽기 · 직접 추가 규칙`() {
        val i = PostingAi.readInfo("""{"enabled":true,"cost":500,"groups":[{"key":"k","title":"묶음","chips":[{"id":1,"label":"가"},{"id":0,"label":"x"}]},{"key":"e","title":"빈","chips":[]}],"bundle":{"left":1,"tone":"SHORT","runId":3,"title":"제목","text":"글"}}""")
        assertEquals(1, i.groups.size); assertEquals(1, i.groups[0].chips.size); assertEquals(3, i.bundle!!.runId)
        assertFalse(PostingAi.readInfo("x").enabled)
        assertEquals(listOf("a b"), PostingAi.addCustom(emptyList(), " a  b "))
        assertEquals(20, PostingAi.addCustom(emptyList(), "가".repeat(40)).single().length)
        val five = (1..5).map { "$it" }
        assertEquals(five, PostingAi.addCustom(five, "6"))
        assertEquals(listOf("a"), PostingAi.addCustom(listOf("a"), "a"))
    }

    @Test fun `이미지로 완성 카드 — 금액이 있으면 늘 보이고 없으면 1회 무료`() {
        fun read(s: String) = com.muyeon.app.ui.common.AiAutofillInfo.read(org.json.JSONObject(s))
        assertTrue(read("""{"enabled":true,"used":true,"cost":300}""").visible)
        assertFalse(read("""{"enabled":true,"used":true}""").visible)
        assertTrue(read("""{"enabled":true,"used":false}""").visible)
        assertFalse(read("""{"enabled":false,"used":false,"cost":300}""").visible)
    }

    @Test fun `오류 나누기 — 게이트웨이 끊김은 다시 확인`() {
        fun of(s: Int, c: String?) = PostingAi.errorOf(ApiMessageError("m", s, c), "AI_JOB_POSTING")
        assertEquals(PostingAiError.Failed("m"), of(503, "AI_FAILED"))
        assertEquals(PostingAiError.Disabled, of(403, "POSTING_AI_DISABLED"))
        assertEquals(PostingAiError.Busy("m"), of(409, "POSTING_AI_BUSY"))
        assertEquals(PostingAiError.Unknown, of(504, null))
        assertEquals(PostingAiError.Unknown, PostingAi.errorOf(RuntimeException(), "x"))
    }

    private class Fake : PostingAiSource {
        val infos = mutableListOf<PostingAiContext>()
        val makes = mutableListOf<PostingAiMakeRequest>()
        val inserted = mutableListOf<Int>()
        var bundle: PostingAiBundle? = null
        var fail: Throwable? = null
        var infoFail = false
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun info(kind: PostingAiKind, context: PostingAiContext, clientKey: String): Result<PostingAiInfo> {
            infos += context
            return if (infoFail) Result.failure(RuntimeException()) else Result.success(PostingAiInfo(true, 500, listOf(PostingChipGroup("a", "a", (1..40).map { PostingChip(it, "$it") })), bundle))
        }
        override suspend fun make(kind: PostingAiKind, request: PostingAiMakeRequest): Result<PostingAiResult?> {
            makes += request; gate?.await()
            fail?.let { return Result.failure(it) }
            return Result.success(PostingAiResult(PostingAiBundle(2 - makes.size, request.tone, 900 + makes.size, "제목", "글${makes.size}"), 500))
        }
        override suspend fun inserted(runId: Int): Result<Unit> { inserted += runId; return Result.success(Unit) }
    }

    /** 잔액은 모름(네트워크 없음) — 쓰는 두 가지만 답한다. */
    private val points = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PointsRepository::class.java)) { _, m, _ ->
        if (m.name == "me") com.muyeon.domain.common.ApiResult.Error(java.io.IOException()) else emptyFlow<Any>()
    } as PointsRepository

    private fun TestScope.vm(f: Fake, fx: MutableList<PostingAiEffect> = mutableListOf()) = PostingAiViewModel(PostingAiKind.JOB, SavedStateHandle(), f, points).also { v ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { v.effects.collect { fx += it } }
    }
    private val ctx = PostingAiContext("발레", listOf("ADULT"), listOf(PostingFact("장르", "발레")))

    @Test fun `장르 · 대상이 바뀔 때만 칩을 다시 받는다`() = runTest(UnconfinedTestDispatcher()) {
        val f = Fake(); val v = vm(f)
        v.contextChanged(ctx); v.contextChanged(ctx.copy(note = "글")); v.contextChanged(ctx.copy(facts = emptyList()))
        assertEquals(1, f.infos.size)
        v.contextChanged(ctx.copy(genre = "현대무용"))
        assertEquals(2, f.infos.size)
    }

    @Test fun `만들기 → 넣기 → 다시 만들기 1번 → 0번이면 닫힘`() = runTest(UnconfinedTestDispatcher()) {
        val f = Fake(); val fx = mutableListOf<PostingAiEffect>(); val v = vm(f, fx)
        v.contextChanged(ctx); v.open(); v.toggle(3); v.addCustom("직접")
        v.make(); advanceUntilIdle()
        assertEquals(PostingAiView.RESULT, v.state.value.view)
        assertEquals(listOf(3), f.makes[0].chipIds); assertEquals(listOf("직접"), f.makes[0].custom)
        assertEquals("본 칩 기록", (1..6).toList(), f.makes[0].shownIds)
        v.put("내가 쓴 글"); assertTrue(v.state.value.replaceAsk)
        v.fill()
        assertEquals(901, v.runId); assertEquals(listOf(901), f.inserted)
        assertTrue(fx.last() is PostingAiEffect.Fill)
        v.open(); assertEquals(PostingAiView.RESULT, v.state.value.view)
        v.startPick(); v.make(); advanceUntilIdle()
        assertEquals(f.makes[0].clientKey, f.makes[1].clientKey)
        v.put("글2"); assertFalse(v.state.value.replaceAsk)
        assertNull(v.state.value.bundle); assertEquals(902, v.runId)
    }

    @Test fun `두 번 눌러도 한 번만 · 만드는 중에는 닫히지 않는다 · 실패는 고르기로`() = runTest(UnconfinedTestDispatcher()) {
        val f = Fake().apply { gate = CompletableDeferred(); fail = ApiMessageError("미차감", 503, "AI_FAILED") }
        val fx = mutableListOf<PostingAiEffect>(); val v = vm(f, fx)
        v.contextChanged(ctx); v.open(); v.make(); v.make(); v.close()
        assertEquals(1, f.makes.size); assertEquals(PostingAiView.LOADING, v.state.value.view)
        f.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(PostingAiView.PICK, v.state.value.view)
        assertEquals(PostingAiEffect.Failed("미차감", false), fx.last())
    }

    @Test fun `시간 초과 뒤 서버에 결과가 있으면 그대로 보여 준다`() = runTest(UnconfinedTestDispatcher()) {
        val f = Fake().apply { fail = java.net.SocketTimeoutException() }
        val v = vm(f)
        v.contextChanged(ctx); v.open()
        f.bundle = PostingAiBundle(1, com.muyeon.app.ui.quote.ai.QuoteAiTone.POLITE, 77, "제", "글")
        v.make(); advanceUntilIdle()
        assertEquals(PostingAiView.RESULT, v.state.value.view); assertEquals(77, v.state.value.bundle!!.runId)
    }

    @Test fun `칩 30개까지 · 처음부터 못 읽으면 버튼 숨김`() = runTest(UnconfinedTestDispatcher()) {
        val fx = mutableListOf<PostingAiEffect>(); val v = vm(Fake(), fx)
        v.contextChanged(ctx); (1..31).forEach(v::toggle)
        assertEquals(30, v.state.value.selected.size); assertEquals(PostingAiEffect.LimitChips, fx.last())
        val w = vm(Fake().apply { infoFail = true })
        w.contextChanged(ctx); assertEquals(false, w.state.value.enabled)
    }
}
