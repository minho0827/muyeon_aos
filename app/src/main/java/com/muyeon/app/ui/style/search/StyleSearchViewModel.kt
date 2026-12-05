package com.muyeon.app.ui.style.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.style.feed.StyleChipPage
import com.muyeon.app.ui.style.feed.StyleChipUiState
import com.muyeon.app.ui.style.feed.StyleFeedRules
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StylePopularSearches
import com.muyeon.domain.usecase.style.GetStyleFeedUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 12-05 3차 검색 모드 상태.
 * @param open 위 바가 검색 모드인가(아래는 검색 첫 화면·결과).
 * @param input 입력칸 글자. @param submitted 결과를 보여 주는 검색어(null 이면 검색 첫 화면).
 */
data class StyleSearchUiState(
    val open: Boolean = false,
    val input: String = "",
    val submitted: String? = null,
    val results: StyleChipPage = StyleChipPage(),
    val recent: List<String> = emptyList(),
    val viewed: List<StyleViewed> = emptyList(),
    val trending: List<StyleCard> = emptyList(),
    val popular: StylePopularSearches = StylePopularSearches.EMPTY,
    /** 인기 검색어를 받는 중(자리 고정 — 받기 전엔 빈 안내를 띄우지 않는다). */
    val popularLoading: Boolean = false,
)

/**
 * ★ 12-05 3차 스타일 탭 검색 — 새 화면이 아니라 탭 위 바가 검색 모드로 바뀌는 덮개의 상태.
 *   검색 모드·입력·검색어는 SavedStateHandle 에 둬서 화면 회전·프로세스 종료 뒤에도 그대로 돌아온다.
 *   결과는 스타일 탭과 같은 칩 페이지 규칙(StyleFeedRules) — 늦게 온 이전 검색 응답은 표(generation)로 버린다.
 */
class StyleSearchViewModel(
    private val saved: SavedStateHandle,
    private val feed: GetStyleFeedUseCase,
    private val history: StyleSearchHistory,
) : ViewModel() {
    private val _state = MutableStateFlow(
        StyleSearchUiState(
            open = saved[K_OPEN] ?: false,
            input = saved[K_INPUT] ?: "",
            submitted = saved[K_SUBMITTED],
        ),
    )
    val state: StateFlow<StyleSearchUiState> = _state.asStateFlow()

    private var firstJob: Job? = null
    private var homeLoaded = false

    init {
        if (_state.value.open) loadHome()
        _state.value.submitted?.let { load(it, pull = false) } // 복원 — 같은 검색어로 다시 받는다
    }

    /** 검색칸 누름 — 검색 모드로. */
    fun open() {
        if (_state.value.open) return
        set { it.copy(open = true) }
        loadHome()
    }

    /** [취소]·휴대폰 뒤로 — 피드로(입력·결과 비움). */
    fun cancel() {
        firstJob?.cancel()
        set { StyleSearchUiState(recent = it.recent, viewed = it.viewed, trending = it.trending, popular = it.popular) }
    }

    fun onInput(v: String) {
        val t = v.take(GetStyleFeedUseCase.SEARCH_MAX)
        set { if (t.isBlank()) it.copy(input = t, submitted = null) else it.copy(input = t) }
        if (t.isBlank()) firstJob?.cancel()
    }

    /** 키보드 [검색]·최근/인기 검색어 누름. 같은 검색어로 받는 중이면 무시(연타 막기). */
    fun submit(q: String = _state.value.input) {
        val t = q.trim().take(GetStyleFeedUseCase.SEARCH_MAX)
        if (t.isEmpty()) return
        val s = _state.value
        if (s.submitted == t && s.results.ui is StyleChipUiState.Loading && firstJob?.isActive == true) return
        val recent = history.addQuery(t)
        set { it.copy(input = t, submitted = t, recent = recent, results = StyleChipPage()) }
        load(t, pull = false)
    }

    fun refresh(pull: Boolean) { _state.value.submitted?.let { load(it, pull) } }

    private fun load(q: String, pull: Boolean) {
        firstJob?.cancel()
        _state.update { it.copy(results = StyleFeedRules.startFirst(it.results, pull)) }
        val gen = _state.value.results.generation
        firstJob = viewModelScope.launch {
            val fetch = fetchCursorPages(null, emptySet<Long>(), { it.id }) { cur -> search(q, cur) }
            _state.update { s -> if (s.submitted != q) s else s.copy(results = StyleFeedRules.firstLoaded(s.results, gen, fetch)) }
        }
    }

    fun loadMore() {
        val s = _state.value
        val q = s.submitted ?: return
        if (!StyleFeedRules.canLoadMore(s.results)) return
        val c = s.results.ui as StyleChipUiState.Content
        val gen = s.results.generation
        _state.update { it.copy(results = StyleFeedRules.startMore(it.results)) }
        viewModelScope.launch {
            val fetch: CursorFetch<StyleCard> = fetchCursorPages(c.cursor.nextCursor, c.items.mapTo(HashSet()) { it.id }, { it.id }) { cur -> search(q, cur) }
            _state.update { st -> if (st.submitted != q) st else st.copy(results = StyleFeedRules.moreLoaded(st.results, gen, fetch)) }
        }
    }

    private suspend fun search(q: String, cursor: String?) =
        feed.search(q, cursor) ?: ApiResult.Success(com.muyeon.domain.common.CursorPage(emptyList(), null))

    // ── 검색 첫 화면 ──

    private fun loadHome() {
        _state.update { it.copy(recent = history.queries(), viewed = history.viewed()) }
        if (homeLoaded) return
        homeLoaded = true
        _state.update { it.copy(popularLoading = true) }
        viewModelScope.launch { val t = feed.trending(); _state.update { it.copy(trending = t) } }
        viewModelScope.launch { val p = feed.popularSearches(); _state.update { it.copy(popular = p, popularLoading = false) } }
    }

    /** 다시 보일 때(상세에서 돌아옴) 최근 본 스타일을 다시 읽는다. */
    fun reloadLocal() { if (_state.value.open) _state.update { it.copy(recent = history.queries(), viewed = history.viewed()) } }

    fun removeRecent(q: String) { val l = history.removeQuery(q); _state.update { it.copy(recent = l) } }
    fun clearRecent() { val l = history.clearQueries(); _state.update { it.copy(recent = l) } }
    fun clearViewed() { val l = history.clearViewed(); _state.update { it.copy(viewed = l) } }

    /** 상태를 바꾸고 복원할 값(검색 모드·입력·검색어)을 SavedStateHandle 에 같이 둔다. */
    private fun set(f: (StyleSearchUiState) -> StyleSearchUiState) {
        _state.update(f)
        val s = _state.value
        saved[K_OPEN] = s.open
        saved[K_INPUT] = s.input
        saved[K_SUBMITTED] = s.submitted
    }

    private companion object {
        const val K_OPEN = "styleSearch.open"
        const val K_INPUT = "styleSearch.input"
        const val K_SUBMITTED = "styleSearch.submitted"
    }
}
