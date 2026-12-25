package com.muyeon.app.ui.bitconsult

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bit.character.BitAct
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.FAIL
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.room
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.text
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.user
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.bitconsult.model.ConsultReply
import com.muyeon.app.ui.bitconsult.model.ItemMeta
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.model.PeopleKind
import com.muyeon.app.ui.bitconsult.model.RequestNote
import com.muyeon.app.ui.bitconsult.model.body
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.model.ReplyAction
import com.muyeon.app.ui.bitconsult.model.SummaryState
import com.muyeon.app.ui.bitconsult.room.BitConsultContract
import com.muyeon.app.ui.bitconsult.room.BitConsultRoomViewModel
import com.muyeon.app.ui.bitconsult.room.ConsultRow
import com.muyeon.app.ui.bitconsult.room.LocalState
import com.muyeon.app.ui.bitconsult.room.RoomEvent
import com.muyeon.app.ui.bitconsult.room.RoomUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import com.muyeon.app.ui.bitconsult.model.ConsultWelcome
import com.muyeon.app.ui.bitconsult.room.RoomSheet
import com.muyeon.app.ui.bitconsult.room.head.HeadLabel
import com.muyeon.app.ui.bitconsult.room.head.HeadState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BitConsultRoomViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakeConsultRepository()
    private val saved = SavedStateHandle(mapOf(BitConsultContract.EXTRA_ROOM_ID to 12))
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val chip = ConsultChip("knee", "무릎이 아파요")
    private val after = listOf(ConsultChip("next", "다음"))
    private fun reply(vararg items: ConsultItem, action: ReplyAction? = null, said: ConsultItem.User? = user("u1", "무릎이 아파요"), updated: List<ConsultItem> = emptyList()) =
        BitResult.Ok(ConsultReply(said, items.toList(), after, action, updated))
    private var first = false
    private val visits = object : ConsultVisits { override fun firstVisit(roomId: Int) = first.also { first = false } }
    private fun vm(handle: SavedStateHandle = saved) = BitConsultRoomViewModel(handle, repo, visits)
    private val BitConsultRoomViewModel.c get() = state.value as RoomUiState.Content
    private fun BitConsultRoomViewModel.keys() = c.rows.map { (it as? ConsultRow.Server)?.item?.id ?: "local" }

    @Test fun `칸마다 정해진 시간 뒤 차례로, 칩은 마지막에`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 900), text("b", 600))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip)
        assertEquals(LocalState.SENDING, (vm.c.rows.single() as ConsultRow.Local).state); assertTrue(vm.c.busy)
        runCurrent(); assertEquals(listOf("u1"), vm.keys()); assertEquals("정리 중", vm.c.typing?.status)
        advanceTimeBy(899); runCurrent(); assertEquals(listOf("u1"), vm.keys())
        advanceTimeBy(1); runCurrent(); assertEquals(listOf("u1", "a"), vm.keys()); assertTrue(vm.c.chips.isEmpty())
        advanceTimeBy(600); runCurrent(); assertEquals(listOf("u1", "a", "b"), vm.keys())
        assertEquals(after, vm.c.chips); assertNull(vm.c.typing); assertFalse(vm.c.busy)
        assertEquals(vm.c.rows.first().key, vm.c.readKey)
    }

    @Test fun `단계 줄은 기다리는 동안 하나씩`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 900, listOf("1", "2", "3")))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); runCurrent()
        assertEquals(listOf("1"), vm.c.typing?.steps)
        advanceTimeBy(301); assertEquals(listOf("1", "2"), vm.c.typing?.steps)
        advanceTimeBy(300); assertEquals(3, vm.c.typing?.steps?.size)
    }

    @Test fun `머리 — 첫 화면은 대화 가능, 0_45초 뒤 상태, 답 0_12초 뒤 폴짝과 표정 4초`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 1_000, mood = BitMood.EMPATHY))
        val vm = vm(); advanceUntilIdle(); assertEquals(HeadState(label = HeadLabel.Ready), vm.c.head)
        vm.tapChip(chip); advanceTimeBy(449); runCurrent(); assertEquals(HeadLabel.Ready, vm.c.head.label)
        advanceTimeBy(2); runCurrent(); assertEquals(HeadState(BitMood.MEMO, BitAct.TYPE, HeadLabel.Waiting("정리 중")), vm.c.head)
        advanceTimeBy(549); runCurrent(); assertEquals(listOf("u1", "a"), vm.keys()); assertEquals(0, vm.c.head.pops)
        advanceTimeBy(121); runCurrent(); assertEquals(HeadState(BitMood.EMPATHY, pops = 1), vm.c.head)
        advanceTimeBy(3_990); runCurrent(); assertEquals(BitMood.EMPATHY, vm.c.head.mood)
        advanceUntilIdle(); assertEquals(HeadState(pops = 1), vm.c.head)
    }

    @Test fun `칸이 여럿이면 상태만 바뀌고 폴짝은 마지막에 한 번`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 600, mood = BitMood.LOVE), ConsultItem.Text(ItemMeta("b", delayMs = 600, status = "강사 찾는 중", mood = BitMood.JOY), "b", false, null))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceTimeBy(601); runCurrent()
        assertEquals(HeadState(BitMood.FIND, BitAct.FIND, HeadLabel.Waiting("강사 찾는 중")), vm.c.head)
        advanceTimeBy(721); runCurrent(); assertEquals(HeadState(BitMood.JOY, pops = 1), vm.c.head)
    }

    @Test fun `상태 글자가 없는 칸은 앞의 상태를 이어 간다`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 600), ConsultItem.Pose(ItemMeta("p", delayMs = 600), BitMood.CELEBRATE), text("b"))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceTimeBy(900); runCurrent()
        assertEquals(HeadLabel.Waiting("정리 중"), vm.c.head.label)
    }

    @Test fun `등장은 첫 방문에 한 번, 도중에 보내면 바로 앉는다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room().copy(welcome = ConsultWelcome("t", null, null, emptyList(), null, emptyList())))
        first = true; repo.replies += reply(text("a"))
        val vm = vm(); advanceUntilIdle(); assertTrue(vm.c.arriving)
        vm.tapChip(chip); assertFalse(vm.c.arriving); advanceUntilIdle()
        val again = vm(SavedStateHandle(mapOf(BitConsultContract.EXTRA_ROOM_ID to 12))); advanceUntilIdle(); assertFalse(again.c.arriving)
    }

    @Test fun `대화가 있는 방은 등장하지 않는다`() = runTest(dispatcher) {
        first = true; repo.roomResult = BitResult.Ok(room(listOf(text("a")))); val vm = vm(); advanceUntilIdle()
        assertFalse(vm.c.arriving); assertEquals(HeadLabel.None, vm.c.head.label)
    }

    @Test fun `더 물어보기는 버튼 글을 먼저 보이고 서버 문장으로 바꾼다`() = runTest(dispatcher) {
        repo.gate = CompletableDeferred(); repo.replies += reply(text("a"), said = user("u9", "가온 강사님이 저와 잘 맞을까요?"))
        val vm = vm(); advanceUntilIdle(); vm.ask(person); runCurrent()
        assertEquals("묻기", (vm.c.rows.single() as ConsultRow.Local).text)
        repo.gate!!.complete(Unit); advanceUntilIdle(); assertEquals(listOf("u9", "a"), vm.keys())
    }

    @Test fun `전송 실패로 남은 말이 서버에 있으면 지운다`() = runTest(dispatcher) {
        repo.replies += FAIL
        val one = vm(); advanceUntilIdle(); one.tapChip(chip); advanceUntilIdle()
        val id = repo.sent.single().clientMsgId
        repo.roomResult = BitResult.Ok(room(listOf(ConsultItem.User(ItemMeta("u1"), "무릎이 아파요", false, id), text("a"))))
        val handle = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        val vm = vm(handle); advanceUntilIdle()
        assertEquals(listOf("u1", "a"), vm.keys()); assertEquals(1, repo.sent.size); assertNull(handle.get<String>(BitConsultRoomViewModel.K_OUTBOX))
    }

    @Test fun `지우기는 확인한 뒤에만`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(text("a")))); val vm = vm(); advanceUntilIdle()
        vm.askClearMemory(); assertEquals(RoomSheet.ClearMemory, vm.c.sheet); vm.closeSheet(); advanceUntilIdle(); assertEquals(1, vm.c.rows.size)
        repo.roomResult = BitResult.Ok(room()); vm.clearMemory(); advanceUntilIdle(); assertTrue(vm.c.rows.isEmpty()); assertEquals(HeadLabel.Ready, vm.c.head.label)
    }

    @Test fun `실패하면 같은 id 로 다시 보낸다`() = runTest(dispatcher) {
        repo.replies += FAIL; repo.replies += reply(text("a"))
        val vm = vm(); advanceUntilIdle(); vm.setDraft("  무릎이 아파요 "); vm.sendText(); assertEquals("", vm.c.draft); advanceUntilIdle()
        val failed = vm.c.rows.single() as ConsultRow.Local
        assertEquals(LocalState.FAILED, failed.state); assertFalse(vm.c.busy)
        vm.resend(failed.key); vm.resend(failed.key); advanceUntilIdle()
        assertEquals(2, repo.sent.size); assertEquals(repo.sent[0], repo.sent[1]); assertEquals(listOf("u1", "a"), vm.keys())
    }

    @Test fun `연타해도 한 번만 보낸다`() = runTest(dispatcher) {
        repo.replies += reply(text("a"))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); vm.tapChip(chip); vm.setDraft("글"); vm.sendText(); advanceUntilIdle()
        assertEquals(1, repo.sent.size); assertEquals("글", vm.c.draft)
    }

    @Test fun `멈추면 남은 것을 두고, 이어서 누르면 서버를 부르지 않고 그린다`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 500), text("b", 500))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceTimeBy(501); runCurrent()
        vm.stop(); advanceUntilIdle()
        assertTrue(vm.c.paused); assertEquals(listOf("u1", "a"), vm.keys()); assertFalse(vm.c.busy); assertTrue(vm.c.chips.isEmpty())
        vm.resume(); advanceUntilIdle()
        assertEquals(listOf("u1", "a", "b"), vm.keys()); assertEquals(after, vm.c.chips); assertFalse(vm.c.paused); assertEquals(1, repo.sent.size)
    }

    @Test fun `답을 기다리다 멈추면 답이 와도 그리지 않는다`() = runTest(dispatcher) {
        repo.gate = CompletableDeferred(); repo.replies += reply(text("a", 100))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); runCurrent(); vm.stop()
        repo.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(listOf("u1"), vm.keys()); assertTrue(vm.c.paused); assertNull(vm.c.typing)
        vm.resume(); advanceUntilIdle(); assertEquals(listOf("u1", "a"), vm.keys())
    }

    @Test fun `멈춘 채 새로 보내면 남은 답이 먼저 붙는다`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 500), text("b", 500)); repo.replies += reply(text("c"), said = user("u2", "글"))
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceTimeBy(501); runCurrent(); vm.stop()
        vm.setDraft("글"); vm.sendText(); advanceUntilIdle()
        assertEquals(listOf("u1", "a", "b", "u2", "c"), vm.keys())
    }

    private val card = ConsultItem.Choice(ItemMeta("q-0"), "q", listOf(ConsultChip("1", "하나"), ConsultChip("2", "둘")), null, false)

    @Test fun `고르면 바로 표시하고 다시 고를 수 없다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(card))); repo.replies += reply(text("a"))
        val vm = vm(); advanceUntilIdle(); vm.choose(card, card.options[1]); vm.choose(card, card.options[0])
        assertEquals("2", ((vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.Choice).selectedId)
        advanceUntilIdle(); vm.choose(card, card.options[0]); advanceUntilIdle(); assertEquals(1, repo.sent.size)
    }

    @Test fun `잠긴 카드 409 면 방을 다시 읽는다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(card))); repo.replies += BitResult.Fail(409, "CONSULT_STALE", "이미 지난 질문이에요")
        val vm = vm(); advanceUntilIdle()
        repo.roomResult = BitResult.Ok(room(listOf(card.copy(locked = true), text("z"))))
        vm.choose(card, card.options[0]); advanceUntilIdle()
        assertEquals(2, repo.roomLoads); assertEquals(listOf("q-0", "z"), vm.keys()); assertFalse(vm.c.busy); assertEquals(RoomEvent.Message("이미 지난 질문이에요"), vm.events.first())
    }

    @Test fun `마감 409 는 말풍선 아래 안내만, 다시 보낼 수 없다`() = runTest(dispatcher) {
        repo.replies += BitResult.Fail(409, "CONSULT_CLOSED", "마감된 요청이에요")
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceUntilIdle()
        val row = vm.c.rows.single() as ConsultRow.Local
        assertEquals(LocalState.CLOSED, row.state); assertEquals("마감된 요청이에요", row.notice); assertEquals(1, repo.roomLoads)
        vm.resend(row.key); advanceUntilIdle(); assertEquals(1, repo.sent.size); assertNull(saved.get<String>(BitConsultRoomViewModel.K_OUTBOX))
        assertFalse(vm.c.canSend); vm.tapChip(chip); advanceUntilIdle(); assertEquals("마감 뒤에는 칩도 보내지 않는다", 1, repo.sent.size)
    }

    @Test fun `앱이 정리됐다 돌아오면 쓰던 글과 보내던 말을 잇는다`() = runTest(dispatcher) {
        repo.gate = CompletableDeferred(); repo.replies += reply(text("a"))
        val first = vm(); advanceUntilIdle(); first.tapChip(chip); first.setDraft("쓰던 글"); runCurrent()
        val id = repo.sent.single().clientMsgId
        val restored = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        repo.gate = null; repo.roomResult = BitResult.Ok(room(listOf(user("u1", "무릎이 아파요"), text("a"))))
        val vm = vm(restored); advanceUntilIdle()
        assertEquals("쓰던 글", vm.c.draft); assertEquals(id, repo.sent.last().clientMsgId); assertEquals(listOf("u1", "a"), vm.keys())
    }

    @Test fun `실패로 남은 말은 돌아와도 전송 실패로 남는다`() = runTest(dispatcher) {
        repo.replies += FAIL
        val first = vm(); advanceUntilIdle(); first.tapChip(chip); advanceUntilIdle()
        val vm = vm(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })); advanceUntilIdle()
        assertEquals(LocalState.FAILED, (vm.c.rows.single() as ConsultRow.Local).state); assertEquals(1, repo.sent.size)
    }

    @Test fun `견적서 보기는 다 그린 뒤에`() = runTest(dispatcher) {
        repo.replies += reply(text("a", 500), action = ReplyAction.OPEN_QUOTE)
        val vm = vm(); advanceUntilIdle(); vm.tapChip(chip); advanceUntilIdle()
        assertEquals(RoomEvent.OpenQuote, vm.events.first()); assertEquals(listOf("u1", "a"), vm.keys())
    }

    @Test fun `정리 추가 — userItem 없이 카드만 바뀌고 이어 말한다`() = runTest(dispatcher) {
        val sum = ConsultItem.Summary(ItemMeta("s"), "t", emptyList(), SummaryState.OPEN, "e", "a")
        repo.roomResult = BitResult.Ok(room(listOf(sum))); repo.addResult = reply(text("a"), said = null, updated = listOf(sum.copy(state = SummaryState.ADDED)))
        val vm = vm(); advanceUntilIdle(); vm.addSummary(sum); advanceUntilIdle()
        assertEquals(SummaryState.ADDED, ((vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.Summary).state); assertEquals(listOf("s", "a"), vm.keys()); assertEquals(RoomEvent.NoteAdded, vm.events.first())
    }

    private val person = ConsultPerson(88, "가온", "가온 강사", null, null, null, emptyList(), null, false, "요청", "묻기", null)

    @Test fun `강사 요청은 한 번, 막히면 글만`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(ConsultItem.People(ItemMeta("p"), "t", null, PeopleKind.TEACHER, listOf(person)))))
        repo.requestResult = BitResult.Fail(409, "ALREADY", "이미 보냈어요")
        val vm = vm(); advanceUntilIdle(); vm.openPerson(person); vm.requestPerson(person); vm.requestPerson(person); advanceUntilIdle()
        assertEquals(1, repo.requests); assertEquals(RoomEvent.Message("이미 보냈어요"), vm.events.first()); assertFalse(vm.c.busy)
        repo.requestResult = reply(text("a"), said = null); vm.requestPerson(person); advanceUntilIdle()
        assertNull(vm.c.sheet); assertTrue(((vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.People).people[0].requested)
    }

    private val open = ConsultItem.Summary(ItemMeta("s"), "상담 정리", listOf(NoteRow("concern", "고민", "무릎")), SummaryState.OPEN, "e", "a")

    @Test fun `넣지 않은 정리가 있으면 먼저 묻고, 고른 대로 한 번만 보낸다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(open))); repo.requestResult = reply(text("a"), said = null)
        val vm = vm(); advanceUntilIdle(); vm.openPerson(person); vm.requestPerson(person); advanceUntilIdle()
        assertEquals(RoomSheet.RequestNote(person, open), vm.c.sheet); assertEquals(0, repo.requests)
        vm.closeSheet(); vm.answerRequestNote(true); advanceUntilIdle(); assertEquals("닫으면 보내지 않는다", 0, repo.requests)
        vm.requestPerson(person); vm.answerRequestNote(true); vm.answerRequestNote(false); advanceUntilIdle()
        assertNull(vm.c.sheet); assertEquals(listOf<RequestNote>(RequestNote.Attach("s")), repo.requestNotes)
        vm.requestPerson(person.copy(id = 89)); vm.answerRequestNote(false); advanceUntilIdle()
        assertEquals(RequestNote.Without, repo.requestNotes.last())
    }

    @Test fun `물을 정리가 없으면 바로, 낡은 정리면 창을 닫고 다시 읽는다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(open.copy(state = SummaryState.ADDED)))); repo.requestResult = reply(text("a"), said = null)
        val vm = vm(); advanceUntilIdle(); vm.requestPerson(person); advanceUntilIdle()
        assertEquals(listOf<RequestNote>(RequestNote.NotAsked), repo.requestNotes)
        repo.roomResult = BitResult.Ok(room(listOf(open))); vm.load(); advanceUntilIdle(); val loads = repo.roomLoads
        repo.requestResult = BitResult.Fail(409, "CONSULT_STALE", "대화가 바뀌었어요"); vm.requestPerson(person); vm.answerRequestNote(true); advanceUntilIdle()
        assertNull(vm.c.sheet); assertEquals(loads + 1, repo.roomLoads); assertFalse(vm.c.busy)
    }

    @Test fun `요청 본문 — 묻지 않았으면 칸이 없고, 요청만이면 null`() {
        assertFalse(RequestNote.NotAsked.body(88).has("noteItemId")); assertEquals("s", RequestNote.Attach("s").body(88).getString("noteItemId"))
        assertTrue(RequestNote.Without.body(88).run { has("noteItemId") && isNull("noteItemId") })
    }

    @Test fun `평가 — 실패하면 되돌린다`() = runTest(dispatcher) {
        repo.roomResult = BitResult.Ok(room(listOf(text("a")))); repo.rateResult = FAIL
        val vm = vm(); advanceUntilIdle(); val t = (vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.Text
        vm.rate(t, Rating.UP); assertEquals(Rating.UP, ((vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.Text).rating)
        advanceUntilIdle(); assertNull(((vm.c.rows[0] as ConsultRow.Server).item as ConsultItem.Text).rating)
    }

    @Test fun `방을 못 읽으면 오류, 다시 시도하면 내용`() = runTest(dispatcher) {
        repo.roomResult = FAIL; val vm = vm(); advanceUntilIdle(); assertEquals(RoomUiState.Error(null), vm.state.value)
        repo.roomResult = BitResult.Ok(room()); vm.load(); advanceUntilIdle(); assertTrue(vm.state.value is RoomUiState.Content)
    }
}
