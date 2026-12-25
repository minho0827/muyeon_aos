package com.muyeon.app.ui.bit

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-15 비트 화면 ViewModel — 가짜 서버로 상태 전이·연타 방지·결과·복원·오류 갈래. */
@OptIn(ExperimentalCoroutinesApi::class)
class BitRefineViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val opts = listOf(RefineOption("plie", "플리에"), RefineOption("turn", "턴아웃"))
    private fun asking(id: Int = 9) = RefineState(id, RefineStatus.ASKING, "think", emptyList(), RefineQuestion("pain", "어디?", opts, true, 1, 3), null, null)
    private fun done(id: Int = 9, text: String = "· 정리") = RefineState(id, RefineStatus.DONE, "happy", emptyList(), null, text, null)

    private class FakeRepo : BitRefineRepository {
        var startResult: BitResult<RefineState> = BitResult.Fail(0, null, null)
        var answerResult: BitResult<RefineState> = BitResult.Fail(0, null, null)
        var loadResult: BitResult<RefineState> = BitResult.Fail(0, null, null)
        var composeResult: BitResult<String> = BitResult.Ok("원래\n\n· 동작: 플리에")
        val starts = mutableListOf<RefineStartRequest>()
        val answers = mutableListOf<Triple<Int, List<String>, String?>>()
        val loads = mutableListOf<Int>()
        val composes = mutableListOf<Int>()
        val discards = mutableListOf<Int>()
        /** 답 요청을 잡아 둔다(보내는 중 상태 확인용). */
        var answerGate: CompletableDeferred<Unit>? = null
        override suspend fun hints(categoryId: String, profile: HintProfile) = BitHintPool.EMPTY
        override suspend fun homeEnabled() = true
        override suspend fun start(req: RefineStartRequest): BitResult<RefineState> { starts += req; return startResult }
        override suspend fun answer(refineId: Int, questionKey: String, optionIds: List<String>, otherText: String?): BitResult<RefineState> {
            answers += Triple(refineId, optionIds, otherText); answerGate?.await(); return answerResult
        }
        override suspend fun load(refineId: Int): BitResult<RefineState> { loads += refineId; return loadResult }
        override suspend fun compose(refineId: Int): BitResult<String> { composes += refineId; return composeResult }
        var discardResult: BitResult<Unit> = BitResult.Ok(Unit)
        override suspend fun discard(refineId: Int): BitResult<Unit> { discards += refineId; return discardResult }
    }

    private fun handle(text: String = "무릎이 좀 아파요", resume: Int? = null, extra: Map<String, Any?> = emptyMap()) = SavedStateHandle(
        mapOf(
            BitRefineKeys.CATEGORY to "ballet",
            BitRefineKeys.SET_ID to 12,
            BitRefineKeys.TEACHER to "",
            BitRefineKeys.REQUESTER to "GENERAL",
            BitRefineKeys.ANSWERS to """[{"questionId":"class","optionIds":["adult"]}]""",
            BitRefineKeys.TEXT to text,
            BitRefineKeys.RESUME_ID to (resume ?: -1),
        ) + extra,
    )

    private suspend fun BitRefineViewModel.nextFinish(): BitRefineOutcome? =
        withTimeoutOrNull(1000) { events.first { it is BitEvent.Finish } as BitEvent.Finish }?.outcome

    @Test fun `시작 - Loading 후 Asking, 요청 본문에 카테고리 키·answers·글`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        val vm = BitRefineViewModel(handle(), repo)
        assertTrue(vm.state.value.ui is BitRefineUiState.Loading)
        assertTrue(vm.state.value.busy)
        advanceUntilIdle()
        assertTrue(vm.state.value.ui is BitRefineUiState.Asking)
        val req = repo.starts.single()
        assertEquals("ballet", req.categoryId)
        assertEquals(12, req.questionSetId)
        assertFalse(req.direct)
        assertEquals("detail", req.questionId)
        assertEquals("무릎이 좀 아파요", req.text)
        assertEquals(9, vm.refineId)
    }

    @Test fun `칩 연타 - 보내는 중에는 두 번째 탭·하단 버튼 무시`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = BitResult.Ok(done()); answerGate = CompletableDeferred() }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.choose("plie")
        vm.choose("plie")
        vm.choose("turn")
        advanceUntilIdle()
        val s = vm.state.value
        assertTrue((s.ui as BitRefineUiState.Asking).sending)
        assertTrue(s.busy)
        vm.saveAsIs()
        assertTrue(repo.composes.isEmpty())
        assertEquals(1, repo.answers.size)
        repo.answerGate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.state.value.ui is BitRefineUiState.Done)
        assertEquals(Triple(9, listOf("plie"), null as String?), repo.answers.single())
    }

    @Test fun `없는 칩 id 는 무시`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.choose("nope")
        advanceUntilIdle()
        assertTrue(repo.answers.isEmpty())
    }

    @Test fun `기타 입력 - 공백이면 안 보냄, 글이면 otherText 로`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = BitResult.Ok(done()) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.setOtherText("   ")
        vm.sendOther()
        assertTrue(repo.answers.isEmpty())
        vm.setOtherText("점프할 때도\n아파요")
        vm.sendOther()
        advanceUntilIdle()
        assertEquals(Triple(9, emptyList<String>(), "점프할 때도\n아파요"), repo.answers.single())
        assertEquals("", vm.otherText.value)
    }

    @Test fun `이대로 저장 - compose 글로 Fill(보내지 않음)`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.saveAsIs()
        vm.saveAsIs()
        advanceUntilIdle()
        assertEquals(listOf(9), repo.composes)
        assertEquals(BitRefineOutcome.Fill("원래\n\n· 동작: 플리에", 9), vm.nextFinish())
    }

    @Test fun `이대로 저장 - refine 이 아직 없으면(시작 실패) 닫고 원래 글 유지`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Fail(502, BitErrorCodes.FAILED, "x") }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        assertTrue(vm.state.value.ui is BitRefineUiState.Error)
        assertFalse(vm.state.value.busy)
        vm.saveAsIs()
        advanceUntilIdle()
        assertTrue(repo.composes.isEmpty())
        assertEquals(BitRefineOutcome.Keep(null), vm.nextFinish())
    }

    @Test fun `Done - 이 글로 채우기 = 정리 글 그대로(12줄·긴 단어)`() = runTest(dispatcher) {
        val long = (1..12).joinToString("\n") { "· $it " + "가나다라마바사아자차카타파하".repeat(2) }
        assertTrue(long.length in 300..500)
        val repo = FakeRepo().apply { startResult = BitResult.Ok(done(text = long)) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.fillResult()
        assertEquals(BitRefineOutcome.Fill(long, 9), vm.nextFinish())
    }

    @Test fun `나가기 팝업 - 취소는 그대로, 나가기는 Keep(refineId)`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        val saved = handle()
        val vm = BitRefineViewModel(saved, repo)
        advanceUntilIdle()
        vm.requestExit()
        assertTrue(vm.state.value.askExit)
        // 팝업이 떠 있으면 칩·하단 버튼을 받지 않는다.
        vm.choose("plie"); vm.saveAsIs()
        advanceUntilIdle()
        assertTrue(repo.answers.isEmpty() && repo.composes.isEmpty())
        vm.cancelExit()
        assertFalse(vm.state.value.askExit)
        assertTrue(vm.state.value.ui is BitRefineUiState.Asking)
        vm.requestExit()
        vm.keepAndExit()
        assertEquals(BitRefineOutcome.Keep(9), vm.nextFinish())
        assertTrue(repo.discards.isEmpty())
    }

    @Test fun `삭제하고 나가기 - discard 후 Discard`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.requestExit()
        vm.deleteAndExit()
        vm.deleteAndExit()
        advanceUntilIdle()
        assertEquals(listOf(9), repo.discards)
        assertEquals(BitRefineOutcome.Discard, vm.nextFinish())
    }

    @Test fun `회전·프로세스 종료 - 같은 SavedStateHandle 로 다시 만들면 GET 으로 이어서, 팝업 상태도 복원`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); loadResult = BitResult.Ok(asking()) }
        val saved = handle()
        val vm1 = BitRefineViewModel(saved, repo)
        advanceUntilIdle()
        vm1.requestExit()
        vm1.setOtherText("쓰던 글")
        // 프로세스 종료 = 저장된 값만 남는다.
        val restored = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        val vm2 = BitRefineViewModel(restored, repo)
        advanceUntilIdle()
        assertEquals(1, repo.starts.size)
        assertEquals(listOf(9), repo.loads)
        assertTrue(vm2.state.value.askExit)
        assertEquals("쓰던 글", vm2.otherText.value)
        assertTrue(vm2.state.value.ui is BitRefineUiState.Asking)
    }

    @Test fun `refine 받기 전 종료 - 같은 clientRefineId 로 다시 시작(중복 방지)`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Fail(0, null, null) }
        val saved = handle()
        BitRefineViewModel(saved, repo)
        advanceUntilIdle()
        BitRefineViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }), repo)
        advanceUntilIdle()
        assertEquals(2, repo.starts.size)
        assertEquals(repo.starts[0].clientRefineId, repo.starts[1].clientRefineId)
    }

    @Test fun `이어서 열기 - resumeRefineId 면 GET, 404 면 새로 시작`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { loadResult = BitResult.Fail(404, BitErrorCodes.NOT_FOUND, "x"); startResult = BitResult.Ok(asking(id = 11)) }
        val vm = BitRefineViewModel(handle(resume = 9), repo)
        advanceUntilIdle()
        assertEquals(listOf(9), repo.loads)
        assertEquals(1, repo.starts.size)
        assertEquals(11, vm.refineId)
    }

    @Test fun `503 CONSULT_DISABLED - Disabled 로 닫힘`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Fail(503, BitErrorCodes.DISABLED, "x") }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        assertEquals(BitRefineOutcome.Disabled, vm.nextFinish())
    }

    @Test fun `429 CONSULT_DAILY_LIMIT - 토스트 후 원래 글 유지`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Fail(429, BitErrorCodes.DAILY_LIMIT, "x") }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        assertEquals(BitEvent.DailyLimit, vm.events.first())
        assertEquals(BitRefineOutcome.Keep(null), vm.nextFinish())
    }

    @Test fun `409 REFINE_CLOSED - 현재 상태 다시 GET`() = runTest(dispatcher) {
        val repo = FakeRepo().apply {
            startResult = BitResult.Ok(asking()); answerResult = BitResult.Fail(409, BitErrorCodes.CLOSED, "x"); loadResult = BitResult.Ok(done())
        }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.choose("plie")
        advanceUntilIdle()
        assertEquals(listOf(9), repo.loads)
        assertTrue(vm.state.value.ui is BitRefineUiState.Done)
    }

    @Test fun `404 대화 중 - 닫고 원래 글 유지(refineId 버림)`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = BitResult.Fail(404, BitErrorCodes.NOT_FOUND, "x") }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.choose("plie")
        advanceUntilIdle()
        assertEquals(BitRefineOutcome.Discard, vm.nextFinish())
    }

    @Test fun `502·네트워크 실패 - Error, 다시 시도는 같은 답을 다시 보냄`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = BitResult.Fail(502, BitErrorCodes.FAILED, "x") }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        vm.choose("turn")
        advanceUntilIdle()
        val err = vm.state.value.ui as BitRefineUiState.Error
        assertTrue(err.rows.none { it is BitRow.Typing })
        repo.answerResult = BitResult.Ok(done())
        vm.retry()
        advanceUntilIdle()
        assertEquals(listOf("turn"), repo.answers.last().second)
        assertTrue(vm.state.value.ui is BitRefineUiState.Done)
    }

    @Test fun `서버 FAILED - Error, 다시 시도는 새 clientRefineId 로 새로 시작`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(RefineState(9, RefineStatus.FAILED, null, emptyList(), null, null, null)) }
        val vm = BitRefineViewModel(handle(), repo)
        advanceUntilIdle()
        assertTrue(vm.state.value.ui is BitRefineUiState.Error)
        assertNull(vm.refineId)
        repo.startResult = BitResult.Ok(asking(id = 10))
        vm.retry()
        advanceUntilIdle()
        assertEquals(2, repo.starts.size)
        assertTrue(repo.starts[0].clientRefineId != repo.starts[1].clientRefineId)
        assertEquals(10, vm.refineId)
    }

    @Test fun `지정 요청 - direct true + targetTeacherId`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()) }
        BitRefineViewModel(handle(extra = mapOf(BitRefineKeys.TEACHER to "77")), repo)
        advanceUntilIdle()
        assertTrue(repo.starts.single().direct)
        assertEquals("77", repo.starts.single().targetTeacherId)
    }

    @Test fun `503 CONSULT_DISABLED - 답하기·이어 열기·이대로 저장·삭제 어디서 와도 Disabled 로 닫힘`() = runTest(dispatcher) {
        val off = BitResult.Fail(503, BitErrorCodes.DISABLED, "x")
        // 답하기
        FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = off }.let { repo ->
            val vm = BitRefineViewModel(handle(), repo); advanceUntilIdle()
            vm.choose("plie"); advanceUntilIdle()
            assertEquals(BitRefineOutcome.Disabled, vm.nextFinish())
        }
        // 이어 열기(GET)
        FakeRepo().apply { loadResult = off }.let { repo ->
            val vm = BitRefineViewModel(handle(resume = 9), repo); advanceUntilIdle()
            assertEquals(BitRefineOutcome.Disabled, vm.nextFinish())
        }
        // 이대로 저장(compose)
        FakeRepo().apply { startResult = BitResult.Ok(asking()); composeResult = BitResult.Fail(503, null, null) }.let { repo ->
            val vm = BitRefineViewModel(handle(), repo); advanceUntilIdle()
            vm.saveAsIs(); advanceUntilIdle()
            assertEquals(BitRefineOutcome.Disabled, vm.nextFinish())
        }
        // 삭제하고 나가기(discard)
        FakeRepo().apply { startResult = BitResult.Ok(asking()); discardResult = off }.let { repo ->
            val vm = BitRefineViewModel(handle(), repo); advanceUntilIdle()
            vm.requestExit(); vm.deleteAndExit(); advanceUntilIdle()
            assertEquals(BitRefineOutcome.Disabled, vm.nextFinish())
        }
    }

    @Test fun `502 REFINE_FAILED - 닫지 않고 Error`() = runTest(dispatcher) {
        val repo = FakeRepo().apply { startResult = BitResult.Ok(asking()); answerResult = BitResult.Fail(502, BitErrorCodes.FAILED, "x") }
        val vm = BitRefineViewModel(handle(), repo); advanceUntilIdle()
        vm.choose("plie"); advanceUntilIdle()
        assertTrue(vm.state.value.ui is BitRefineUiState.Error)
        assertNull(vm.nextFinish())
    }
}
