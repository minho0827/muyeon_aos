package com.muyeon.app.ui.submanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.repository.SubRatingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-21 MY 대타 매너 온도 — GET /subs/ratings/me(웹 SubManner.js).
 *   당겨서 새로 고침 = 다시 받기(실패면 보던 내용 그대로). 평가 화면에서 남기고 돌아오면 '남길 평가' 목록만 바꾼다(화면 로딩 없음).
 */
class SubMannerViewModel(private val repo: SubRatingRepository) : ViewModel() {
    private val _state = MutableStateFlow(SubMannerScreenUi())
    val state: StateFlow<SubMannerScreenUi> = _state.asStateFlow()

    /** 받을 때마다 +1 — 늦게 온 이전 응답을 버린다. */
    private var gen = 0

    init { load() }

    fun load() {
        val g = ++gen
        _state.update { it.copy(ui = SubMannerUiState.Loading) }
        viewModelScope.launch {
            val r = repo.mine()
            if (g != gen) return@launch
            _state.update { s ->
                when (r) {
                    is ApiResult.Success -> s.copy(ui = uiOf(r.data))
                    is ApiResult.Error -> s.copy(ui = SubMannerUiState.Error(r.message))
                }
            }
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        val g = ++gen
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val r = repo.mine()
            if (g != gen) { _state.update { it.copy(refreshing = false) }; return@launch }
            _state.update { s ->
                when (r) {
                    is ApiResult.Success -> s.copy(ui = uiOf(r.data), refreshing = false)
                    // 보던 내용이 있으면 그대로 둔다 — 오류 화면이었으면 오류 그대로.
                    is ApiResult.Error -> s.copy(refreshing = false, ui = if (current() != null) s.ui else SubMannerUiState.Error(r.message))
                }
            }
        }
    }

    /** 평가 화면에서 돌아옴 — 남길 평가 목록만 새로(온도·받은 평가는 보던 그대로). */
    fun onRatingReturned() {
        if (current() == null) return load()
        val g = ++gen
        viewModelScope.launch {
            val r = repo.mine() as? ApiResult.Success ?: return@launch
            if (g != gen) return@launch
            val now = current() ?: return@launch
            _state.update { s -> s.copy(ui = uiOf(now.copy(pending = r.data.pending))) }
        }
    }

    private fun current(): MySubManner? = when (val u = _state.value.ui) {
        is SubMannerUiState.Content -> u.data
        is SubMannerUiState.Empty -> u.data
        else -> null
    }

    private fun uiOf(d: MySubManner): SubMannerUiState =
        if (d.pending.isEmpty() && d.received.isEmpty()) SubMannerUiState.Empty(d) else SubMannerUiState.Content(d)
}
