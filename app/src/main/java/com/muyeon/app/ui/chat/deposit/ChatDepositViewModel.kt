package com.muyeon.app.ui.chat.deposit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositRefundPreview
import com.muyeon.domain.model.deposit.DepositRules
import com.muyeon.domain.repository.LessonDepositRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-14 채팅방 예약금 동작 — 설정 시트(강사) · 예약금 요청(학생) · 요청 취소(강사) · 결제 뒤 취소(학생).
 *   방 상세(deposit)는 ChatRoomViewModel 이 들고, 여기는 버튼 동작과 시트 상태만 든다.
 *   시트 열림·고른 금액·동의 체크·확인 창은 SavedStateHandle — 회전·프로세스 종료 뒤에도 그대로.
 *   요청 중([busy])에는 같은 동작을 다시 받지 않는다(연타 방지). 끝나면 [events] 로 결과(방 새로 고침·토스트)를 한 번 알린다.
 */
class ChatDepositViewModel(
    val roomId: Int,
    private val saved: SavedStateHandle,
    private val repo: LessonDepositRepository,
) : ViewModel() {

    private val _sheet = MutableStateFlow<DepositSheetUiState?>(null)
    /** null = 시트 닫힘. */
    val sheet: StateFlow<DepositSheetUiState?> = _sheet.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _confirm = MutableStateFlow(restoreConfirm())
    /** 열려 있는 확인 창. */
    val confirm: StateFlow<DepositConfirm?> = _confirm.asStateFlow()

    private val _events = MutableSharedFlow<DepositEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<DepositEvent> = _events.asSharedFlow()

    init {
        // 프로세스가 죽었다 살아나도 시트를 다시 연다(고른 금액·동의는 saved 에 남아 있다).
        if (saved.get<Boolean>(KEY_SHEET) == true) loadOptions()
    }

    // ── 설정 시트(강사) ──

    fun openSheet() {
        if (_sheet.value != null) return
        saved[KEY_SHEET] = true
        loadOptions()
    }

    fun closeSheet() {
        if ((_sheet.value as? DepositSheetUiState.Content)?.sending == true) return
        saved[KEY_SHEET] = false
        saved.remove<Int>(KEY_AMOUNT)
        saved.remove<Boolean>(KEY_CONSENT)
        _sheet.value = null
    }

    fun retryOptions() {
        if (_sheet.value is DepositSheetUiState.Loading) return
        loadOptions()
    }

    fun pick(amount: Int) {
        val c = _sheet.value as? DepositSheetUiState.Content ?: return
        if (c.sending || amount !in c.options.choices) return
        saved[KEY_AMOUNT] = amount
        _sheet.value = c.copy(selected = amount)
    }

    fun toggleConsent(checked: Boolean) {
        val c = _sheet.value as? DepositSheetUiState.Content ?: return
        if (c.sending) return
        saved[KEY_CONSENT] = checked
        _sheet.value = c.copy(consentChecked = checked)
    }

    /** 보내기 — 동의가 필요하면 POST consent 먼저, 그다음 POST /lesson-deposits. 428 이면 동의 줄을 다시 보인다. */
    fun send() {
        val c = _sheet.value as? DepositSheetUiState.Content ?: return
        val amount = c.selected ?: return
        if (!c.canSend) return
        _sheet.value = c.copy(sending = true)
        viewModelScope.launch {
            if (c.consentRequired) {
                val r = repo.consent()
                if (r is ApiResult.Error) {
                    _sheet.update { (it as? DepositSheetUiState.Content)?.copy(sending = false) ?: it }
                    _events.emit(DepositEvent.Message(text = r.message))
                    return@launch
                }
            }
            when (val r = repo.setDeposit(roomId, amount)) {
                is ApiResult.Success -> {
                    saved[KEY_SHEET] = false
                    saved.remove<Int>(KEY_AMOUNT)
                    saved.remove<Boolean>(KEY_CONSENT)
                    _sheet.value = null
                    _events.emit(DepositEvent.Changed(R.string.deposit_set_done))
                }
                is ApiResult.Error -> {
                    val again = r.code == DepositRules.ERR_CONSENT_REQUIRED
                    if (again) saved[KEY_CONSENT] = false
                    _sheet.update { s ->
                        (s as? DepositSheetUiState.Content)?.copy(
                            sending = false,
                            consentRequired = s.consentRequired || again,
                            consentChecked = if (again) false else s.consentChecked,
                        ) ?: s
                    }
                    _events.emit(DepositEvent.Message(text = r.message))
                }
            }
        }
    }

    private fun loadOptions() {
        _sheet.value = DepositSheetUiState.Loading
        viewModelScope.launch {
            when (val r = repo.options(roomId)) {
                is ApiResult.Success -> _sheet.value = contentOf(r.data)
                is ApiResult.Error -> _sheet.value = DepositSheetUiState.Error(r.message)
            }
        }
    }

    private fun contentOf(o: DepositOptions): DepositSheetUiState {
        if (o.choices.isEmpty()) return DepositSheetUiState.Empty
        val keep = saved.get<Int>(KEY_AMOUNT)?.takeIf { it in o.choices }
        return DepositSheetUiState.Content(
            options = o,
            selected = keep,
            consentRequired = o.consentRequired,
            consentChecked = saved.get<Boolean>(KEY_CONSENT) == true,
        )
    }

    // ── 학생: 예약금 요청 ──

    fun ask() = act { repo.ask(roomId) to R.string.deposit_ask_done }

    // ── 확인 창(요청 취소 · 결제 뒤 취소) ──

    fun askCancelRequest(depositId: Int) = showConfirm(DepositConfirm.CancelRequest(depositId))

    fun askStudentCancel(depositId: Int, preview: DepositRefundPreview?) =
        showConfirm(DepositConfirm.StudentCancel(depositId, preview?.refundAmount, preview?.reason))

    fun dismissConfirm() {
        saved.remove<String>(KEY_CONFIRM)
        _confirm.value = null
    }

    fun confirmCurrent() {
        val c = _confirm.value ?: return
        dismissConfirm()
        when (c) {
            is DepositConfirm.CancelRequest -> act { repo.cancelRequest(c.depositId) to R.string.deposit_cancel_request_done }
            is DepositConfirm.StudentCancel -> act { repo.studentCancel(c.depositId) to R.string.deposit_student_cancel_done }
        }
    }

    private fun showConfirm(c: DepositConfirm) {
        if (_busy.value || _confirm.value != null) return
        saved[KEY_CONFIRM] = c.encode()
        _confirm.value = c
    }

    private fun restoreConfirm(): DepositConfirm? = DepositConfirm.decode(saved.get<String>(KEY_CONFIRM))

    /** 결제 창이 닫힘(결제했든 실패·닫음이든) — 방을 다시 읽게 한다. 결제됐으면 '레슨이 확정됐어요'. */
    fun onPaymentClosed(paid: Boolean) {
        viewModelScope.launch { _events.emit(DepositEvent.Changed(if (paid) R.string.deposit_paid_done else null)) }
    }

    private fun act(call: suspend () -> Pair<ApiResult<Unit>, Int>) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val (r, done) = call()
            _busy.value = false
            when (r) {
                is ApiResult.Success -> _events.emit(DepositEvent.Changed(done))
                // 실패해도 방 상태가 바뀌었을 수 있다(DEPOSIT_CHANGED 등) — 문구를 보이고 방을 다시 읽는다.
                is ApiResult.Error -> {
                    _events.emit(DepositEvent.Message(text = r.message))
                    _events.emit(DepositEvent.Changed(null))
                }
            }
        }
    }

    companion object {
        const val KEY_SHEET = "deposit.sheet"
        const val KEY_AMOUNT = "deposit.amount"
        const val KEY_CONSENT = "deposit.consent"
        const val KEY_CONFIRM = "deposit.confirm"
    }
}

/** 설정 시트 4상태 — 상태마다 따로 그린다(DepositSettingSheet). */
sealed interface DepositSheetUiState {
    data object Loading : DepositSheetUiState
    data class Content(
        val options: DepositOptions,
        val selected: Int?,
        val consentRequired: Boolean,
        val consentChecked: Boolean,
        val sending: Boolean = false,
    ) : DepositSheetUiState {
        val canSend: Boolean get() = selected != null && !sending && (!consentRequired || consentChecked)
    }
    /** 고를 수 있는 금액이 없다. */
    data object Empty : DepositSheetUiState
    data class Error(val message: String?) : DepositSheetUiState
}

/** 확인 창 — SavedStateHandle 에 글자로 남긴다. */
sealed interface DepositConfirm {
    data class CancelRequest(val depositId: Int) : DepositConfirm
    data class StudentCancel(val depositId: Int, val refundAmount: Int?, val reason: String?) : DepositConfirm

    fun encode(): String = when (this) {
        is CancelRequest -> "C|$depositId"
        is StudentCancel -> "S|$depositId|${refundAmount ?: ""}|${reason.orEmpty()}"
    }

    companion object {
        fun decode(raw: String?): DepositConfirm? {
            val p = raw?.split('|', limit = 4) ?: return null
            val id = p.getOrNull(1)?.toIntOrNull() ?: return null
            return when (p[0]) {
                "C" -> CancelRequest(id)
                "S" -> StudentCancel(id, p.getOrNull(2)?.toIntOrNull(), p.getOrNull(3)?.takeIf { it.isNotEmpty() })
                else -> null
            }
        }
    }
}

/** 한 번만 처리할 결과. */
sealed interface DepositEvent {
    /** 서버 상태가 바뀌었다 — 방을 다시 읽는다. [doneRes] 가 있으면 토스트. */
    data class Changed(val doneRes: Int?) : DepositEvent
    data class Message(val text: String) : DepositEvent
}
