package com.muyeon.app.ui.style.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.gift.GiftEventCard
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-09 스타일 탭 '이벤트' 칩 페이지 상태 — 4가지 중 하나만(로딩 뼈대 · 내용 · 빈 화면 · 오류).
 *   화면은 상태마다 따로 된 부품을 그린다(StyleEventsPage.kt).
 */
sealed interface StyleEventsUiState {
    data object Loading : StyleEventsUiState
    data class Content(val items: List<GiftEventCard>) : StyleEventsUiState
    data object Empty : StyleEventsUiState
    data class Error(val message: String?) : StyleEventsUiState
}

/** @param refreshing 당겨서 새로 고치는 중(위에 동그라미만). */
data class StyleEventsPageState(val ui: StyleEventsUiState = StyleEventsUiState.Loading, val refreshing: Boolean = false)

/**
 * ★ 2026-12-09 '이벤트' 칩 — GET /gift-events/list. 처음 보일 때 한 번 받고, 당겨서 · [다시 시도] · 탭 다시 누르기로 다시 받는다.
 *   꺼진 이벤트도 '준비 중' 카드로 보인다(12-09 사용자 결정). 이전 요청은 취소해 늦은 응답이 섞이지 않는다.
 */
class StyleEventsViewModel(private val repo: GiftEventsRepository) : ViewModel() {
    private val _state = MutableStateFlow(StyleEventsPageState())
    val state: StateFlow<StyleEventsPageState> = _state.asStateFlow()
    private var job: Job? = null
    private var loaded = false

    /** 페이지가 처음 보일 때 — 이미 받았으면 그대로. */
    fun ensureLoaded() {
        if (!loaded) refresh()
    }

    /** 다시 받기 — [pull] 당겨서(내용은 그대로 두고 동그라미), 아니면 내용이 없을 때 뼈대. */
    fun refresh(pull: Boolean = false) {
        loaded = true
        job?.cancel()
        _state.update { s ->
            val keep = s.ui is StyleEventsUiState.Content || s.ui is StyleEventsUiState.Empty
            s.copy(ui = if (keep) s.ui else StyleEventsUiState.Loading, refreshing = pull)
        }
        job = viewModelScope.launch {
            val ui = when (val r = repo.cards()) {
                is ApiResult.Success -> if (r.data.isEmpty()) StyleEventsUiState.Empty else StyleEventsUiState.Content(r.data)
                is ApiResult.Error -> if (pull && _state.value.ui is StyleEventsUiState.Content) _state.value.ui else StyleEventsUiState.Error(r.message)
            }
            _state.value = StyleEventsPageState(ui = ui, refreshing = false)
        }
    }
}
