package com.muyeon.app.ui.bitconsult.room

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.BitConsultRepository
import com.muyeon.app.ui.bitconsult.ConsultVisits
import com.muyeon.app.ui.bitconsult.isClosed
import com.muyeon.app.ui.bitconsult.isStale
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.bitconsult.model.ConsultReply
import com.muyeon.app.ui.bitconsult.model.ConsultRoom
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.model.Outbox
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.model.ReplyAction
import com.muyeon.app.ui.bitconsult.model.RequestNote
import com.muyeon.app.ui.bitconsult.model.SendRequest
import com.muyeon.app.ui.bitconsult.model.SummaryState
import com.muyeon.app.ui.bitconsult.room.head.HeadDirector
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * ★ 2026-12-25 비트 상담 방 — 답은 한꺼번에 받아 [draw] 가 칸마다 delayMs 만큼 기다리며 차례로 그린다.
 *   보내는 중·그리는 중에는 다시 받지 않는다(연타). 실패하면 같은 clientMsgId 로 다시 보낸다.
 *   쓰던 글·보내던 말 한 건은 SavedStateHandle — 앱이 정리됐다 돌아와도 방을 다시 읽고 이어 간다.
 */
class BitConsultRoomViewModel(
    private val saved: SavedStateHandle,
    private val repo: BitConsultRepository,
    private val visits: ConsultVisits,
) : ViewModel() {
    private val roomId: Int = saved[BitConsultContract.EXTRA_ROOM_ID] ?: 0

    private val _state = MutableStateFlow<RoomUiState>(RoomUiState.Loading)
    val state: StateFlow<RoomUiState> = _state.asStateFlow()

    private val _events = Channel<RoomEvent>(Channel.BUFFERED)
    val events: Flow<RoomEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var drawJob: Job? = null
    private val head = HeadDirector(viewModelScope) { h -> edit { it.copy(head = h) } }
    /** 마지막 칸 뒤에 보일 칩·할 일. */
    private var nextChips: List<ConsultChip> = emptyList()
    private var nextAction: ReplyAction? = null

    private val content: RoomUiState.Content? get() = _state.value as? RoomUiState.Content

    private inline fun edit(change: (RoomUiState.Content) -> RoomUiState.Content) {
        content?.let { _state.value = change(it) }
    }

    init { load() }

    // MARK: - 읽기

    fun load() {
        if (loadJob?.isActive == true) return
        _state.value = RoomUiState.Loading
        loadJob = viewModelScope.launch {
            when (val r = repo.room(roomId)) {
                is BitResult.Ok -> { show(r.value); restoreOutbox(); arrive() }
                is BitResult.Fail -> _state.value = RoomUiState.Error(r.message)
            }
        }
    }

    private fun show(room: ConsultRoom) {
        drawJob?.cancel()
        nextChips = emptyList(); nextAction = null
        val before = content
        _state.value = RoomUiState.Content(
            roomId = room.id, quoteId = room.quoteId, name = room.name, welcome = room.welcome,
            placeholder = room.placeholder, canSend = room.canSend,
            rows = ConsultTimeline.of(room.items), chips = room.chips,
            draft = before?.draft ?: saved.get<String>(K_DRAFT).orEmpty(), draftSeq = before?.draftSeq ?: 0,
        )
        head.rest(ready = room.items.isEmpty())
    }

    /** 첫 화면에 처음 들어왔으면 비트가 뛰어온다. */
    private fun arrive() {
        if (content?.showWelcome == true && visits.firstVisit(roomId)) edit { it.copy(arriving = true) }
    }

    /** 다 와서 앉았다(또는 뛸 자리가 없다). */
    fun arrived() = edit { it.copy(arriving = false) }

    /** 보내던 말 — 실패로 남아 있었으면 '전송 실패'로, 답을 기다리던 중이었으면 같은 id 로 조용히 다시 받는다(이미 받은 칸은 겹치지 않는다). 실패인 줄 알았지만 서버에 저장돼 있으면 지운다. */
    private fun restoreOutbox() {
        val out = Outbox.decode(saved[K_OUTBOX]) ?: return
        if (!out.failed) deliver(out.request)
        else if (ConsultTimeline.stored(content?.rows.orEmpty(), out.request.clientMsgId)) saved[K_OUTBOX] = null
        else edit { it.copy(rows = it.rows + ConsultRow.Local(out.request, out.request.bubble, LocalState.FAILED)) }
    }

    /** 잠긴 카드(409) — 화면은 그대로 두고 방만 다시 읽는다. */
    private suspend fun reloadQuietly() {
        (repo.room(roomId) as? BitResult.Ok)?.let { show(it.value) }
    }

    // MARK: - 보내기

    fun setDraft(text: String) {
        val v = text.take(MAX_TEXT)
        saved[K_DRAFT] = v
        edit { it.copy(draft = v) }
    }

    fun sendText() {
        val c = content ?: return
        val text = c.draft.trim()
        if (c.busy || !c.canSend || text.isEmpty()) return
        saved[K_DRAFT] = ""
        edit { it.copy(draft = "", draftSeq = it.draftSeq + 1) }
        submit(SendRequest.Text(newId(), text))
    }

    fun tapChip(chip: ConsultChip) = submit(SendRequest.Chip(newId(), chip))

    fun openMore() = edit { it.copy(moreOpen = true) }

    fun choose(item: ConsultItem.Choice, option: ConsultChip) {
        val c = content ?: return
        val now = c.rows.firstNotNullOfOrNull { (it as? ConsultRow.Server)?.item?.takeIf { i -> i.id == item.id } } as? ConsultItem.Choice ?: return
        if (c.busy || !c.canSend || !now.open) return
        edit { it.copy(rows = ConsultTimeline.select(it.rows, item.id, option.id)) }
        submit(SendRequest.Option(newId(), item.id, option))
    }

    fun ask(person: ConsultPerson) {
        if (content?.busy != false) return
        closeSheet()
        submit(SendRequest.Ask(newId(), person.id, person.askLabel))
    }

    fun resend(clientMsgId: String) {
        val c = content ?: return
        val row = c.rows.firstOrNull { it is ConsultRow.Local && it.key == clientMsgId && it.state == LocalState.FAILED } as? ConsultRow.Local ?: return
        if (c.busy) return
        edit { it.copy(rows = it.rows - row) }
        submit(row.request)
    }

    private fun submit(req: SendRequest) {
        val c = content ?: return
        if (c.busy || !c.canSend) return
        settleWaiting()
        edit {
            it.copy(rows = ConsultTimeline.lockOpenChoices(it.rows) + ConsultRow.Local(req, req.bubble, LocalState.SENDING), arriving = false)
        }
        deliver(req)
    }

    /** 멈춰 둔 답이 있으면 기다리지 않고 모두 붙인다 — 순서가 뒤바뀌지 않게. */
    private fun settleWaiting() = edit {
        if (it.waiting.isEmpty()) it.copy(paused = false)
        else it.copy(rows = ConsultTimeline.append(it.rows, it.waiting), waiting = emptyList(), chips = nextChips, paused = false)
    }

    private fun deliver(req: SendRequest) {
        saved[K_OUTBOX] = Outbox(req, failed = false).encode()
        edit { it.copy(sending = true, chips = emptyList(), typing = RoomUiState.Typing(), readKey = null) }
        head.waiting(null)
        viewModelScope.launch {
            when (val r = repo.send(roomId, req)) {
                is BitResult.Ok -> {
                    saved[K_OUTBOX] = null
                    edit { it.copy(rows = ConsultTimeline.confirm(it.rows, req.clientMsgId, r.value.userItem), readKey = req.clientMsgId) }
                    receive(r.value)
                }
                is BitResult.Fail -> sendFailed(req, r)
            }
        }
    }

    private suspend fun sendFailed(req: SendRequest, f: BitResult.Fail) {
        // 409 는 다시 보내도 같다 — 잠긴 카드면 방을 다시 읽고, 마감이면 말풍선 아래에 안내만 남긴다.
        saved[K_OUTBOX] = if (f.isStale || f.isClosed) null else Outbox(req, failed = true).encode()
        if (f.isStale) reloadQuietly()
        edit { c ->
            val others = c.rows.filterNot { it is ConsultRow.Local && it.key == req.clientMsgId }
            val rows = if (f.isStale) others else others + ConsultRow.Local(req, req.bubble, if (f.isClosed) LocalState.CLOSED else LocalState.FAILED, f.message)
            c.copy(rows = rows, sending = false, typing = null, paused = false, canSend = c.canSend && !f.isClosed)
        }
        head.answered(BitMood.SORRY, pop = false)
        // 네트워크 실패는 '전송 실패'가, 마감은 말풍선 아래 글이 알린다.
        if (f.message != null && !f.isClosed) _events.trySend(RoomEvent.Message(f.message))
    }

    // MARK: - 차례로 그리기

    private fun receive(reply: ConsultReply) {
        nextChips = reply.chips
        nextAction = reply.action
        edit {
            val rows = ConsultTimeline.replace(it.rows, reply.updated)
            it.copy(
                rows = rows, waiting = ConsultTimeline.unseen(rows, reply.items),
                chips = emptyList(), sending = false, working = false, typing = null,
            )
        }
        draw()
    }

    private fun draw() {
        drawJob?.cancel()
        drawJob = viewModelScope.launch {
            while (true) {
                val c = content ?: return@launch
                if (c.paused && c.waiting.isNotEmpty()) return@launch
                val next = c.waiting.firstOrNull() ?: break
                waitFor(next)
                edit { it.copy(rows = ConsultTimeline.append(it.rows, listOf(next)), waiting = it.waiting.drop(1), typing = null) }
            }
            edit { it.copy(chips = nextChips, paused = false, typing = null) }
            settleHead()
            nextChips = emptyList()
            if (nextAction == ReplyAction.OPEN_QUOTE) _events.trySend(RoomEvent.OpenQuote)
            nextAction = null
        }
    }

    /** 기다림이 끝났다 — 마지막 말이 비트의 것이면 그 표정으로 폴짝, 내 말이면 가만히. */
    private fun settleHead() {
        val last = (content?.rows?.lastOrNull() as? ConsultRow.Server)?.item?.takeIf { it !is ConsultItem.User }
        if (last == null) head.rest(ready = false) else head.answered(last.meta.mood ?: BitMood.IDLE)
    }

    /** 칸 하나를 기다린다 — 단계 줄이 있으면 시간을 나눠 하나씩. */
    private suspend fun waitFor(item: ConsultItem) {
        val meta = item.meta
        val steps = meta.steps
        head.waiting(meta.status)
        if (steps.isEmpty()) {
            edit { it.copy(typing = RoomUiState.Typing(meta.status)) }
            delay(meta.delayMs)
            return
        }
        for (n in 1..steps.size) {
            edit { it.copy(typing = RoomUiState.Typing(meta.status, steps.take(n))) }
            delay(meta.delayMs / steps.size)
        }
    }

    /** [멈춤] — 답을 기다리는 중이면 답이 와도 그리지 않고 [이어서 답 듣기]로 둔다. */
    fun stop() {
        if (content?.canStop != true) return
        drawJob?.cancel()
        edit { it.copy(paused = true, typing = null) }
        settleHead()
    }

    fun resume() {
        val c = content ?: return
        if (!c.paused) return
        edit { it.copy(paused = false, typing = RoomUiState.Typing().takeIf { _ -> it.sending }) }
        if (c.sending) head.waiting(null) else draw()
    }

    // MARK: - 정리 카드

    fun addSummary(item: ConsultItem.Summary) {
        if (content?.busy != false || item.state != SummaryState.OPEN) return
        work({ repo.addSummary(roomId, item.id) }) {
            _events.trySend(RoomEvent.NoteAdded)
            receive(it)
        }
    }

    fun openEdit(item: ConsultItem.Summary) {
        if (content?.busy != false || item.state != SummaryState.OPEN) return
        edit { it.copy(sheet = RoomSheet.Edit(item)) }
    }

    fun saveEdit(rows: List<NoteRow>, memo: String) {
        val sheet = content?.sheet as? RoomSheet.Edit ?: return
        if (sheet.saving) return
        edit { it.copy(sheet = sheet.copy(saving = true)) }
        val sent = rows.map { it.copy(value = it.value.trim().take(MAX_NOTE)) }
        viewModelScope.launch {
            when (val r = repo.editSummary(roomId, sheet.item.id, sent, memo.trim().take(MAX_NOTE))) {
                is BitResult.Ok -> edit { it.copy(rows = ConsultTimeline.replace(it.rows, listOf(r.value)), sheet = null) }
                is BitResult.Fail -> {
                    edit { it.copy(sheet = sheet.copy(saving = false)) }
                    if (r.isStale) reloadQuietly()
                    _events.trySend(RoomEvent.Message(r.message))
                }
            }
        }
    }

    // MARK: - 강사 · 학원

    fun openPerson(person: ConsultPerson) = edit { it.copy(sheet = RoomSheet.Person(person)) }

    /** [이 강사에게 요청] — 넣지 않은 정리가 있으면 먼저 묻고, 없으면 바로 보낸다. */
    fun requestPerson(person: ConsultPerson) {
        val c = content ?: return
        if (c.busy || person.requested) return
        val summary = ConsultTimeline.openSummary(c.rows)
        if (summary == null) sendRequest(person, RequestNote.NotAsked) else edit { it.copy(sheet = RoomSheet.RequestNote(person, summary)) }
    }

    /** 확인 창의 [함께 보내기] · [요청만 보내기]. */
    fun answerRequestNote(together: Boolean) {
        val sheet = content?.sheet as? RoomSheet.RequestNote ?: return
        sendRequest(sheet.person, if (together) RequestNote.Attach(sheet.summary.id) else RequestNote.Without)
    }

    private fun sendRequest(person: ConsultPerson, note: RequestNote) {
        if (content?.busy != false) return
        work({ repo.requestPerson(roomId, person.id, note) }) { reply ->
            edit { it.copy(sheet = null, rows = ConsultTimeline.lockOpenChoices(ConsultTimeline.markRequested(it.rows, person.id))) }
            reply.userItem?.let { u -> edit { it.copy(rows = ConsultTimeline.append(it.rows, listOf(u)), readKey = u.id) } }
            receive(reply)
        }
    }

    /** 말풍선 없는 요청 — 그동안 다른 버튼을 잠그고, 막히면 서버 글을 알린다. */
    private fun work(call: suspend () -> BitResult<ConsultReply>, onOk: (ConsultReply) -> Unit) {
        settleWaiting()
        edit { it.copy(working = true) }
        viewModelScope.launch {
            when (val r = call()) {
                is BitResult.Ok -> onOk(r.value)
                is BitResult.Fail -> {
                    if (r.isStale) reloadQuietly()
                    edit { it.copy(working = false) }
                    _events.trySend(RoomEvent.Message(r.message))
                }
            }
        }
    }

    // MARK: - 평가 · 기억

    /** 같은 것을 다시 누르면 취소. 실패하면 되돌린다. */
    fun rate(item: ConsultItem.Text, rating: Rating) {
        val next = rating.takeIf { it != item.rating }
        edit { it.copy(rows = ConsultTimeline.rate(it.rows, item.id, next)) }
        viewModelScope.launch {
            if (repo.rate(roomId, item.id, next) is BitResult.Fail) edit { it.copy(rows = ConsultTimeline.rate(it.rows, item.id, item.rating)) }
        }
    }

    fun openMemory() {
        if (content == null) return
        edit { it.copy(sheet = RoomSheet.Memory(MemoryBody.Loading)) }
        viewModelScope.launch {
            val body = when (val r = repo.memory(roomId)) {
                is BitResult.Ok -> MemoryBody.Content(r.value)
                is BitResult.Fail -> MemoryBody.Error(r.message)
            }
            edit { if (it.sheet is RoomSheet.Memory) it.copy(sheet = RoomSheet.Memory(body)) else it }
        }
    }

    /** 되돌릴 수 없으니 먼저 묻는다. */
    fun askClearMemory() {
        if (content?.busy == false) edit { it.copy(sheet = RoomSheet.ClearMemory) }
    }

    fun clearMemory() {
        if (content?.busy != false) return
        edit { it.copy(sheet = null, working = true) }
        viewModelScope.launch {
            when (val r = repo.clearMemory(roomId)) {
                is BitResult.Ok -> { saved[K_OUTBOX] = null; show(r.value) }
                is BitResult.Fail -> {
                    edit { it.copy(working = false) }
                    _events.trySend(RoomEvent.Message(r.message))
                }
            }
        }
    }

    fun closeSheet() = edit { it.copy(sheet = null) }

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        const val MAX_TEXT = 500
        const val MAX_NOTE = 300
        const val K_DRAFT = "bitConsult.draft"
        const val K_OUTBOX = "bitConsult.outbox"
    }
}
