package com.muyeon.app.ui.points

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorPaging
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.points.PointEntry
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-08 포인트 화면 — 잔액 머리 + [내역 | 이용 안내].
 *   고른 탭·칩은 SavedStateHandle(프로세스가 죽었다 살아나도 그대로). 칩마다 목록을 따로 들고, 처음 고를 때 한 번 받는다.
 *   어느 응답이든 `enabled: false` 면 잔액 상태를 Empty(포인트 서비스 준비 중)로 바꾼다.
 */
class PointsViewModel(
    private val savedState: SavedStateHandle,
    private val repo: PointsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        PointsScreenUi(
            tab = PointsTab.fromName(savedState[KEY_TAB]),
            filter = PointsHistoryType.fromName(savedState[KEY_FILTER]),
        ),
    )
    val state: StateFlow<PointsScreenUi> = _state.asStateFlow()

    /** 칩마다 첫 쪽을 다시 받을 때 +1 — 늦게 온 이전 응답을 버린다. */
    private val generations = HashMap<PointsHistoryType, Int>()
    private var summaryGen = 0
    private var rulesGen = 0

    init { loadAll() }

    /** 처음·오류 뒤 [다시 시도] — 잔액·이용 안내·지금 칩 내역. */
    fun loadAll() {
        val s = _state.value
        if (s.refreshing || (s.summary is PointsUiState.Loading && summaryGen > 0)) return
        viewModelScope.launch { fetchSummary(pull = false) }
        viewModelScope.launch { fetchRules(pull = false) }
        viewModelScope.launch { fetchFirst(s.filter, pull = false) }
    }

    /** 당겨서 새로 고침 — 내용은 그대로 두고 위에 동그라미만. 이미 받는 중이면 무시. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        val filter = _state.value.filter
        viewModelScope.launch {
            coroutineScope {
                launch { fetchSummary(pull = true) }
                launch { fetchRules(pull = true) }
                launch { fetchFirst(filter, pull = true) }
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun selectTab(tab: PointsTab) {
        if (_state.value.tab == tab) return
        savedState[KEY_TAB] = tab.name
        _state.update { it.copy(tab = tab) }
    }

    fun selectFilter(type: PointsHistoryType) {
        if (_state.value.filter == type) return
        savedState[KEY_FILTER] = type.name
        _state.update { it.copy(filter = type) }
        if (!_state.value.list(type).started) viewModelScope.launch { fetchFirst(type, pull = false) }
    }

    /** 내역 오류의 [다시 시도] — 받는 중이면 무시. */
    fun retryList() {
        val type = _state.value.filter
        if (_state.value.list(type).ui is PointsUiState.Loading) return
        viewModelScope.launch { fetchFirst(type, pull = false) }
    }

    /** 이용 안내 오류의 [다시 시도]. */
    fun retryRules() {
        if (_state.value.rules is PointsUiState.Loading) return
        viewModelScope.launch { fetchRules(pull = false) }
    }

    /** 다음 쪽 — 내용 상태 · 다음 쪽 있음 · 받는 중 아님일 때만. */
    fun loadMore() {
        val type = _state.value.filter
        val c = _state.value.list(type).ui.dataOrNull() ?: return
        if (c.loadingMore || !c.cursor.hasMore || _state.value.refreshing) return
        val gen = generations[type] ?: 0
        updateList(type) { it.copy(ui = PointsUiState.Content(c.copy(loadingMore = true, moreError = null, cursor = c.cursor.retrying()))) }
        viewModelScope.launch {
            val fetch = fetchCursorPages(c.cursor.nextCursor, c.items.mapTo(HashSet()) { it.id }, { e: PointEntry -> e.id }) { cur -> page(type, cur) }
            if (generations[type] != gen) return@launch
            updateList(type) { l ->
                val now = l.ui.dataOrNull() ?: return@updateList l
                l.copy(
                    ui = PointsUiState.Content(
                        now.copy(
                            items = mergeCursorPage(now.items, fetch.items, replace = false) { it.id },
                            cursor = now.cursor.applied(fetch),
                            loadingMore = false,
                            moreError = fetch.error,
                        ),
                    ),
                )
            }
        }
    }

    // ── 받기 ──

    private suspend fun fetchSummary(pull: Boolean) {
        val gen = ++summaryGen
        if (!pull) _state.update { it.copy(summary = PointsUiState.Loading) }
        val r = repo.me()
        if (gen != summaryGen) return
        when (r) {
            is ApiResult.Success -> _state.update {
                it.copy(summary = if (r.data.enabled) PointsUiState.Content(r.data) else PointsUiState.Empty)
            }
            is ApiResult.Error -> _state.update {
                // 당겨서 실패면 보던 내용을 그대로 둔다.
                if (pull && it.summary is PointsUiState.Content) it else it.copy(summary = PointsUiState.Error(r.message))
            }
        }
    }

    private suspend fun fetchRules(pull: Boolean) {
        val gen = ++rulesGen
        if (!pull) _state.update { it.copy(rules = PointsUiState.Loading) }
        val r = repo.rules()
        if (gen != rulesGen) return
        when (r) {
            is ApiResult.Success -> {
                if (!r.data.enabled) markDisabled()
                _state.update { it.copy(rules = if (r.data.enabled) PointsUiState.Content(r.data) else PointsUiState.Empty) }
            }
            is ApiResult.Error -> _state.update {
                if (pull && it.rules is PointsUiState.Content) it else it.copy(rules = PointsUiState.Error(r.message))
            }
        }
    }

    private suspend fun fetchFirst(type: PointsHistoryType, pull: Boolean) {
        val gen = (generations[type] ?: 0) + 1
        generations[type] = gen
        updateList(type) { l ->
            val keep = pull && (l.ui is PointsUiState.Content || l.ui is PointsUiState.Empty)
            l.copy(started = true, ui = if (keep) l.ui else PointsUiState.Loading)
        }
        val fetch = fetchCursorPages(null, emptySet(), { e: PointEntry -> e.id }) { cur -> page(type, cur) }
        if (generations[type] != gen) return
        updateList(type) { l ->
            if (fetch.pages == 0) {
                val keep = pull && (l.ui is PointsUiState.Content || l.ui is PointsUiState.Empty)
                l.copy(ui = if (keep) l.ui else PointsUiState.Error(fetch.error))
            } else {
                val items = mergeCursorPage(emptyList(), fetch.items, replace = true) { it.id }
                val ui = if (items.isEmpty() && fetch.nextCursor == null) PointsUiState.Empty
                else PointsUiState.Content(PointsHistoryContent(items, CursorState.Initial.applied(fetch), moreError = fetch.error))
                l.copy(ui = ui)
            }
        }
    }

    private suspend fun page(type: PointsHistoryType, cursor: String?): ApiResult<CursorPage<PointEntry>> =
        repo.history(type, cursor, LIMIT).map { p ->
            if (!p.enabled) markDisabled()
            CursorPage(p.items, p.nextCursor)
        }

    /** 서버 스위치가 꺼졌다 — 화면 전체를 '포인트 서비스 준비 중'으로. */
    private fun markDisabled() {
        summaryGen++
        _state.update { it.copy(summary = PointsUiState.Empty) }
    }

    private inline fun updateList(type: PointsHistoryType, crossinline f: (PointsHistoryList) -> PointsHistoryList) {
        _state.update { s -> s.copy(lists = s.lists + (type to f(s.list(type)))) }
    }

    companion object {
        const val KEY_TAB = "points.tab"
        const val KEY_FILTER = "points.filter"
        const val LIMIT = CursorPaging.DEFAULT_LIMIT
    }
}
