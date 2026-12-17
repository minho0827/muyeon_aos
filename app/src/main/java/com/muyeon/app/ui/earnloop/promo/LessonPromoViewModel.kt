package com.muyeon.app.ui.earnloop.promo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.earnloop.EarnLoopRepository
import com.muyeon.app.ui.earnloop.LessonPromo
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LessonPromoUi(
    /** Empty = 공개 레슨이 없음(머리 줄은 [header] 로 그대로 보인다). */
    val content: PointsUiState<LessonPromo> = PointsUiState.Loading,
    val header: LessonPromo? = null,
    val refreshing: Boolean = false,
    /** 꺼짐(enabled:false). */
    val off: Boolean = false,
)

/** ★ 2026-12-17 내 레슨 홍보 — GET /benefits/lesson-promo 하나. 당겨서 새로 고침 · 오류 → 다시 시도. */
class LessonPromoViewModel(private val repo: EarnLoopRepository) : ViewModel() {
    private val _state = MutableStateFlow(LessonPromoUi())
    val state: StateFlow<LessonPromoUi> = _state.asStateFlow()

    init { load() }

    fun load() { viewModelScope.launch { fetch(pull = false) } }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { fetch(pull = true); _state.update { it.copy(refreshing = false) } }
    }

    private suspend fun fetch(pull: Boolean) {
        val had = _state.value.content
        if (!pull || had is PointsUiState.Error) _state.update { it.copy(content = PointsUiState.Loading) }
        repo.lessonPromo().onSuccess { p ->
            _state.update {
                when {
                    p == null -> it.copy(off = true, content = PointsUiState.Empty, header = null)
                    p.lessons.isEmpty() -> it.copy(off = false, content = PointsUiState.Empty, header = p)
                    else -> it.copy(off = false, content = PointsUiState.Content(p), header = p)
                }
            }
        }.onFailure { e -> _state.update { if (pull && had is PointsUiState.Content) it else it.copy(content = PointsUiState.Error(e.message)) } }
    }
}
