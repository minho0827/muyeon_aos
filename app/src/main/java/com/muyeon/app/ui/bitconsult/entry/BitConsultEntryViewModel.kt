package com.muyeon.app.ui.bitconsult.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bitconsult.BitConsultRepository
import com.muyeon.app.ui.bitconsult.ConsultErrorCodes
import com.muyeon.app.ui.bitconsult.model.ConsultEntry
import com.muyeon.app.ui.bitconsult.model.PopupAction
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 입구 위에 뜨는 창 — 한 번에 하나. */
enum class EntryStage { NONE, POPUP, CONSENT }

/** [entry] 가 null 이면 비트 자리를 아예 그리지 않는다(꺼짐·실패·시간 초과). */
data class EntryUiState(
    val entry: ConsultEntry? = null,
    val stage: EntryStage = EntryStage.NONE,
    /** 시작하는 중 — 동의 버튼 잠금. */
    val starting: Boolean = false,
    /** 상담 방을 여는 중 — 버튼 연타로 방이 두 번 열리지 않게. 돌아오면 풀린다. */
    val opening: Boolean = false,
    val removing: Boolean = false,
)

sealed interface EntryEvent {
    data class OpenRoom(val conversationId: Int) : EntryEvent
    data object NoteRemoved : EntryEvent
    /** null = 서버 글이 없음(네트워크). */
    data class Message(val text: String?) : EntryEvent
}

/**
 * ★ 2026-12-25 비트 상담 입구 — 완료 화면 · 요청 상세가 같이 쓴다. 요청 하나에 하나(parametersOf(quoteId)).
 *   입구를 못 받아도(실패·5초) 조용히 숨긴다 — 원래 화면은 그대로다.
 */
class BitConsultEntryViewModel(
    private val quoteId: Int,
    private val repo: BitConsultRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(EntryUiState())
    val state: StateFlow<EntryUiState> = _state.asStateFlow()

    private val _events = Channel<EntryEvent>(Channel.BUFFERED)
    val events: Flow<EntryEvent> = _events.receiveAsFlow()

    private var popupTimerStarted = false
    private var popupDue = false
    private var popupHeld = false
    private var popupDone = false

    init { load() }

    private fun load() {
        if (quoteId <= 0) return
        // 네트워크 호출은 취소가 바로 듣지 않으므로 따로 돌리고, 기다리는 쪽만 5초에 끊는다.
        val call = viewModelScope.async { repo.entry(quoteId) }
        viewModelScope.launch {
            val result = withTimeoutOrNull(ENTRY_TIMEOUT_MS) { call.await() }
            val entry = (result as? BitResult.Ok)?.value ?: return@launch
            _state.update { it.copy(entry = entry.takeIf { e -> e.enabled }) }
            maybeShowPopup()
        }
    }

    // MARK: - 팝업(완료 화면만)

    /** 완료 화면이 떴다 — 1초 뒤 팝업. */
    fun onScreenShown() {
        if (popupTimerStarted) return
        popupTimerStarted = true
        viewModelScope.launch {
            delay(POPUP_DELAY_MS)
            popupDue = true
            maybeShowPopup()
        }
    }

    /** 다른 창(알림 허용)이 떠 있는 동안은 미룬다. */
    fun holdPopup(held: Boolean) {
        popupHeld = held
        maybeShowPopup()
    }

    private fun maybeShowPopup() {
        val s = _state.value
        if (!popupDue || popupHeld || popupDone || s.entry?.popup == null || s.stage != EntryStage.NONE || s.opening) return
        popupDone = true
        _state.update { it.copy(stage = EntryStage.POPUP) }
        report(PopupAction.SHOWN)
    }

    fun popupLater() {
        if (_state.value.stage != EntryStage.POPUP) return
        _state.update { it.copy(stage = EntryStage.NONE) }
        report(PopupAction.LATER)
    }

    fun popupYes() {
        if (_state.value.stage != EntryStage.POPUP) return
        _state.update { it.copy(stage = EntryStage.NONE) }
        report(PopupAction.YES)
        open()
    }

    private fun report(action: PopupAction) {
        viewModelScope.launch { repo.popup(quoteId, action) }
    }

    // MARK: - 열기

    /** [비트와 상담하기] — 이미 상담이 있으면 바로 방, 처음이면 동의 창. */
    fun open() {
        val s = _state.value
        val entry = s.entry ?: return
        if (s.opening || s.stage != EntryStage.NONE) return
        if (entry.conversationId != null) openRoom(entry.conversationId)
        else if (entry.consent != null) _state.update { it.copy(stage = EntryStage.CONSENT) }
    }

    fun dismissConsent() {
        if (_state.value.starting) return
        _state.update { if (it.stage == EntryStage.CONSENT) it.copy(stage = EntryStage.NONE) else it }
    }

    fun agree() {
        val s = _state.value
        if (s.stage != EntryStage.CONSENT || s.starting) return
        _state.update { it.copy(starting = true) }
        viewModelScope.launch {
            when (val r = repo.start(quoteId)) {
                is BitResult.Ok -> {
                    _state.update { it.copy(starting = false, stage = EntryStage.NONE, entry = it.entry?.copy(conversationId = r.value.id)) }
                    openRoom(r.value.id)
                }
                is BitResult.Fail -> {
                    val off = r.code == ConsultErrorCodes.DISABLED
                    _state.update { it.copy(starting = false, stage = if (off) EntryStage.NONE else it.stage, entry = it.entry.takeUnless { off }) }
                    _events.trySend(EntryEvent.Message(r.message))
                }
            }
        }
    }

    private fun openRoom(id: Int) {
        _state.update { it.copy(opening = true) }
        _events.trySend(EntryEvent.OpenRoom(id))
    }

    /** 방에서 돌아왔다 — 버튼 글('비트 상담 이어하기')·정리를 다시 받는다. 실패하면 보던 것 그대로. */
    fun onReturned() {
        _state.update { it.copy(opening = false) }
        load()
    }

    // MARK: - 견적서에서 빼기

    fun removeNote() {
        if (_state.value.removing) return
        _state.update { it.copy(removing = true) }
        viewModelScope.launch {
            val r = repo.removeNote(quoteId)
            _state.update { it.copy(removing = false, entry = if (r is BitResult.Ok) it.entry?.copy(note = null) else it.entry) }
            _events.trySend(if (r is BitResult.Fail) EntryEvent.Message(r.message) else EntryEvent.NoteRemoved)
        }
    }

    companion object {
        const val ENTRY_TIMEOUT_MS = 5_000L
        const val POPUP_DELAY_MS = 1_000L
    }
}
