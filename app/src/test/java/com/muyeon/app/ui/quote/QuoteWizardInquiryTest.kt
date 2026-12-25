package com.muyeon.app.ui.quote

import com.muyeon.app.ui.bit.BitErrorCodes
import com.muyeon.app.ui.bit.BitHint
import com.muyeon.app.ui.bit.BitHintDeck
import com.muyeon.app.ui.bit.BitHintPool
import com.muyeon.app.ui.bit.BitRefineRepository
import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bit.HintProfile
import com.muyeon.app.ui.bit.InquiryPool
import com.muyeon.app.ui.bit.RefineStartRequest
import com.muyeon.app.ui.bit.RefineState
import com.muyeon.app.ui.quote.draft.LessonQuoteDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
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

/** ★ 2026-12-25 위저드 문의 칩 — 칩 화면 / 예전 화면 갈림 · 보내는 답 · 임시 저장 · 답을 바꿨을 때. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteWizardInquiryTest {
    private val ballet = QuoteCategory.find("ballet")!!
    private val ask = BitHint("ask.cost", "레슨비가 얼마예요?", "레슨비가 얼마예요?")
    private val pool = BitHintPool(listOf(BitHint("h1", "무릎", "무릎이 아파요.")), inquiry = InquiryPool(listOf(ask)))

    private val questions = listOf(
        QuoteQuestion("class", QuoteAnswerType.MULTI, "수업", listOf(QuoteOption("adult", "성인"), QuoteOption("kid", "유아"))),
        QuoteQuestion("inquiry", QuoteAnswerType.SINGLE, "수업 관련 문의사항", listOf(QuoteOption("later", "나중에"), QuoteOption("now", "지금"))),
        QuoteQuestion("inquiryText", QuoteAnswerType.TEXT, "문의 내용", visibleWhen = QuoteVisibleWhen("inquiry", listOf("now"))),
        QuoteQuestion("detail", QuoteAnswerType.TEXT, "추가 요청", required = false),
    )

    private class Source(private val set: QuestionnaireSet) : QuestionnaireSource {
        override suspend fun entry(targetTeacherId: String?) = QuestionnaireEntry(skip = true, question = null, preselect = null)
        override suspend fun set(requesterType: String, categoryId: String, direct: Boolean) = set
    }

    private class Hints(val answer: suspend (HintProfile) -> BitHintPool) : BitRefineRepository {
        val asked = mutableListOf<HintProfile>()
        override suspend fun hints(categoryId: String, profile: HintProfile): BitHintPool { asked += profile; return answer(profile) }
        override suspend fun homeEnabled() = false
        override suspend fun start(req: RefineStartRequest): BitResult<RefineState> = BitResult.Fail(503, BitErrorCodes.DISABLED, null)
        override suspend fun answer(refineId: Int, questionKey: String, optionIds: List<String>, otherText: String?): BitResult<RefineState> = BitResult.Fail(503, null, null)
        override suspend fun load(refineId: Int): BitResult<RefineState> = BitResult.Fail(503, null, null)
        override suspend fun compose(refineId: Int): BitResult<String> = BitResult.Fail(503, null, null)
        override suspend fun discard(refineId: Int): BitResult<Unit> = BitResult.Fail(503, null, null)
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun wizard(
        hints: BitRefineRepository?, type: String = "GENERAL", qs: List<QuoteQuestion> = questions, draft: LessonQuoteDraft? = null,
    ) = QuoteWizardViewModel(
        ballet, repo = Source(QuestionnaireSet(1, 1, type, null, qs, emptyMap(), emptyList())), draft = draft, hintRepo = hints,
    )

    private fun QuoteWizardViewModel.toInquiry() {
        toggleOption(currentQuestion.options[0]); goNextOrComplete {}
        assertEquals("inquiry", currentQuestion.id)
    }

    private suspend fun TestScope.opened(hints: BitRefineRepository, type: String = "GENERAL", qs: List<QuoteQuestion> = questions): QuoteWizardViewModel {
        val vm = wizard(hints, type, qs)
        vm.toInquiry()
        backgroundScope.launch { vm.hintProfile?.let { vm.requestHints.load(it) } }
        vm.openInquiry()
        return vm
    }

    @Test fun `칩을 받으면 칩 화면 - 안 고르면 later, 글 질문은 묻지 않는다`() = runTest {
        val hints = Hints { pool }
        val vm = opened(hints)
        assertEquals(mapOf("class" to "adult"), hints.asked.single().values)
        assertTrue(vm.inquiryOn)
        assertTrue(vm.inquirySkipped)
        assertTrue(vm.canProceed)
        vm.goNextOrComplete {}
        assertEquals("detail", vm.currentQuestion.id)
        val sent = vm.submitAnswers()
        assertEquals(listOf("later"), sent["inquiry"]!!.selectedOptionIds)
        assertFalse("inquiryText" in sent)
    }

    @Test fun `칩을 고르고 글을 쓰면 now 와 글 - 숨긴 글 질문의 답도 보낸다, 칩 상태는 본문에 없다`() = runTest {
        val vm = opened(Hints { pool })
        vm.toggleInquiry(ask)
        vm.setInquiry(vm.inquiryChoice.copy(free = "주차도 돼요?"))
        vm.onInquiryShown(listOf("ask.cost", "ask.2"))
        assertFalse(vm.inquirySkipped)
        assertEquals(listOf("class", "inquiry", "detail"), vm.questions.map { it.id })
        val sent = vm.submitAnswers()
        assertEquals("레슨비가 얼마예요? 주차도 돼요?", sent["inquiryText"]!!.text)
        assertEquals(
            """[{"questionId":"inquiry","optionIds":["now"]},{"questionId":"inquiryText","text":"레슨비가 얼마예요? 주차도 돼요?"}]""",
            QuoteCreateBody.answers(sent.filterKeys { it != "class" }.toSortedMap()).toString(),
        )
        val ids = vm.hintIds(BitHintDeck(selectedIds = listOf("h1"), shownLog = listOf("h1", "h2")))
        assertEquals(listOf("ask.cost", "h1"), ids.picked)
        assertEquals(setOf("ask.cost", "ask.2", "h1", "h2"), ids.shown.toSet())
        // 다시 눌러 빼고 글도 지우면 처음처럼.
        vm.toggleInquiry(ask); vm.setInquiry(vm.inquiryChoice.copy(free = ""))
        assertTrue(vm.inquirySkipped)
    }

    @Test fun `기다리는 동안 다음을 막고, 2점5초가 넘으면 예전 화면 - 뒤늦게 와도 바꾸지 않는다`() = runTest {
        val vm = wizard(Hints { delay(4_000); pool })
        vm.toInquiry()
        backgroundScope.launch { vm.requestHints.load(vm.hintProfile!!) }
        assertTrue(vm.inquiryPending)
        assertFalse(vm.canProceed)
        vm.openInquiry()
        assertEquals(2_500L, currentTime)
        assertFalse(vm.inquiryPending)
        assertFalse(vm.inquiryOn)
        delay(3_000)
        assertFalse(vm.inquiryOn)
        assertFalse(vm.canProceed) // 예전처럼 골라야 넘어간다
        vm.toggleOption(vm.currentQuestion.options[1]); vm.goNextOrComplete {}
        assertEquals("inquiryText", vm.currentQuestion.id)
    }

    @Test fun `못 받음 · 예전 서버 · 칩 저장소 없음이면 예전 화면`() = runTest {
        for (h in listOf(Hints { error("network") }, Hints { BitHintPool.EMPTY }, Hints { pool.copy(inquiry = InquiryPool()) })) {
            val vm = opened(h)
            assertFalse(vm.inquiryOn)
            assertFalse(vm.inquiryPending)
        }
        val vm = wizard(null)
        vm.toInquiry(); vm.openInquiry()
        assertFalse(vm.inquiryPending)
        assertFalse(vm.inquiryOn)
    }

    @Test fun `학원 요청이거나 설문이 바뀌었으면 칩을 쓰지 않는다`() = runTest {
        val academy = Hints { pool }
        assertFalse(opened(academy, type = "ACADEMY").inquiryOn)
        assertTrue(academy.asked.isEmpty())
        assertFalse(opened(Hints { pool }, qs = questions.filter { it.id != "inquiryText" }).inquiryOn)
    }

    @Test fun `수정 - 앞 답을 바꿔도 고른 문의는 남고, 같은 답은 다시 받지 않는다`() = runTest {
        val hints = Hints { pool }
        val vm = opened(hints)
        vm.toggleInquiry(ask); vm.goNextOrComplete {}
        vm.editStep("class"); vm.toggleOption(vm.currentQuestion.options[1])
        vm.requestHints.load(vm.hintProfile!!)
        assertEquals("adult,kid", hints.asked.last().values["class"])
        vm.goNextOrComplete {}
        assertEquals("detail", vm.currentQuestion.id)
        assertEquals(listOf("ask.cost"), vm.inquiryChoice.chips.map { it.id })
        vm.requestHints.load(vm.hintProfile!!)
        assertEquals(2, hints.asked.size)
    }

    @Test fun `다시 받기에 실패하면 앞서 받은 칩 그대로`() = runTest {
        var ok = true
        val vm = opened(Hints { if (ok) pool else error("network") })
        ok = false
        vm.requestHints.load(HintProfile(mapOf("class" to "kid")))
        assertEquals(pool.hints, vm.requestHints.state.value.pool.hints)
        assertFalse(vm.requestHints.state.value.loading)
    }

    @Test fun `임시 저장 · 이어 쓰기 - 고른 칩 · 쓴 글 · 추가 요청 칩까지 그대로`() = runTest {
        val vm = opened(Hints { pool })
        vm.toggleInquiry(ask); vm.setInquiry(vm.inquiryChoice.copy(free = "주차 "))
        vm.onInquiryShown(listOf("ask.cost"))
        vm.goNextOrComplete {}
        vm.setDetailText("무릎이 아파요.")
        val json = vm.draftSnapshot(null, BitHintDeck(selectedIds = listOf("h1"), shownLog = listOf("h1", "h3")))!!.toJson()
        val back = LessonQuoteDraft.parse("""{"draft":$json}""")!!
        val again = wizard(Hints { pool }, draft = back)
        assertTrue(again.inquiryOn)
        assertEquals("주차 ", again.inquiryChoice.free)
        assertEquals("detail", again.currentQuestion.id)
        assertEquals("레슨비가 얼마예요? 주차", again.submitAnswers()["inquiryText"]!!.text)
        val ids = again.hintIds(BitHintDeck.restored(back.hints))
        assertEquals(listOf("ask.cost", "h1"), ids.picked)
        assertEquals(setOf("ask.cost", "h1", "h3"), ids.shown.toSet())
    }

    @Test fun `예전 초안(칩 없음)은 예전 화면 그대로`() = runTest {
        val old = LessonQuoteDraft.parse("""{"answers":{"class":{"selectedOptionIds":["adult"]},"inquiry":{"selectedOptionIds":["now"]},"inquiryText":{"text":"얼마예요?"}},"step":2,"categoryId":"ballet"}""")!!
        val vm = wizard(Hints { pool }, draft = old)
        assertFalse(vm.inquiryOn)
        assertEquals("inquiryText", vm.currentQuestion.id)
        assertNull(vm.answers["inquiry"]!!.inquiry)
    }
}
