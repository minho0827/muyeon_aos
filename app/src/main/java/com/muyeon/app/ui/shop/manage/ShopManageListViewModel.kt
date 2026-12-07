package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.SHOP_MANAGE_LOCKED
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
    /** null = 전체(브랜드가 여러 개일 때 '전체' 칩). */
    val brandId: Long? = null,
    /** 상태 탭 — 판매중 · 품절 · 숨김(iOS 와 같이 '전체' 탭은 없다). */
    val status: ShopManageStatus = ShopManageStatus.ON_SALE,
    val query: String = "",
    val rows: List<ShopManageRow> = emptyList(),
    val total: Int = 0,
    val nextCursor: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    /** 상태 바꾸기 시트를 연 줄. */
    val statusSheet: ShopManageRow? = null,
    val busyIds: Set<Long> = emptySet(),
    /** 아래 알림(문구 res 또는 서버 문구) — seq 가 바뀔 때마다 한 번. */
    val message: Message? = null,
) {
    /** [argRes] 가 있으면 문구 %s 자리에 그 문구를 넣는다(상태 이름). */
    data class Message(val seq: Long, val res: Int? = null, val text: String? = null, val argRes: Int? = null)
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
                    // 진입 브랜드가 내 것이 아니면 전체로, 하나뿐이면 그 브랜드.
                    val pick = list.firstOrNull { it.id == _state.value.brandId }?.id ?: list.singleOrNull()?.id
                    _state.update { it.copy(brandsLoading = false, brands = list, brandId = pick) }
                    access?.refresh()
                    if (list.isNotEmpty()) reload()
                }
                // 403 = 관리할 브랜드가 없다(빈 화면).
                is ApiResult.Error -> _state.update { if (r.statusCode == 403) it.copy(brandsLoading = false, brands = emptyList()) else it.copy(brandsLoading = false, error = r.message) }
            }
        }
    }

    fun selectBrand(id: Long?) {
        if (id == _state.value.brandId) return
        _state.update { it.copy(brandId = id) }
        reload()
    }

    fun selectStatus(s: ShopManageStatus) {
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

    /** 처음부터 다시 읽기. [pull] = 당겨서 새로 고침(목록은 그대로 두고 위 표시만). */
    fun reload(pull: Boolean = false) {
        val s = _state.value
        if (s.brands.isEmpty()) return
        listJob?.cancel()
        _state.update { if (pull) it.copy(refreshing = true, error = null) else it.copy(loading = true, error = null) }
        listJob = viewModelScope.launch {
            when (val r = repo.products(s.brandId, s.status, s.query, null, PAGE)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, refreshing = false, rows = r.data.items, total = r.data.total, nextCursor = r.data.nextCursor) }
                is ApiResult.Error -> _state.update { it.copy(loading = false, refreshing = false, error = r.message) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        val cursor = s.nextCursor ?: return
        if (s.loading || s.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        listJob = viewModelScope.launch {
            when (val r = repo.products(s.brandId, s.status, s.query, cursor, PAGE)) {
                is ApiResult.Success -> _state.update { st ->
                    val seen = st.rows.map { it.id }.toHashSet()
                    st.copy(loadingMore = false, rows = st.rows + r.data.items.filter { it.id !in seen }, nextCursor = r.data.nextCursor, total = r.data.total)
                }
                is ApiResult.Error -> _state.update { it.copy(loadingMore = false) }
            }
        }
    }

    /** 운영자가 숨긴 상품은 상태 메뉴를 열지 않는다. */
    fun openStatusSheet(row: ShopManageRow?) { if (row?.adminLocked != true) _state.update { it.copy(statusSheet = row) } }

    /** 상태 바꾸기 — 같은 줄을 두 번 누르면 두 번째는 버린다. 지금 탭 조건과 안 맞으면 줄을 뺀다. */
    fun changeStatus(row: ShopManageRow, to: ShopManageStatus) {
        _state.update { it.copy(statusSheet = null) }
        if (row.status == to || row.adminLocked || row.id in _state.value.busyIds) return
        _state.update { it.copy(busyIds = it.busyIds + row.id) }
        viewModelScope.launch {
            when (val r = repo.setStatus(row.id, to)) {
                is ApiResult.Success -> _state.update { st ->
                    val keep = st.status == to
                    st.copy(
                        busyIds = st.busyIds - row.id,
                        rows = if (keep) st.rows.map { if (it.id == row.id) it.copy(status = to) else it } else st.rows.filterNot { it.id == row.id },
                        total = if (keep) st.total else (st.total - 1).coerceAtLeast(0),
                        message = ShopManageListState.Message(++msgSeq, res = R.string.shop_manage_status_changed, argRes = statusRes(to)),
                    )
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(busyIds = it.busyIds - row.id, message = ShopManageListState.Message(++msgSeq, text = r.message)) }
                    // 그사이 운영자가 잠갔다 — 서버 문구를 보여 주고 그 줄만 다시 읽어 잠금 표시로 바꾼다.
                    if (r.code == SHOP_MANAGE_LOCKED) refreshRow(row.id)
                }
            }
        }
    }

    /** 한 줄만 다시 읽기(상세 GET) — 잠금 · 상태를 맞추고, 지금 탭과 안 맞으면 뺀다. 못 읽으면 적어도 잠금 표시는 붙인다. */
    private fun refreshRow(id: Long) {
        viewModelScope.launch {
            val fresh = (repo.product(id) as? ApiResult.Success)?.data
            _state.update { st ->
                val rows = st.rows.mapNotNull { r ->
                    when {
                        r.id != id -> r
                        fresh == null -> r.copy(adminLocked = true)
                        fresh.status != st.status -> null
                        else -> r.copy(adminLocked = fresh.adminLocked, status = fresh.status)
                    }
                }
                st.copy(rows = rows, total = (st.total - (st.rows.size - rows.size)).coerceAtLeast(0))
            }
        }
    }

    /** 등록·수정 화면에서 돌아옴 — 최근 수정 순이라 처음부터 다시 읽는다. */
    fun applyResult(r: ShopManageResult) {
        if (r.changedOnly) { refreshRow(r.id); return }
        _state.update { it.copy(message = ShopManageListState.Message(++msgSeq, res = if (r.created) R.string.shop_manage_saved_new else R.string.shop_manage_saved)) }
        reload()
    }

    /** ★ 12-07 [내 브랜드 정보] — 고른 브랜드(하나뿐이면 그 브랜드). '전체' 면 위 칩에서 먼저 고르라는 알림을 띄우고 null. */
    fun brandForProfile(): Long? {
        val s = _state.value
        val id = s.brandId ?: s.brands.singleOrNull()?.id
        if (id == null) _state.update { it.copy(message = ShopManageListState.Message(++msgSeq, res = R.string.shop_brand_profile_pick_brand)) }
        return id
    }

    /** ★ 12-07 브랜드 정보 화면에서 저장함 — 브랜드 칩 이름만 새로 읽는다(상품 목록은 그대로). */
    fun applyBrandProfileChanged(@Suppress("UNUSED_PARAMETER") brandId: Long) {
        viewModelScope.launch {
            (repo.brands() as? ApiResult.Success)?.let { r -> if (r.data.isNotEmpty()) _state.update { it.copy(brands = r.data) } }
            access?.refresh()
        }
    }

    companion object {
        fun statusRes(s: ShopManageStatus): Int = when (s) {
            ShopManageStatus.ON_SALE -> R.string.shop_manage_status_on_sale
            ShopManageStatus.SOLD_OUT -> R.string.shop_manage_status_sold_out
            ShopManageStatus.HIDDEN -> R.string.shop_manage_status_hidden
        }
        const val ARG_BRAND = "brand"
        const val PAGE = 20
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
