package com.muyeon.app.ui.benefits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.repository.BenefitsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-08 혜택 화면 — GET /benefits 한 번으로 내 포인트 줄 · 이벤트 줄 · 쓰는 곳 줄.
 *   받기: 누르는 동안 막고 → 알림('{n}P 받기 완료' · '이벤트 예산 소진') → 다시 받기(잔액은 응답 값으로 바로 맞춘다).
 *   참여 동의: 시트 → 보내는 동안 막고 → 동의되면 시트 닫고 스타일 탭으로 · 대상 아님이면 까닭 알림.
 *   받은 값은 [BenefitsAccess] 에도 넣는다(스타일 탭 칩·MY 가 같은 값을 본다).
 */
class BenefitsViewModel(
    private val repo: BenefitsRepository,
    private val access: BenefitsAccess,
) : ViewModel() {
    private val _state = MutableStateFlow(BenefitsScreenUi())
    val state: StateFlow<BenefitsScreenUi> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BenefitsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<BenefitsEvent> = _events.asSharedFlow()

    private var gen = 0

    init { load() }

    /** 처음 · 오류 뒤 [다시 시도]. 받는 중이면 무시. */
    fun load() {
        if (_state.value.refreshing || (_state.value.content is PointsUiState.Loading && gen > 0)) return
        viewModelScope.launch { fetch(pull = false) }
    }

    /** 당겨서 새로 고침 · 다른 화면에서 돌아옴 — 보던 내용은 그대로 두고 다시 받는다. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            fetch(pull = true)
            _state.update { it.copy(refreshing = false) }
        }
    }

    /** 돌아왔을 때 — 동그라미 없이 조용히 다시 받는다. */
    fun reloadQuietly() {
        if (_state.value.content !is PointsUiState.Content) { load(); return }
        viewModelScope.launch { fetch(pull = true) }
    }

    fun claim(event: BenefitEvent) {
        val s = _state.value
        if (s.claiming != null || event.state != BenefitState.CLAIM) return
        _state.update { it.copy(claiming = event.code) }
        viewModelScope.launch {
            when (val r = repo.claim(event.code)) {
                is ApiResult.Success -> {
                    val c = r.data
                    when {
                        c.claimed > 0 -> toast(BenefitsToast.Claimed(c.claimed))
                        c.budgetOut -> toast(BenefitsToast.BudgetOut)
                    }
                    c.balance?.let { b ->
                        access.putBalance(b)
                        _state.update { st -> st.copy(content = st.content.mapContent { it.copy(balance = b) }) }
                    }
                    fetch(pull = true)
                }
                is ApiResult.Error -> toast(BenefitsToast.Failed(r.message))
            }
            _state.update { it.copy(claiming = null) }
        }
    }

    fun openConsent(event: BenefitEvent) {
        if (event.state != BenefitState.CONSENT || _state.value.consent != null) return
        _state.update { it.copy(consent = event) }
    }

    fun dismissConsent() {
        if (_state.value.consenting) return
        _state.update { it.copy(consent = null) }
    }

    fun agree() {
        val event = _state.value.consent ?: return
        if (_state.value.consenting) return
        _state.update { it.copy(consenting = true) }
        viewModelScope.launch {
            when (val r = repo.consent(event.code)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(consent = null, consenting = false) }
                    when (val c = r.data) {
                        BenefitConsentResult.Agreed -> {
                            _events.tryEmit(BenefitsEvent.OpenStyle)
                        }
                        is BenefitConsentResult.Ineligible -> toast(BenefitsToast.Ineligible(c.reason))
                        BenefitConsentResult.Closed -> toast(BenefitsToast.Closed)
                    }
                    fetch(pull = true)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(consenting = false) }
                    toast(BenefitsToast.Failed(r.message))
                }
            }
        }
    }

    private suspend fun fetch(pull: Boolean) {
        val g = ++gen
        if (!pull) _state.update { it.copy(content = PointsUiState.Loading) }
        val r = repo.benefits()
        if (g != gen) return
        when (r) {
            is ApiResult.Success -> {
                access.put(r.data)
                _state.update { it.copy(content = if (r.data.enabled) PointsUiState.Content(r.data) else PointsUiState.Empty) }
            }
            is ApiResult.Error -> _state.update {
                // 당겨서·돌아와서 실패면 보던 내용을 그대로 둔다.
                if (pull && it.content is PointsUiState.Content) it else it.copy(content = PointsUiState.Error(r.message))
            }
        }
    }

    private fun toast(t: BenefitsToast) { _events.tryEmit(BenefitsEvent.Toast(t)) }

    private inline fun PointsUiState<BenefitsInfo>.mapContent(f: (BenefitsInfo) -> BenefitsInfo): PointsUiState<BenefitsInfo> =
        if (this is PointsUiState.Content) PointsUiState.Content(f(data)) else this
}
