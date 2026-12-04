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
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.usecase.style.GetStyleFeedUseCase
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

/**
 * ★ 2026-12-05 스타일 탭 — 칩 줄 + 2열 격자. 비로그인도 본다.
 *   ★ 12-05 칩은 GET /style/chips(관리자가 이름·순서·기본 칩을 바꾼다). 못 받으면 최신·인기 두 칩.
 *   [StyleGridUiState.filter] = 고른 칩 key. 칩마다 목록·스크롤 자리를 기억해 다시 고르면 그 자리로 돌아온다.
 */
class StyleFeedViewModel(private val feed: GetStyleFeedUseCase) : StyleGridViewModel(StyleChips.FALLBACK.defaultKey) {
    private val _chips = MutableStateFlow(StyleChips.FALLBACK)
    val chips: StateFlow<StyleChips> = _chips.asStateFlow()

    /** 칩마다 받은 목록. */
    private val cache = HashMap<String, StyleGridUiState>()
    /** 칩마다 스크롤 자리(첫 칸 index, 그 칸 안 offset) — 화면이 칩을 바꾸기 전에 [rememberScroll] 로 맡긴다. */
    private val scrolls = HashMap<String, Pair<Int, Int>>()
    /** 칩을 바꾼 뒤 돌아갈 스크롤 자리(없던 칩이면 0,0 = 맨 위). */
    private val _restoreScroll = MutableSharedFlow<Pair<Int, Int>>(extraBufferCapacity = 2)
    val restoreScroll: SharedFlow<Pair<Int, Int>> = _restoreScroll.asSharedFlow()

    /** 사람이 칩을 한 번이라도 골랐나 — 칩이 늦게 와도 그 선택을 기본 칩으로 덮지 않는다. */
    private var userPicked = false

    init {
        start()
        loadChips()
    }

    private fun loadChips() {
        viewModelScope.launch {
            val c = feed.chips()
            _chips.value = c
            val cur = _state.value.filter
            val target = when {
                c.items.none { it.key == cur } -> c.defaultKey // 지금 칩이 없어졌다
                !userPicked && cur != c.defaultKey -> c.defaultKey // 첫 진입 = 기본 칩
                else -> null
            }
            if (target != null) {
                cache.clear()
                scrolls.clear()
                switchTo(target, keepOld = false)
            }
        }
    }

    private fun chipOf(key: String): StyleChip =
        _chips.value.items.firstOrNull { it.key == key }
            ?: StyleChips.FALLBACK.items.firstOrNull { it.key == key }
            ?: StyleChips.FALLBACK.items.first()

    override suspend fun page(filter: String, cursor: String?) = feed.feed(chipOf(filter), cursor)

    fun rememberScroll(index: Int, offset: Int) { scrolls[_state.value.filter] = index to offset }

    override fun select(filter: String) {
        userPicked = true
        switchTo(filter, keepOld = true)
    }

    private fun switchTo(key: String, keepOld: Boolean) {
        val cur = _state.value
        if (key == cur.filter) return
        loadJob?.cancel()
        if (keepOld && cur.items.isNotEmpty() && cur.errorMessage == null) {
            cache[cur.filter] = cur.copy(isRefreshing = false, isLoadingMore = false, isInitialLoading = false, moreError = null)
        }
        val saved = cache[key]
        if (saved != null) {
            _state.value = saved
            _restoreScroll.tryEmit(scrolls[key] ?: (0 to 0))
        } else {
            _state.update { StyleGridUiState(filter = key) }
            refresh()
            _restoreScroll.tryEmit(0 to 0)
        }
    }

    override fun onDataChanged() {
        cache.clear()
        scrolls.clear()
        super.onDataChanged()
    }

    /** 탭 다시 누르기 — 다음 칩 + 맨 위로(다른 탭과 같은 규칙). */
    fun onTabReselect() {
        val keys = _chips.value.items.map { it.key }
        if (keys.isEmpty()) return
        val i = keys.indexOf(_state.value.filter)
        val next = keys[(i + 1) % keys.size]
        scrolls.remove(next) // 다시 누르기는 늘 맨 위로(기억한 자리로 가지 않는다)
        select(next)
        scrollToTop()
    }
}
