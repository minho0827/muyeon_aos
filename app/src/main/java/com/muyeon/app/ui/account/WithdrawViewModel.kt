package com.muyeon.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.WithdrawResult
import com.muyeon.domain.model.account.WithdrawalInfo
import com.muyeon.domain.usecase.account.WithdrawUseCase
import com.muyeon.domain.usecase.my.LogoutUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WithdrawStep { INFO, REASON, CONFIRM }

data class WithdrawUiState(
    val info: WithdrawalInfo? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val step: WithdrawStep = WithdrawStep.INFO,
    val checked: Set<String> = emptySet(),
    val reasonCode: String = "",
    val reasonText: String = "",
    val secret: String = "",
    /** 단계별 빨간 안내. */
    val message: String? = null,
    val busy: Boolean = false,
    /** 완료 팝업 — 값은 재가입 가능일(없으면 빈 글자). null 이면 팝업 없음. */
    val doneRejoin: String? = null,
) {
    /** ★ 2026-12-21 서버 requiredAgreements 를 따른다(옛 서버면 기본 3개 + 자동 취소). 포인트가 남아 있으면 pointsForfeit 가 붙는다. */
    val agreementKeys: List<String> get() = WithdrawUseCase.agreementKeys(info)
    val allChecked: Boolean get() = agreementKeys.all { it in checked }
    val canProceed: Boolean get() = info != null && info.blockers.isEmpty() && allChecked
}

sealed interface WithdrawEvent { data object LoggedOut : WithdrawEvent }

/**
 * 회원탈퇴 — 웹 pages/muyeon/my/Withdraw.js. 안내·동의 → 사유 → 본인확인(비밀번호 또는 확인 문구) 3단계, 완료 팝업 뒤 로그아웃.
 *   서버가 WITHDRAW_BLOCKED 로 막으면 안내 단계로 되돌리고 다시 읽는다.
 */
class WithdrawViewModel(private val withdraw: WithdrawUseCase, private val logout: LogoutUseCase) : ViewModel() {
    private val _state = MutableStateFlow(WithdrawUiState())
    val state: StateFlow<WithdrawUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<WithdrawEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<WithdrawEvent> = _events.asSharedFlow()

    init { load() }

    /** [keepScreen] 이면 화면을 비우지 않고 다시 읽는다(탈퇴가 막혀 안내 단계로 돌아왔을 때 — 안내 문구가 보이게). */
    fun load(keepScreen: Boolean = false) {
        _state.update { it.copy(isLoading = !keepScreen || it.info == null, errorMessage = null) }
        viewModelScope.launch {
            when (val r = withdraw.info()) {
                // 새로 필요해진 동의(예: pointsForfeit)는 체크가 풀린 채로 — 이미 받은 동의 중 지금도 필요한 것만 남긴다.
                is ApiResult.Success -> _state.update { s ->
                    val keys = WithdrawUseCase.agreementKeys(r.data).toSet()
                    s.copy(info = r.data, isLoading = false, checked = s.checked.filter { it in keys }.toSet())
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, errorMessage = r.message) }
            }
        }
    }

    fun toggleAll(on: Boolean) = _state.update { it.copy(checked = if (on) it.agreementKeys.toSet() else emptySet(), message = null) }
    fun toggle(key: String) = _state.update { it.copy(checked = if (key in it.checked) it.checked - key else it.checked + key, message = null) }

    fun toReason() { if (_state.value.canProceed) _state.update { it.copy(step = WithdrawStep.REASON, message = null) } }
    fun back() = _state.update {
        when (it.step) {
            WithdrawStep.CONFIRM -> it.copy(step = WithdrawStep.REASON, message = null)
            else -> it.copy(step = WithdrawStep.INFO, message = null)
        }
    }

    fun onReason(code: String) = _state.update { it.copy(reasonCode = code, message = null) }
    fun onReasonText(t: String) = _state.update { it.copy(reasonText = t.take(200), message = null) }
    fun onSecret(t: String) = _state.update { it.copy(secret = t, message = null) }

    fun toConfirm(etcMissing: String) {
        val s = _state.value
        if (s.reasonCode.isEmpty()) return
        if (s.reasonCode == WithdrawUseCase.ETC && s.reasonText.isBlank()) { _state.update { it.copy(message = etcMissing) }; return }
        _state.update { it.copy(step = WithdrawStep.CONFIRM, secret = "", message = null) }
    }

    /** @param agreementMissing 서버가 문구 없이 WITHDRAW_AGREEMENT_REQUIRED 를 줄 때의 안내. */
    fun submit(agreementMissing: String) {
        val s = _state.value
        val info = s.info ?: return
        if (s.busy || s.secret.isBlank()) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = withdraw(info, s.reasonCode, s.reasonText, s.secret)) {
                is ApiResult.Success -> when (val w = r.data) {
                    is WithdrawResult.Done -> _state.update { it.copy(busy = false, doneRejoin = w.rejoinableFrom.orEmpty()) }
                    WithdrawResult.Blocked -> { _state.update { it.copy(busy = false, step = WithdrawStep.INFO) }; load() }
                    // ★ 2026-12-21 동의가 빠졌다(화면을 연 뒤 포인트가 생김 등) — 안내 단계로 돌아가 문구를 보이고 다시 읽는다.
                    is WithdrawResult.AgreementRequired -> {
                        _state.update { it.copy(busy = false, step = WithdrawStep.INFO, message = w.message ?: agreementMissing) }
                        load(keepScreen = true)
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(busy = false, message = r.message) }
            }
        }
    }

    /** 완료 팝업 [확인] — 로그아웃(MY·설정과 같은 길) 후 홈으로. */
    fun finish() {
        _state.update { it.copy(doneRejoin = null) }
        logout()
        _events.tryEmit(WithdrawEvent.LoggedOut)
    }
}
