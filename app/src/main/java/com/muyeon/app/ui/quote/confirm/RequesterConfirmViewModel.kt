package com.muyeon.app.ui.quote.confirm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.bitconsult.model.ConsultNote
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-20 요청 목록 상세 시트(강사)의 '이 회원의 견적 확인' — 요청마다 하나(Koin parametersOf(quoteId)).
 *   4상태: 불러오는 중(자리 유지 · 투명) · 내용 · 빈 화면(requesterConfirm 없음 = 카드 안 넣음) · 오류(카드 안 넣음).
 */
class RequesterConfirmViewModel(
    private val quoteId: Int,
    private val repo: RequesterConfirmRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<PointsUiState<RequesterConfirm>>(PointsUiState.Loading)
    val state: StateFlow<PointsUiState<RequesterConfirm>> = _state.asStateFlow()

    private val _note = MutableStateFlow<ConsultNote?>(null)
    /** ★ 2026-12-25 비트 상담 정리 — 없으면 null. */
    val note: StateFlow<ConsultNote?> = _note.asStateFlow()

    init { load() }

    fun load() {
        if (quoteId <= 0) { _state.value = PointsUiState.Empty; return }
        _state.value = PointsUiState.Loading
        viewModelScope.launch {
            _state.value = repo.loadDetail(quoteId).onSuccess { _note.value = it.note }.fold(
                onSuccess = { it.confirm?.let { d -> PointsUiState.Content(d) } ?: PointsUiState.Empty },
                onFailure = { PointsUiState.Error(it.message) },
            )
        }
    }
}

/**
 * ★ 2026-12-20 회원이 받은 견적 하나를 열었다 — 같은 화면 · 같은 견적은 한 번만 서버에 알린다(실패 무시, 화면 막지 않음).
 *   화면마다 하나(remember) — 앱 한 벌이 아니라 화면을 다시 열면 다시 알린다(서버가 첫 확인만 센다).
 */
class QuoteResponseOpenTracker(
    private val repo: RequesterConfirmRepository,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    private val sent = mutableSetOf<Int>()

    fun opened(responseId: Int?) {
        val id = responseId?.takeIf { it > 0 } ?: return
        if (!sent.add(id)) return
        scope.launch { repo.markOpened(id) }
    }
}
