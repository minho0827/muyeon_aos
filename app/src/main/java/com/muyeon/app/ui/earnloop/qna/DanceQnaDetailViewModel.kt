package com.muyeon.app.ui.earnloop.qna

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.earnloop.DanceQnaRepository
import com.muyeon.app.ui.earnloop.QnaAnswer
import com.muyeon.app.ui.earnloop.QnaDetail
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 신고 · 지우기 대상 — QUESTION | ANSWER. */
data class QnaTarget(val type: String, val id: Int)

data class QnaDetailUi(
    val content: PointsUiState<QnaDetail> = PointsUiState.Loading,
    val refreshing: Boolean = false,
    /** 채택 확인 팝업에 띄운 답변. */
    val adoptAsk: QnaAnswer? = null,
    val reportAsk: QnaTarget? = null,
    val deleteAsk: QnaTarget? = null,
    /** 보내는 중 — 버튼을 모두 막는다. */
    val busy: Boolean = false,
)

sealed interface QnaDetailEvent {
    data class Toast(val res: Int, val arg: String? = null) : QnaDetailEvent
    data class Message(val text: String) : QnaDetailEvent
    /** 질문을 지웠다 — 목록에서 그 줄을 빼고 닫는다. */
    data class Deleted(val id: Int) : QnaDetailEvent
}

/**
 * ★ 2026-12-17 무용 질문 상세 — 질문 · 답변 · [채택](질문한 사람) · [신고] · [삭제] · [이 강사에게 레슨 요청].
 *   채택 · 답변 지우기 · 신고 뒤 다시 받는다. [changed] 는 목록에 알릴 일(답변 수 · 상태가 바뀜).
 */
class DanceQnaDetailViewModel(private val id: Int, private val repo: DanceQnaRepository) : ViewModel() {
    private val _state = MutableStateFlow(QnaDetailUi())
    val state: StateFlow<QnaDetailUi> = _state.asStateFlow()
    private val _events = MutableSharedFlow<QnaDetailEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<QnaDetailEvent> = _events.asSharedFlow()
    var changed = false
        private set

    init { load() }

    fun load() { viewModelScope.launch { fetch(pull = false) } }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { fetch(pull = true); _state.update { it.copy(refreshing = false) } }
    }

    /** 답변을 쓰고 돌아왔다. */
    fun answered() { changed = true; viewModelScope.launch { fetch(pull = true) } }

    fun askAdopt(a: QnaAnswer) { if (!_state.value.busy) _state.update { it.copy(adoptAsk = a) } }
    fun askReport(t: QnaTarget) { if (!_state.value.busy) _state.update { it.copy(reportAsk = t) } }
    fun askDelete(t: QnaTarget) { if (!_state.value.busy) _state.update { it.copy(deleteAsk = t) } }
    fun dismiss() { _state.update { it.copy(adoptAsk = null, reportAsk = null, deleteAsk = null) } }

    /** ⚠️ 팝업 버튼은 dismiss 가 먼저 돈다 — 대상은 화면에서 잡아 넘긴다. */
    fun adopt(a: QnaAnswer) {
        if (_state.value.busy) return
        _state.update { it.copy(adoptAsk = null, busy = true) }
        viewModelScope.launch {
            repo.adopt(id, a.id).onSuccess { r ->
                changed = true
                when {
                    r.status == STATUS_ROLE -> emit(QnaDetailEvent.Toast(R.string.qna_adopted_role))
                    r.status == STATUS_UNVERIFIED -> emit(QnaDetailEvent.Toast(R.string.qna_adopted_unverified))
                    r.status == "ok" && r.amount > 0 -> emit(QnaDetailEvent.Toast(R.string.qna_adopt_ok, com.muyeon.app.ui.points.PointsFormat.number(r.amount)))
                    // 0P(답변자가 승인된 강사·무용수가 아님 · 질문자 본인 인증 전 등) — 서버가 준 까닭 한 줄.
                    r.note != null -> emit(QnaDetailEvent.Toast(R.string.qna_adopt_note, r.note))
                    else -> emit(QnaDetailEvent.Toast(R.string.qna_adopt_plain))
                }
                fetch(pull = true)
            }.onFailure { fail(it) }
            _state.update { it.copy(busy = false) }
        }
    }

    fun report(reason: String) {
        val t = _state.value.reportAsk ?: return
        if (_state.value.busy) return
        _state.update { it.copy(reportAsk = null, busy = true) }
        viewModelScope.launch {
            repo.report(t.type, t.id, reason).onSuccess { hidden ->
                emit(QnaDetailEvent.Toast(R.string.qna_reported))
                if (hidden) { changed = true; fetch(pull = true) }
            }.onFailure { fail(it) }
            _state.update { it.copy(busy = false) }
        }
    }

    fun delete(t: QnaTarget) {
        if (_state.value.busy) return
        _state.update { it.copy(deleteAsk = null, busy = true) }
        viewModelScope.launch {
            val r = if (t.type == TYPE_QUESTION) repo.deleteQuestion(t.id) else repo.deleteAnswer(t.id)
            r.onSuccess {
                if (t.type == TYPE_QUESTION) emit(QnaDetailEvent.Deleted(t.id))
                else {
                    changed = true
                    emit(QnaDetailEvent.Toast(R.string.qna_deleted))
                    // 그 답변만 뺀다(다시 받기 전에도 화면이 바로 맞게).
                    _state.update { st ->
                        val c = st.content as? PointsUiState.Content ?: return@update st
                        st.copy(content = PointsUiState.Content(c.data.copy(answers = c.data.answers.filterNot { it.id == t.id }, myAnswerId = null)))
                    }
                    fetch(pull = true)
                }
            }.onFailure { fail(it) }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun fail(e: Throwable) {
        val err = e as? ApiMessageError
        if (err?.status == 429) emit(QnaDetailEvent.Toast(R.string.qna_too_many)) else emit(QnaDetailEvent.Message(e.message.orEmpty()))
    }

    private fun emit(e: QnaDetailEvent) { _events.tryEmit(e) }

    private suspend fun fetch(pull: Boolean) {
        val had = _state.value.content as? PointsUiState.Content
        if (!pull || had == null) _state.update { it.copy(content = PointsUiState.Loading) }
        repo.detail(id).onSuccess { d -> _state.update { it.copy(content = PointsUiState.Content(d)) } }
            .onFailure { e -> _state.update { if (pull && had != null) it else it.copy(content = PointsUiState.Error(e.message)) } }
    }

    companion object {
        /** 채택 보상 0P 상태 — 답변자가 강사·무용수 아님 · 질문자 본인 인증 전. */
        const val STATUS_ROLE = "answerer_role"
        const val STATUS_UNVERIFIED = "asker_unverified"
        const val TYPE_QUESTION = "QUESTION"
        const val TYPE_ANSWER = "ANSWER"
    }
}
