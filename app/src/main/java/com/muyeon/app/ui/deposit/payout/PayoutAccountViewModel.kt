package com.muyeon.app.ui.deposit.payout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.deposit.DepositRules
import com.muyeon.domain.model.deposit.PayoutAccountInput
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
 * ★ 2026-12-14 강사 정산 계좌 — GET·PUT /me/payout-account. 글쓰기 화면 규칙:
 *   - 칸 값·나가기 팝업은 SavedStateHandle(회전·프로세스 종료 뒤 그대로).
 *   - 나가기 = 쓰던 내용을 기기에 남김(다음에 열면 이어서) · 삭제하고 나가기 = 지움 · 저장 성공 = 지움.
 *   - 저장 중에는 다시 받지 않는다(연타 방지). 503 PAYOUT_KEY_MISSING 은 "잠시 후 다시 시도해 주세요".
 */
class PayoutAccountViewModel(
    private val saved: SavedStateHandle,
    private val repo: LessonDepositRepository,
    private val tokens: TokenStore,
    private val drafts: PayoutDraftStore,
) : ViewModel() {

    private val _state = MutableStateFlow(
        PayoutAccountScreenUi(
            form = PayoutForm(saved[K_BANK] ?: "", saved[K_NUMBER] ?: "", saved[K_HOLDER] ?: ""),
            askExit = saved.get<Boolean>(K_EXIT) == true,
        ),
    )
    val state: StateFlow<PayoutAccountScreenUi> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PayoutEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PayoutEvent> = _events.asSharedFlow()

    /** 처음 받기를 시작했나(받는 중 [load] 를 다시 부르지 않게). init 보다 먼저 있어야 한다. */
    private var loaded = false

    init { load() }

    fun load() {
        if (_state.value.ui is PayoutAccountUiState.Loading && loaded) return
        loaded = true
        _state.update { it.copy(ui = PayoutAccountUiState.Loading) }
        viewModelScope.launch {
            when (val r = repo.payoutAccount()) {
                is ApiResult.Success -> {
                    val a = r.data
                    val base = if (a.registered) PayoutForm(a.bankCode.orEmpty(), "", a.holderName.orEmpty()) else PayoutForm()
                    // 처음 여는 것이면(살아난 값 없음) 기기에 남긴 쓰던 내용 → 없으면 서버 값.
                    val restored = saved.get<Boolean>(K_INIT) == true
                    val form = if (restored) _state.value.form else drafts.read(tokens.myUserId()) ?: base
                    saved[K_INIT] = true
                    setForm(form)
                    _state.update { it.copy(ui = if (a.registered) PayoutAccountUiState.Content(a) else PayoutAccountUiState.Empty, baseline = base) }
                }
                is ApiResult.Error -> _state.update { it.copy(ui = PayoutAccountUiState.Error(r.message)) }
            }
        }
    }

    fun pickBank(code: String) { setForm(_state.value.form.copy(bankCode = code)); showBankSheet(false) }
    fun showBankSheet(show: Boolean) { if (!_state.value.saving) _state.update { it.copy(bankSheet = show) } }

    /** 숫자·하이픈·띄어쓰기만 받는다(서버와 같다). */
    fun onNumber(v: String) {
        val clean = v.filter { it.isDigit() || it == '-' || it == ' ' }.take(MAX_NUMBER)
        setForm(_state.value.form.copy(accountNumber = clean))
    }

    fun onHolder(v: String) = setForm(_state.value.form.copy(holderName = v.take(MAX_HOLDER)))

    val canSave: Boolean
        get() {
            val s = _state.value
            return !s.saving && DepositRules.payoutInputValid(DepositRules.bankOf(s.form.bankCode), s.form.accountNumber, s.form.holderName)
        }

    fun save() {
        val s = _state.value
        val bank = DepositRules.bankOf(s.form.bankCode) ?: return
        if (!canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val r = repo.savePayoutAccount(
                PayoutAccountInput(bank.code, bank.name, DepositRules.accountDigits(s.form.accountNumber), s.form.holderName.trim()),
            )
            _state.update { it.copy(saving = false) }
            when (r) {
                is ApiResult.Success -> {
                    drafts.write(tokens.myUserId(), null)
                    val base = PayoutForm(r.data.bankCode.orEmpty(), "", r.data.holderName.orEmpty())
                    setForm(base)
                    _state.update { it.copy(ui = PayoutAccountUiState.Content(r.data), baseline = base) }
                    _events.emit(PayoutEvent.Saved)
                }
                is ApiResult.Error -> _events.emit(
                    if (r.code == DepositRules.ERR_PAYOUT_KEY_MISSING) PayoutEvent.Message(null, R.string.payout_key_missing)
                    else PayoutEvent.Message(r.message),
                )
            }
        }
    }

    // ── 나가기 ──

    /** 뒤로(위 바·시스템 뒤로·제스처). 쓰던 게 있으면 팝업을 띄우고 false. 그냥 나가도 되면 true. */
    fun requestExit(): Boolean {
        val s = _state.value
        if (s.saving) return false
        if (!s.dirty) return true
        saved[K_EXIT] = true
        _state.update { it.copy(askExit = true) }
        return false
    }

    fun cancelExit() { saved[K_EXIT] = false; _state.update { it.copy(askExit = false) } }

    /** [나가기] — 쓰던 내용을 남긴다. */
    fun keepAndExit() {
        cancelExit()
        drafts.write(tokens.myUserId(), _state.value.form)
    }

    /** [삭제하고 나가기] — 쓰던 내용을 지운다. */
    fun deleteAndExit() {
        cancelExit()
        drafts.write(tokens.myUserId(), null)
        setForm(_state.value.baseline)
    }

    private fun setForm(f: PayoutForm) {
        saved[K_BANK] = f.bankCode
        saved[K_NUMBER] = f.accountNumber
        saved[K_HOLDER] = f.holderName
        _state.update { it.copy(form = f) }
    }

    companion object {
        const val K_BANK = "payout.bank"
        const val K_NUMBER = "payout.number"
        const val K_HOLDER = "payout.holder"
        const val K_EXIT = "payout.exit"
        const val K_INIT = "payout.init"
        const val MAX_NUMBER = 24
        const val MAX_HOLDER = 40
    }
}
