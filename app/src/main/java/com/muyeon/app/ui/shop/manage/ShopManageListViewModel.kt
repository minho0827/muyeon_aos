package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.repository.ShopManageRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopManageListState(
    val brandsLoading: Boolean = true,
    val brands: List<ShopManageBrand> = emptyList(),
    val brandId: Long? = null,
    /** null = 전체. */
    val status: ShopManageStatus? = null,
    val query: String = "",
    val rows: List<ShopManageRow> = emptyList(),
    val total: Int = 0,
    val nextCursor: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** 상태 바꾸기 시트를 연 줄. */
    val statusSheet: ShopManageRow? = null,
    val busyIds: Set<Long> = emptySet(),
    /** 아래 알림(문구 res 또는 서버 문구) — seq 가 바뀔 때마다 한 번. */
    val message: Message? = null,
) {
    data class Message(val seq: Long, val res: Int? = null, val text: String? = null)
    val noBrand: Boolean get() = !brandsLoading && brands.isEmpty()
}

/**
 * ★ 2026-12-06 내 브랜드 상품 목록(최근 수정 순). 브랜드가 둘 이상이면 위 칩으로 고른다.
 *   진입 인자 [ARG_BRAND] — 브랜드 상세 [상품 관리] 에서 오면 그 브랜드부터.
 */
@OptIn(FlowPreview::class)
class ShopManageListViewModel(
    handle: SavedStateHandle,
    private val repo: ShopManageRepository,
    private val access: ShopManageAccess? = null,
) : ViewModel() {
    private val argBrand: Long? = handle.get<String>(ARG_BRAND)?.toLongOrNull() ?: handle.get<Long>(ARG_BRAND)
    private val _state = MutableStateFlow(ShopManageListState(brandId = argBrand))
    val state: StateFlow<ShopManageListState> = _state.asStateFlow()
    private var listJob: Job? = null
    private var searchJob: Job? = null
    private var msgSeq = 0L

    init { loadBrands() }

    fun loadBrands() {
        _state.update { it.copy(brandsLoading = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.brands()) {
                is ApiResult.Success -> {
                    val list = r.data
                    val pick = list.firstOrNull { it.id == _state.value.brandId }?.id ?: list.firstOrNull()?.id
                    _state.update { it.copy(brandsLoading = false, brands = list, brandId = pick) }
                    access?.refresh()
                    if (pick != null) reload()
                }
                is ApiResult.Error -> _state.update { it.copy(brandsLoading = false, error = r.message) }
            }
        }
    }

    fun selectBrand(id: Long) {
        if (id == _state.value.brandId) return
        _state.update { it.copy(brandId = id) }
        reload()
    }

    fun selectStatus(s: ShopManageStatus?) {
        if (s == _state.value.status) return
        _state.update { it.copy(status = s) }
        reload()
    }

    /** 글자를 칠 때마다 0.3초 기다렸다 찾는다. */
    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(SEARCH_DEBOUNCE_MS); reload() }
    }

    fun reload() {
        val s = _state.value
        val brand = s.brandId ?: return
        listJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        listJob = viewModelScope.launch {
            when (val r = repo.products(brand, s.status, s.query, null, PAGE)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, rows = r.data.items, total = r.data.total, nextCursor = r.data.nextCursor) }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        val cursor = s.nextCursor ?: return
        val brand = s.brandId ?: return
        if (s.loading || s.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        listJob = viewModelScope.launch {
            when (val r = repo.products(brand, s.status, s.query, cursor, PAGE)) {
                is ApiResult.Success -> _state.update { st ->
                    val seen = st.rows.map { it.id }.toHashSet()
                    st.copy(loadingMore = false, rows = st.rows + r.data.items.filter { it.id !in seen }, nextCursor = r.data.nextCursor, total = r.data.total)
                }
                is ApiResult.Error -> _state.update { it.copy(loadingMore = false) }
            }
        }
    }

    fun openStatusSheet(row: ShopManageRow?) = _state.update { it.copy(statusSheet = row) }

    /** 상태 바꾸기 — 같은 줄을 두 번 누르면 두 번째는 버린다. 지금 탭 조건과 안 맞으면 줄을 뺀다. */
    fun changeStatus(row: ShopManageRow, to: ShopManageStatus) {
        _state.update { it.copy(statusSheet = null) }
        if (row.status == to || row.id in _state.value.busyIds) return
        _state.update { it.copy(busyIds = it.busyIds + row.id) }
        viewModelScope.launch {
            when (val r = repo.setStatus(row.id, to)) {
                is ApiResult.Success -> _state.update { st ->
                    val keep = st.status == null || st.status == to
                    st.copy(
                        busyIds = st.busyIds - row.id,
                        rows = if (keep) st.rows.map { if (it.id == row.id) it.copy(status = to) else it } else st.rows.filterNot { it.id == row.id },
                        total = if (keep) st.total else (st.total - 1).coerceAtLeast(0),
                        message = ShopManageListState.Message(++msgSeq, res = R.string.shop_manage_status_changed),
                    )
                }
                is ApiResult.Error -> _state.update { it.copy(busyIds = it.busyIds - row.id, message = ShopManageListState.Message(++msgSeq, text = r.message)) }
            }
        }
    }

    /** 등록·수정 화면에서 돌아옴 — 최근 수정 순이라 처음부터 다시 읽는다. */
    fun applyResult(r: ShopManageResult) {
        _state.update { it.copy(message = ShopManageListState.Message(++msgSeq, res = if (r.created) R.string.shop_manage_created else R.string.shop_manage_updated)) }
        reload()
    }

    companion object {
        const val ARG_BRAND = "brand"
        const val PAGE = 20
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
