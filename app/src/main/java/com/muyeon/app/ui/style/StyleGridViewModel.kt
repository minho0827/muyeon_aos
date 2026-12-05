package com.muyeon.app.ui.style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.style.StyleCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 스타일 격자 목록 상태(탭·내 스타일 공용). [filter] = 정렬(최신·인기) 또는 내 스타일 칩. */
data class StyleGridUiState(
    val filter: String,
    val items: List<StyleCard> = emptyList(),
    val cursor: CursorState = CursorState.Initial,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val moreError: String? = null,
)

/**
 * ★ 2026-12-05 커서 격자 목록 공용 뼈대 — CommunityListViewModel 과 같은 흐름(처음·당겨서·이어서).
 *   하위 클래스가 [page] 로 그 화면의 목록을 받는다.
 */
abstract class StyleGridViewModel(initialFilter: String) : ViewModel() {
    protected val _state = MutableStateFlow(StyleGridUiState(filter = initialFilter))
    val state: StateFlow<StyleGridUiState> = _state.asStateFlow()

    private val _scrollTop = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val scrollTop: SharedFlow<Unit> = _scrollTop.asSharedFlow()

    protected var loadJob: Job? = null

    protected abstract suspend fun page(filter: String, cursor: String?): ApiResult<CursorPage<StyleCard>>

    protected fun start() {
        refresh()
        // 글을 쓰고·고치고·지우고 돌아오면 다시 받는다.
        viewModelScope.collectAppResults(RESULT_STYLE) { onDataChanged() }
        onAccountChanged { onDataChanged() }
    }

    /** 글을 쓰고·고치고·지웠거나 계정이 바뀌었다 — 지금 목록을 조용히 다시 받는다(칩 기억은 하위에서 비운다). */
    protected open fun onDataChanged() = refresh(silent = true)

    open fun select(filter: String) {
        if (filter == _state.value.filter) return
        _state.update { it.copy(filter = filter, items = emptyList(), cursor = CursorState.Initial) }
        refresh()
        _scrollTop.tryEmit(Unit)
    }

    fun scrollToTop() { _scrollTop.tryEmit(Unit) }

    fun refresh(pull: Boolean = false, silent: Boolean = false) {
        loadJob?.cancel()
        _state.update { it.copy(isInitialLoading = !pull && !silent && it.items.isEmpty(), isRefreshing = pull, errorMessage = null, moreError = null) }
        val filter = _state.value.filter
        loadJob = viewModelScope.launch {
            val fetch = fetchCursorPages(null, emptySet<Long>(), { it.id }) { cur -> page(filter, cur) }
            _state.update {
                if (it.filter != filter) return@update it // ★ 12-05 그새 칩을 바꿨다 — 남의 칩 목록을 덮지 않는다
                it.copy(
                    items = if (fetch.pages > 0) mergeCursorPage(it.items, fetch.items, replace = true) { p -> p.id } else it.items,
                    cursor = CursorState.Initial.applied(fetch),
                    isInitialLoading = false,
                    isRefreshing = false,
                    errorMessage = if (fetch.pages == 0) fetch.error else null,
                )
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.isLoadingMore || s.isInitialLoading || !s.cursor.hasMore) return
        _state.update { it.copy(isLoadingMore = true, moreError = null, cursor = it.cursor.retrying()) }
        viewModelScope.launch {
            val fetch = fetchCursorPages(s.cursor.nextCursor, s.items.mapTo(HashSet()) { it.id }, { it.id }) { cur -> page(s.filter, cur) }
            _state.update {
                if (it.filter != s.filter) return@update it // ★ 12-05 그새 칩을 바꿨다
                it.copy(
                    items = mergeCursorPage(it.items, fetch.items, replace = false) { p -> p.id },
                    cursor = it.cursor.applied(fetch),
                    isLoadingMore = false,
                    moreError = fetch.error,
                )
            }
        }
    }

    companion object {
        /** 앱 안 결과 키 — 스타일을 쓰거나 고치거나 지웠다. */
        const val RESULT_STYLE = "STYLE"
    }
}
