package com.muyeon.app.ui.bit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** 화면이 한 번만 처리하는 일. */
sealed interface BitEvent {
    data class Finish(val outcome: BitRefineOutcome) : BitEvent
    /** 429 CONSULT_DAILY_LIMIT — 토스트 `오늘 비트 사용 끝`. */
    data object DailyLimit : BitEvent
}

/**
 * ★ 2026-12-15 비트 다듬기 화면 — 인자(위저드가 넘긴 글·답)는 Activity extra → SavedStateHandle.
 *   clientRefineId·refineId·기타 입력·나가기 팝업을 SavedStateHandle 에 둬 회전·프로세스 종료 뒤
 *   GET /refine/:id 로 이어 간다(refineId 가 아직 없으면 같은 clientRefineId 로 다시 시작 = 서버가 같은 refine).
 *   요청 중에는 칩·하단 버튼·팝업 버튼을 다시 받지 않는다(연타 방지).
 */
class BitRefineViewModel(
    private val saved: SavedStateHandle,
    private val repo: BitRefineRepository,
) : ViewModel() {

    private val categoryId: String = saved[BitRefineKeys.CATEGORY] ?: ""
    private val questionSetId: Int? = saved.get<Int>(BitRefineKeys.SET_ID)?.takeIf { it > 0 }
    private val targetTeacherId: String? = saved.get<String>(BitRefineKeys.TEACHER)?.takeIf { it.isNotEmpty() }
    private val requesterType: String = saved[BitRefineKeys.REQUESTER] ?: "GENERAL"
    private val answersJson: String = saved[BitRefineKeys.ANSWERS] ?: "[]"
    val originalText: String = saved[BitRefineKeys.TEXT] ?: ""

    private var clientRefineId: String
        get() = saved.get<String>(K_CLIENT) ?: UUID.randomUUID().toString().also { saved[K_CLIENT] = it }
        set(v) { saved[K_CLIENT] = v }

    /** 서버 refine 번호 — 시작 응답을 받으면 저장. 이어서(resume) 열면 처음부터 있다. */
    var refineId: Int?
        get() = saved.get<Int>(K_REFINE)?.takeIf { it > 0 } ?: saved.get<Int>(BitRefineKeys.RESUME_ID)?.takeIf { it > 0 }
        private set(v) {
            saved[K_REFINE] = v ?: -1
            if (v == null) saved[BitRefineKeys.RESUME_ID] = -1
        }

    private val _state = MutableStateFlow(BitScreenUi(BitRefineReducer.loading(originalText), askExit = saved.get<Boolean>(K_EXIT) == true))
    val state: StateFlow<BitScreenUi> = _state.asStateFlow()

    /** 한 번만 처리 — 화면이 멈춰 있을 때(백그라운드) 생긴 결과도 돌아오면 받도록 Channel 에 쌓는다. */
    private val _events = Channel<BitEvent>(Channel.BUFFERED)
    val events: Flow<BitEvent> = _events.receiveAsFlow()

    /** 기타(직접 입력) 칸 — 회전·프로세스 종료 뒤 그대로. */
    private val _otherText = MutableStateFlow(saved.get<String>(K_OTHER) ?: "")
    val otherText: StateFlow<String> = _otherText.asStateFlow()

    /** [다시 시도] 가 되풀이할 일. */
    private sealed interface Op {
        data object Start : Op
        data object Load : Op
        data class Answer(val questionKey: String, val optionIds: List<String>, val otherText: String?) : Op
        data object Compose : Op
    }
    private var lastOp: Op = Op.Start
    private var finished = false

    init {
        if (refineId != null) load() else start()
    }

    // MARK: - 받기

    private fun start() {
        lastOp = Op.Start
        _state.update { it.copy(ui = BitRefineReducer.loading(originalText)) }
        viewModelScope.launch {
            val req = RefineStartRequest(
                clientRefineId = clientRefineId,
                categoryId = categoryId,
                questionSetId = questionSetId,
                targetTeacherId = targetTeacherId,
                direct = targetTeacherId != null,
                requesterType = requesterType,
                questionId = BitDetailRules.DETAIL_QID,
                answersJson = answersJson,
                text = originalText,
            )
            handle(repo.start(req), Op.Start)
        }
    }

    private fun load() {
        val id = refineId ?: return start()
        lastOp = Op.Load
        _state.update { it.copy(ui = BitRefineReducer.loading(originalText)) }
        viewModelScope.launch { handle(repo.load(id), Op.Load) }
    }

    private fun handle(r: BitResult<RefineState>, op: Op) {
        when (r) {
            is BitResult.Ok -> {
                refineId = r.value.refineId
                val ui = BitRefineReducer.reduce(originalText, r.value)
                // 서버 FAILED(AI 오류) 뒤 [다시 시도] 는 새로 시작(같은 clientRefineId 면 같은 실패가 돌아온다).
                lastOp = if (r.value.status == RefineStatus.FAILED) Op.Start.also { clientRefineId = UUID.randomUUID().toString(); refineId = null } else op
                _state.update { it.copy(ui = ui) }
            }
            is BitResult.Fail -> fail(r, op)
        }
    }

    private fun fail(f: BitResult.Fail, op: Op) {
        when {
            f.code == BitErrorCodes.DISABLED || f.status == 503 -> finish(BitRefineOutcome.Disabled)
            f.code == BitErrorCodes.DAILY_LIMIT || f.status == 429 -> {
                _events.trySend(BitEvent.DailyLimit)
                finish(BitRefineOutcome.Keep(refineId))
            }
            f.code == BitErrorCodes.NOT_FOUND || (f.status == 404 && refineId != null) -> {
                if (op == Op.Load) {
                    // 이어서 열었는데 없어졌다 — 새로 시작.
                    refineId = null
                    clientRefineId = UUID.randomUUID().toString()
                    start()
                } else finish(BitRefineOutcome.Discard)
            }
            (f.code == BitErrorCodes.CLOSED || f.status == 409) && refineId != null && op != Op.Load -> load()
            else -> {
                lastOp = op
                _state.update { it.copy(ui = BitRefineUiState.Error(BitRefineReducer.rowsOf(it.ui)), working = false) }
            }
        }
    }

    // MARK: - 답하기

    fun choose(optionId: String) {
        val s = _state.value
        val asking = s.ui as? BitRefineUiState.Asking ?: return
        if (s.busy || s.askExit) return
        if (asking.question.options.none { it.id == optionId }) return
        send(asking, listOf(optionId), null)
    }

    fun setOtherText(text: String) {
        val v = BitDetailRules.clamp(text)
        _otherText.value = v
        saved[K_OTHER] = v
    }

    fun sendOther() {
        val s = _state.value
        val asking = s.ui as? BitRefineUiState.Asking ?: return
        val text = _otherText.value.trim()
        if (s.busy || s.askExit || !asking.question.allowOther || text.isEmpty()) return
        setOtherText("")
        send(asking, emptyList(), text)
    }

    private fun send(asking: BitRefineUiState.Asking, optionIds: List<String>, other: String?) {
        val id = refineId ?: return
        val q = asking.question
        _state.update { it.copy(ui = BitRefineReducer.sending(asking, optionIds, other)) }
        val op = Op.Answer(q.questionKey, optionIds, other)
        lastOp = op
        viewModelScope.launch { handle(repo.answer(id, q.questionKey, optionIds, other), op) }
    }

    fun retry() {
        val s = _state.value
        if (s.ui !is BitRefineUiState.Error || s.working) return
        when (val op = lastOp) {
            Op.Start -> start()
            Op.Load -> load()
            Op.Compose -> saveAsIs()
            is Op.Answer -> {
                val id = refineId ?: return start()
                _state.update { it.copy(ui = BitRefineReducer.loading(originalText).copy(rows = BitRefineReducer.rowsOf(s.ui) + BitRow.Typing())) }
                viewModelScope.launch { handle(repo.answer(id, op.questionKey, op.optionIds, op.otherText), op) }
            }
        }
    }

    // MARK: - 하단 · 결과

    /** 하단 [이대로 저장] — compose(AI 없음) 글로 칸을 채우고 돌아간다(보내지 않음). refine 이 아직 없으면(시작 실패) 닫고 원래 글 그대로. */
    fun saveAsIs() {
        val s = _state.value
        if (s.working || s.askExit || finished) return
        if (s.ui is BitRefineUiState.Asking && s.ui.sending) return
        val id = refineId ?: return finish(BitRefineOutcome.Keep(null))
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            when (val r = repo.compose(id)) {
                is BitResult.Ok -> finish(BitRefineOutcome.Fill(BitDetailRules.clamp(r.value), id))
                is BitResult.Fail -> {
                    _state.update { it.copy(working = false) }
                    fail(r, Op.Compose)
                }
            }
        }
    }

    /** Done → [이 글로 채우기]. */
    fun fillResult() {
        val s = _state.value
        val done = s.ui as? BitRefineUiState.Done ?: return
        if (s.working || s.askExit) return
        finish(BitRefineOutcome.Fill(BitDetailRules.clamp(done.resultText), refineId))
    }

    // MARK: - 나가기(버튼·제스처·시스템 백)

    fun requestExit() {
        if (finished) return
        saved[K_EXIT] = true
        _state.update { it.copy(askExit = true) }
    }

    fun cancelExit() {
        saved[K_EXIT] = false
        _state.update { it.copy(askExit = false) }
    }

    /** 나가기 — 원래 글 그대로, refineId 유지(다시 누르면 이어서). */
    fun keepAndExit() {
        if (_state.value.working) return
        cancelExit()
        finish(BitRefineOutcome.Keep(refineId))
    }

    /** 삭제하고 나가기 — discard 후 복귀(실패해도 위저드는 refineId 를 버린다). */
    fun deleteAndExit() {
        if (_state.value.working || finished) return
        cancelExit()
        val id = refineId ?: return finish(BitRefineOutcome.Discard)
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            val r = repo.discard(id)
            // 서버가 비트를 껐다(503 CONSULT_DISABLED) — 닫고 이번 위저드에선 버튼도 숨긴다.
            val off = r is BitResult.Fail && (r.code == BitErrorCodes.DISABLED || r.status == 503)
            finish(if (off) BitRefineOutcome.Disabled else BitRefineOutcome.Discard)
        }
    }

    private fun finish(outcome: BitRefineOutcome) {
        if (finished) return
        finished = true
        _state.update { it.copy(working = true) }
        _events.trySend(BitEvent.Finish(outcome))
    }

    private companion object {
        const val K_CLIENT = "bit.clientRefineId"
        const val K_REFINE = "bit.refineId"
        const val K_EXIT = "bit.askExit"
        const val K_OTHER = "bit.otherText"
    }
}
