package com.muyeon.app.ui.earnloop.beet.invite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.earnloop.EarnLoopRepository
import com.muyeon.app.ui.earnloop.SnackInvites
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SnackInviteUi(val content: PointsUiState<SnackInvites> = PointsUiState.Loading, val refreshing: Boolean = false) {
    /** 공유할 링크 — 초대를 쉬는 동안에는 없다. */
    val link: String? get() = (content as? PointsUiState.Content)?.data?.takeIf { it.active }?.link
}

/** ★ 2026-12-26 간식 친구 초대 — 친구 수와 받은 간식은 늘 서버가 센 값이다. */
class SnackInviteViewModel(private val earn: EarnLoopRepository) : ViewModel() {
    private val _state = MutableStateFlow(SnackInviteUi())
    val state: StateFlow<SnackInviteUi> = _state.asStateFlow()
    private var gen = 0
    private var shared = false

    init { load() }

    fun load() { _state.update { it.copy(content = PointsUiState.Loading) }; viewModelScope.launch { fetch() } }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { fetch(); _state.update { it.copy(refreshing = false) } }
    }

    /** 공유 창으로 나갔다 돌아왔다 — 조용히 다시 받는다. */
    fun onShared() { shared = true }
    fun onResumed() { if (shared) { shared = false; viewModelScope.launch { fetch() } } }

    private suspend fun fetch() {
        val g = ++gen
        val r = earn.snackInvites()
        if (g != gen) return
        _state.update { s ->
            r.fold(
                { s.copy(content = it?.let { d -> PointsUiState.Content(d) } ?: PointsUiState.Empty) },
                { e -> if (s.content is PointsUiState.Content) s else s.copy(content = PointsUiState.Error(e.message.orEmpty())) },
            )
        }
    }
}
