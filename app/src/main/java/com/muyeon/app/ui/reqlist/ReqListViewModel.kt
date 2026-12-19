package com.muyeon.app.ui.reqlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.model.reqlist.ReqCardRules
import com.muyeon.domain.model.reqlist.ReqHideMode
import com.muyeon.domain.model.reqlist.ReqListFilter
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListQuery
import com.muyeon.domain.model.reqlist.ReqRequesterType
import com.muyeon.domain.model.reqlist.ReqSort
import com.muyeon.domain.model.reqlist.ReqViewMode
import com.muyeon.domain.repository.PointsRepository
import com.muyeon.domain.repository.RegionRepository
import com.muyeon.domain.usecase.reqlist.ReqListUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 목록 칸 — 4상태(불러오는 중 · 내용 · 비어 있음 · 오류). */
sealed interface ReqListUiState {
    data object Loading : ReqListUiState
    data class Content(val items: List<ReqListItem>) : ReqListUiState
    data object Empty : ReqListUiState
    data class Error(val message: String?) : ReqListUiState
}

data class ReqListState(
    val tab: ReqRequesterType = ReqRequesterType.GENERAL,
    val sort: ReqSort = ReqSort.NEW,
    val view: ReqViewMode = ReqViewMode.GRID,
    val filter: ReqListFilter = ReqListFilter(),
    /** 숨긴 요청 목록을 보는 중. */
    val hiddenOnly: Boolean = false,
    val list: ReqListUiState = ReqListUiState.Loading,
    val total: Int = 0,
    /** 숨긴 요청 수(숨긴 목록에서는 그 목록의 수). 처음 읽기 전에는 null — 꼬리 줄 자리만 둔다. */
    val hiddenCount: Int? = null,
    val sidoCounts: Map<String, Int> = emptyMap(),
    /** [내 전공] — 서버가 준 내 전공(첫 번째). */
    val myCategoryIds: List<String> = emptyList(),
    /** [내 지역] — 대표 지역의 시·도 2자리. */
    val mySido: String? = null,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    /** 내 포인트(모르면 null) — 상세 시트 아래 줄. */
    val balance: Long? = null,
    /** 서버가 신규로 본 요청(직전 방문 뒤 안 본 것) — 카드 [신규] 배지. 열면 지운다. */
    val newIds: Set<Long> = emptySet(),
) {
    val items: List<ReqListItem> get() = (list as? ReqListUiState.Content)?.items.orEmpty()
}

sealed interface ReqListEvent {
    data class Hidden(val count: Int) : ReqListEvent
    data object Unhidden : ReqListEvent
    data object Failed : ReqListEvent
    data object Sent : ReqListEvent
    data object Declined : ReqListEvent
    /** ★ 12-19 링크(푸시 · 알림톡)로 온 요청을 찾았다 — 그 상세 시트를 연다. */
    data class OpenLink(val item: ReqListItem) : ReqListEvent
    /** ★ 12-19 링크로 온 요청이 마감 · 삭제돼 없다 — 목록에 짧은 알림. */
    data object LinkGone : ReqListEvent
}

/**
 * ★ 2026-12-18 레슨을 찾는 회원 새 목록 — 탭 · 필터 · 정렬 · 보기(기기에 기억) · 쪽 넘김 · 숨기기(되돌리기) · 보낸 뒤 그 카드만 바꾸기.
 *   보기 모드와 필터는 기기에 저장(KeyValueStore) — 회원이 바뀌면 그대로 두되 목록은 다시 읽는다.
 */
class ReqListViewModel(
    private val useCase: ReqListUseCase,
    private val prefs: KeyValueStore,
    private val regions: RegionRepository,
    private val points: PointsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ReqListState(
            tab = ReqRequesterType.entries.firstOrNull { it.code == prefs.getString(K_TAB) } ?: ReqRequesterType.GENERAL,
            sort = ReqSort.of(prefs.getString(K_SORT)),
            view = ReqViewMode.of(prefs.getString(K_VIEW)),
            filter = decodeFilter(prefs.getString(K_FILTER)),
            mySido = sidoOf(regions.active.value?.code),
        ),
    )
    val state: StateFlow<ReqListState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<ReqListEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ReqListEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var started = false

    /** 되돌리기 한 번 분량. */
    private data class LastHide(val item: ReqListItem, val mode: ReqHideMode, val before: List<ReqListItem>, val gone: List<ReqListItem>)
    private var lastHide: LastHide? = null

    init {
        onAccountChanged { lastHide = null; refresh(); loadPoints() }
        // ★ 2026-12-19 잔액은 앱 한 벌 저장소(PointBalanceStore)를 구독 — 이 화면은 따로 들지 않고 저장소가 바뀔 때마다 맞춘다.
        com.muyeon.app.ui.points.followBalance(this, points) { b -> _state.update { it.copy(balance = b) } }
    }

    fun onResume() {
        _state.update { it.copy(mySido = sidoOf(regions.active.value?.code)) }
        if (!started) { started = true; refresh() }
        loadPoints()
    }

    fun loadPoints() {
        viewModelScope.launch {
            when (val r = points.me()) {
                is ApiResult.Success -> _state.update { it.copy(balance = r.data.balance) }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun refresh(pull: Boolean = false) {
        loadJob?.cancel()
        val s = _state.value
        _state.update {
            it.copy(
                list = if (pull && it.list is ReqListUiState.Content) it.list else ReqListUiState.Loading,
                refreshing = pull, page = 0, hasMore = false, loadingMore = false,
            )
        }
        loadJob = viewModelScope.launch {
            val q = ReqListQuery(s.tab, s.filter, s.sort, s.hiddenOnly, 0)
            when (val r = useCase.page(q)) {
                is ApiResult.Success -> {
                    val p = r.data
                    _state.update {
                        it.copy(
                            list = if (p.items.isEmpty()) ReqListUiState.Empty else ReqListUiState.Content(p.items),
                            total = p.total, page = p.page, hasMore = p.hasMore, refreshing = false,
                            hiddenCount = if (it.hiddenOnly) it.hiddenCount else (p.hiddenCount ?: it.hiddenCount),
                            sidoCounts = if (it.hiddenOnly) it.sidoCounts else p.sidoCounts,
                            myCategoryIds = p.myCategoryIds.ifEmpty { it.myCategoryIds },
                            newIds = p.newIds,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(list = ReqListUiState.Error(r.message), refreshing = false) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.hasMore || s.loadingMore || s.list !is ReqListUiState.Content) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            when (val r = useCase.page(ReqListQuery(s.tab, s.filter, s.sort, s.hiddenOnly, s.page + 1))) {
                is ApiResult.Success -> _state.update { cur ->
                    val have = cur.items.map { it.id }.toSet()
                    cur.copy(
                        list = ReqListUiState.Content(cur.items + r.data.items.filterNot { it.id in have }),
                        page = r.data.page, hasMore = r.data.hasMore, loadingMore = false,
                        newIds = cur.newIds + r.data.newIds,
                    )
                }
                is ApiResult.Error -> _state.update { it.copy(loadingMore = false) }
            }
        }
    }

    /**
     * ★ 12-19 푸시 · 알림톡(/availableQuotes/:id)으로 왔을 때 — 지금 목록에 있으면 그것, 없으면 필터 없이 찾아본다.
     *   찾으면 [ReqListEvent.OpenLink](상세 시트), 없으면 [ReqListEvent.LinkGone](짧은 알림 · 목록은 그대로).
     */
    fun openLink(id: Long) {
        viewModelScope.launch {
            val item = _state.value.items.firstOrNull { it.id == id } ?: useCase.find(id)
            _events.emit(if (item != null) ReqListEvent.OpenLink(item) else ReqListEvent.LinkGone)
        }
    }

    fun selectTab(tab: ReqRequesterType) {
        if (tab == _state.value.tab) return
        prefs.putString(K_TAB, tab.code)
        _state.update { it.copy(tab = tab) }
        refresh()
    }

    fun selectSort(sort: ReqSort) {
        if (sort == _state.value.sort) return
        prefs.putString(K_SORT, sort.code)
        _state.update { it.copy(sort = sort) }
        refresh()
    }

    fun selectView(view: ReqViewMode) {
        prefs.putString(K_VIEW, view.key)
        _state.update { it.copy(view = view) }
    }

    fun applyFilter(f: ReqListFilter) {
        if (f == _state.value.filter) return
        prefs.putString(K_FILTER, encodeFilter(f))
        _state.update { it.copy(filter = f) }
        refresh()
    }

    /** 필터 시트 아래 [n건 보기] — 고르는 중인 값으로 수만 묻는다(목록은 그대로). */
    suspend fun previewCount(f: ReqListFilter): Int? {
        val s = _state.value
        return (useCase.page(ReqListQuery(s.tab, f, s.sort, false, 0)) as? ApiResult.Success)?.data?.total
    }

    fun showHidden(on: Boolean) {
        if (on == _state.value.hiddenOnly) return
        _state.update { it.copy(hiddenOnly = on) }
        refresh()
    }

    /** 카드를 열었다 — [신규] 배지를 지운다. 서버에도 알릴 것이면 true(iOS markSeen 과 같다). */
    fun markSeen(id: Long): Boolean {
        if (id !in _state.value.newIds) return false
        _state.update { it.copy(newIds = it.newIds - id) }
        return true
    }

    fun canHideRequester(item: ReqListItem): Boolean = useCase.canHideRequester(item)

    /** 숨기기 — 바로 목록에서 빼고(되돌리기 4초), 서버가 실패하면 되살린다. */
    fun hide(item: ReqListItem, mode: ReqHideMode) {
        val before = _state.value.items
        val m = if (mode == ReqHideMode.REQUESTER && !useCase.canHideRequester(item)) ReqHideMode.QUOTE else mode
        val (left, gone) = ReqCardRules.hide(before, item, m)
        lastHide = LastHide(item, m, before, gone)
        setItems(left)
        _state.update { it.copy(hiddenCount = (it.hiddenCount ?: 0) + gone.size, total = (it.total - gone.size).coerceAtLeast(0)) }
        _events.tryEmit(ReqListEvent.Hidden(gone.size))
        viewModelScope.launch {
            if (useCase.hide(item, m) is ApiResult.Error) {
                lastHide = null
                setItems(ReqCardRules.restore(_state.value.items, before, gone))
                _state.update { it.copy(hiddenCount = ((it.hiddenCount ?: 0) - gone.size).coerceAtLeast(0), total = it.total + gone.size) }
                _events.tryEmit(ReqListEvent.Failed)
            }
        }
    }

    /** [되돌리기]. */
    fun undoHide() {
        val h = lastHide ?: return
        lastHide = null
        setItems(ReqCardRules.restore(_state.value.items, h.before, h.gone))
        _state.update { it.copy(hiddenCount = ((it.hiddenCount ?: 0) - h.gone.size).coerceAtLeast(0), total = it.total + h.gone.size) }
        viewModelScope.launch { if (useCase.undo(h.item, h.mode) is ApiResult.Error) _events.tryEmit(ReqListEvent.Failed) }
    }

    /** 숨긴 목록 [다시 보이기]. 회원 숨김이면 그 회원의 다른 요청도 함께 풀린다 — 목록에서 같이 뺀다. */
    fun unhide(item: ReqListItem) {
        val before = _state.value.items
        val gone = before.filter { it.id == item.id || (item.hiddenBy == "requester" && item.requesterId != null && it.requesterId == item.requesterId && it.hiddenBy == "requester") }
        setItems(before - gone.toSet())
        _state.update { it.copy(hiddenCount = ((it.hiddenCount ?: 0) - gone.size).coerceAtLeast(0), total = (it.total - gone.size).coerceAtLeast(0)) }
        viewModelScope.launch {
            if (useCase.unhide(item) is ApiResult.Error) {
                setItems(ReqCardRules.restore(_state.value.items, before, gone))
                _state.update { it.copy(hiddenCount = (it.hiddenCount ?: 0) + gone.size, total = it.total + gone.size) }
                _events.tryEmit(ReqListEvent.Failed)
            } else _events.tryEmit(ReqListEvent.Unhidden)
        }
    }

    /** 견적 작성 화면이 보냄으로 돌아옴 — 그 카드만 '보낸 견적'으로, 포인트는 다시 묻는다. */
    fun onSent(quoteId: Long, declined: Boolean) {
        if (declined) {
            setItems(_state.value.items.filterNot { it.id == quoteId })
            _events.tryEmit(ReqListEvent.Declined)
        } else {
            setItems(ReqCardRules.markSent(_state.value.items, quoteId))
            _events.tryEmit(ReqListEvent.Sent)
        }
        loadPoints()
    }

    private fun setItems(items: List<ReqListItem>) {
        _state.update { it.copy(list = if (items.isEmpty()) ReqListUiState.Empty else ReqListUiState.Content(items)) }
    }

    companion object {
        const val K_VIEW = "reqList.view"
        const val K_SORT = "reqList.sort"
        const val K_TAB = "reqList.tab"
        const val K_FILTER = "reqList.filter"

        /** 대표 지역 코드 → 시·도 2자리(숫자일 때만). */
        fun sidoOf(code: String?): String? = code?.trim()?.takeIf { it.length >= 2 && it.take(2).all(Char::isDigit) }?.take(2)

        fun encodeFilter(f: ReqListFilter): String = JSONObject().apply {
            fun arr(k: String, s: Set<String>) = put(k, JSONArray(s.sorted()))
            arr("r", f.regionCodes); arr("c", f.categories); arr("d", f.days); arr("t", f.times)
            arr("f", f.formats); arr("k", f.classes); arr("m", f.methods)
            put("a", f.asap); put("n", f.notSent)
        }.toString()

        fun decodeFilter(s: String?): ReqListFilter = runCatching {
            val o = JSONObject(s ?: return ReqListFilter())
            fun set(k: String): Set<String> = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).ifBlank { null } }.toSet() }.orEmpty()
            ReqListFilter(set("r"), set("c"), set("d"), set("t"), set("f"), set("k"), set("m"), o.optBoolean("a"), o.optBoolean("n"))
        }.getOrDefault(ReqListFilter())
    }
}
