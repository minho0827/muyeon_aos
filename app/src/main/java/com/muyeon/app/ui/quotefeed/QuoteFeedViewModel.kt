package com.muyeon.app.ui.quotefeed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.model.quotefeed.QuoteFeedCategories
import com.muyeon.domain.model.quotefeed.QuoteFeedItem
import com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.muyeon.app.auth.onAccountChanged

data class QuoteFeedUiState(
    /** [QuoteFeedViewModel.ALL] 또는 장르 id(ballet …). */
    val categoryId: String = QuoteFeedViewModel.ALL,
    /** ★ 2026-12-19 보기 셋(그리드 기본 · 줄 · 큰 카드) — 기기에 기억. */
    val view: com.muyeon.domain.model.reqlist.ReqViewMode = com.muyeon.domain.model.reqlist.ReqViewMode.GRID,
    /** 강사·학원 활동 중 — '제안 보냄' 표시. */
    val canBrowseAll: Boolean = false,
    val items: List<QuoteFeedItem> = emptyList(),
    /** 다음 장 열쇠(QuoteFeedPage.next) — null 이면 끝. */
    val next: String? = null,
    val hasMore: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** 첫 페이지 실패(빈 목록과 다른 화면). */
    val errorMessage: String? = null,
    val moreError: String? = null,
    /** ★ 2026-12-24 홈 카드에서 넘어온 요청 — 목록 첫 쪽에 없어도 상세 시트를 그린다. */
    val handed: QuoteFeedItem? = null,
)

/**
 * ★ 2026-11-08 '레슨을 찾는 회원들' 전체보기 — 레슨 전체보기(LessonListViewModel)와 같은 틀:
 *   장르 칩(전체 + 견적 장르) · 그리드/목록 전환(기억한다) · 아래로 내리면 다음 페이지.
 *   어디서 읽을지는 QuoteFeedUseCase 가 고른다(강사·학원 /quotes/available · 그 밖 /quotes/home/page).
 */
class QuoteFeedViewModel(
    /** 홈 장르 탭에서 왔으면 그 장르 칩으로 연다(ballet …, 기억한 칩보다 먼저, 기억은 바꾸지 않는다). */
    initialCategory: String?,
    private val feed: QuoteFeedUseCase,
    private val prefs: KeyValueStore,
) : ViewModel() {

    val categoryOptions: List<String> = listOf(ALL) + QuoteFeedCategories.ALL

    private val _state = MutableStateFlow(
        QuoteFeedUiState(
            categoryId = initialCategory?.takeIf { it in categoryOptions } ?: prefs.getString(K_CATEGORY)?.takeIf { it in categoryOptions } ?: ALL,
            view = viewOf(prefs.getString(K_VIEW)),
            canBrowseAll = feed.canBrowseAll,
        ),
    )
    val state: StateFlow<QuoteFeedUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var started = false

    /** 화면이 보일 때마다 — 처음이면 읽고, 유형이 바뀌었으면(전환하고 돌아옴) 다시 읽는다. */
    fun onResume() {
        val pro = feed.canBrowseAll
        if (!started || pro != _state.value.canBrowseAll) {
            started = true
            _state.update { it.copy(canBrowseAll = pro) }
            refresh()
        }
    }

    init {
        // ★ 2026-11-09 계정 바뀜 — 앞 계정의 '제안 보냄' 표시·강사 전체보기를 버리고 다시.
        onAccountChanged { _state.update { it.copy(canBrowseAll = feed.canBrowseAll, items = emptyList(), next = null, hasMore = false) }; refresh() }
    }

    fun selectCategory(id: String) {
        if (id == _state.value.categoryId) return
        prefs.putString(K_CATEGORY, id)
        _state.update { it.copy(categoryId = id, items = emptyList(), next = null, hasMore = false) }
        refresh()
    }

    fun setView(view: com.muyeon.domain.model.reqlist.ReqViewMode) {
        prefs.putString(K_VIEW, view.key)
        _state.update { it.copy(view = view) }
    }

    /** ★ 12-19 내 요청을 마감했다 — 그 카드만 목록에서 뺀다(진행 중 요청만 보이는 목록). */
    fun onClosed(id: Long) { _state.update { s -> s.copy(items = s.items.filterNot { it.id == id }) } }

    /** 홈 카드에서 왔다 — 넘어온 요청을 한 번만 받는다. 열 요청이 있으면 그 번호. */
    fun takeHanded(id: Long): Long? {
        val item = QuoteFeedOpen.take(id) ?: return null
        _state.update { it.copy(handed = item) }
        return item.id
    }

    private fun categoryParam() = _state.value.categoryId.takeIf { it != ALL }

    fun refresh(pull: Boolean = false) {
        loadJob?.cancel()
        _state.update { it.copy(isInitialLoading = !pull && it.items.isEmpty(), isRefreshing = pull, errorMessage = null, moreError = null) }
        val cat = categoryParam()
        loadJob = viewModelScope.launch {
            when (val r = feed.page(cat, null)) {
                is ApiResult.Success -> _state.update {
                    it.copy(items = r.data.items, next = r.data.next, hasMore = r.data.hasMore, isInitialLoading = false, isRefreshing = false)
                }
                is ApiResult.Error -> _state.update { it.copy(isInitialLoading = false, isRefreshing = false, errorMessage = r.message) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.isLoadingMore || s.isInitialLoading || !s.hasMore || s.next == null) return
        _state.update { it.copy(isLoadingMore = true, moreError = null) }
        val cat = categoryParam()
        loadJob = viewModelScope.launch {
            when (val r = feed.page(cat, s.next)) {
                is ApiResult.Success -> _state.update { cur ->
                    val seen = cur.items.mapTo(HashSet()) { it.id }
                    cur.copy(items = cur.items + r.data.items.filter { it.id !in seen }, next = r.data.next, hasMore = r.data.hasMore, isLoadingMore = false)
                }
                is ApiResult.Error -> _state.update { it.copy(isLoadingMore = false, moreError = r.message) }
            }
        }
    }

    /** 이미 제안을 보낸 요청(강사·학원 활동 중일 때만 — 웹 HomeQuoteRequests sent). */
    fun sent(item: QuoteFeedItem): Boolean = _state.value.canBrowseAll && !item.isMine && !item.canRespond

    companion object {
        const val ALL = "ALL"
        private const val K_CATEGORY = "quoteFeed.category"
        private const val K_VIEW = "quoteFeed.view"

        /** 예전 값 half(2열) → 그리드 · basic(한 줄 큰 카드) → 큰 카드. */
        fun viewOf(saved: String?): com.muyeon.domain.model.reqlist.ReqViewMode = when (saved) {
            "half" -> com.muyeon.domain.model.reqlist.ReqViewMode.GRID
            "basic" -> com.muyeon.domain.model.reqlist.ReqViewMode.LARGE
            else -> com.muyeon.domain.model.reqlist.ReqViewMode.of(saved)
        }
    }
}
