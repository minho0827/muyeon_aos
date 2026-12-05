package com.muyeon.app.ui.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopSort
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopProductListUi(
    val title: String = "",
    val subs: List<ShopCategory> = emptyList(),
    /** 고른 하위 카테고리 — [ALL] 이면 전체. */
    val sub: Long = ALL,
    val query: ShopQuery = ShopQuery(),
    val options: ShopFilterOptions? = null,
    val sortOpen: Boolean = false,
    val subPanelOpen: Boolean = false,
    val toast: ShopToast? = null,
) {
    /** 하위 탭 순서(전체 + 2단) — 페이저 칸 번호와 같다. */
    val subKeys: List<Long> get() = listOf(ALL) + subs.map { it.id }

    companion object { const val ALL = 0L }
}

/**
 * ★ 2026-12-06 상품 목록 — 하위 카테고리 탭(페이저 칸마다 목록) · 필터 칩 · 체크 줄 · 정렬 · 필터 시트.
 *   인자: category(1단 id, 꼭), sub(2단, 선택), title(위 바 이름, 받기 전에 먼저 그린다).
 */
class ShopProductListViewModel(
    private val savedState: SavedStateHandle,
    private val repo: ShopRepository,
    private val tokens: TokenStore,
) : ViewModel() {
    val category: Long = savedState.get<String>(ARG_CATEGORY)?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(
        ShopProductListUi(
            title = savedState.get<String>(ARG_TITLE).orEmpty(),
            sub = savedState.get<Long>(KEY_SUB) ?: savedState.get<String>(ARG_SUB)?.toLongOrNull() ?: ShopProductListUi.ALL,
            query = ShopQuery(category = category, sort = savedState.get<String>(KEY_SORT)?.let { s -> ShopSort.entries.firstOrNull { it.name == s } } ?: ShopSort.RECOMMEND),
        ),
    )
    val state: StateFlow<ShopProductListUi> = _state.asStateFlow()

    val lists = ShopProductLists<Long>(viewModelScope) { sub, cursor ->
        repo.products(_state.value.query.copy(sub = sub.takeIf { it != ShopProductListUi.ALL }), cursor)
    }

    /** 필터 시트(고르는 중인 조건 · 버튼 숫자) — 숫자는 0.3초 debounce 뒤 그 하위 카테고리 범위로 센다. */
    val filter = ShopFilterDraft(viewModelScope) { q -> repo.productCount(q.copy(sub = _state.value.sub.takeIf { it != ShopProductListUi.ALL })) }
    private var optionsKey: Long? = null
    private val scrapBusy = HashSet<Long>()
    private var toastSeq = 0L

    val loggedIn: Boolean get() = ShopDataSwitch.loggedIn(tokens)

    init {
        loadSubs()
        lists.ensure(_state.value.sub)
    }

    private fun loadSubs() {
        viewModelScope.launch {
            val r = repo.categories()
            if (r is ApiResult.Success) {
                val top = r.data.firstOrNull { it.id == category }
                _state.update { s ->
                    val subs = top?.children.orEmpty()
                    s.copy(
                        title = top?.name?.takeIf { it.isNotBlank() } ?: s.title,
                        subs = subs,
                        sub = if (s.sub == ShopProductListUi.ALL || subs.any { it.id == s.sub }) s.sub else ShopProductListUi.ALL,
                    )
                }
            }
        }
    }

    // === 하위 카테고리 ===
    fun selectSub(sub: Long) {
        if (sub == _state.value.sub) { _state.update { it.copy(subPanelOpen = false) }; return }
        savedState[KEY_SUB] = sub
        _state.update { it.copy(sub = sub, subPanelOpen = false) }
        lists.ensure(sub)
    }

    fun setSubPanel(open: Boolean) = _state.update { it.copy(subPanelOpen = open) }

    // === 목록 ===
    fun refresh(sub: Long = _state.value.sub) = lists.refresh(sub, pull = true)
    fun retry(sub: Long = _state.value.sub) = lists.refresh(sub)
    fun loadMore(sub: Long) = lists.loadMore(sub)
    fun ensure(sub: Long) = lists.ensure(sub)

    // === 체크 줄 · 정렬 ===
    fun toggleOnSale() = apply(_state.value.query.let { it.copy(onSale = !it.onSale) })
    fun toggleInStock() = apply(_state.value.query.let { it.copy(inStock = !it.inStock) })
    fun setSortOpen(open: Boolean) = _state.update { it.copy(sortOpen = open) }
    fun selectSort(sort: ShopSort) {
        _state.update { it.copy(sortOpen = false) }
        if (sort == _state.value.query.sort) return
        savedState[KEY_SORT] = sort.name
        apply(_state.value.query.copy(sort = sort))
    }

    /** 칩 줄 ↻ — 시트 필터만 비운다(체크 줄·정렬은 남는다). */
    fun resetFilters() = apply(_state.value.query.clearedSheetFilters())

    private fun apply(q: ShopQuery) {
        if (q == _state.value.query) return
        _state.update { it.copy(query = q) }
        lists.resetAll(_state.value.sub)
    }

    // === 필터 시트 ===
    fun openSheet(tab: ShopRules.FilterTab) {
        filter.open(_state.value.query, tab, lists.page(_state.value.sub).total.takeIf { it > 0 })
        loadOptions()
    }

    fun selectSheetTab(tab: ShopRules.FilterTab) = filter.selectTab(tab)
    fun editDraft(change: (ShopQuery) -> ShopQuery) = filter.edit(change)
    fun resetDraft() = filter.reset()
    fun applyDraft() { filter.close()?.let { apply(it) } }
    fun closeSheet() { filter.close() }

    private fun loadOptions() {
        val key = _state.value.sub
        if (optionsKey == key && _state.value.options != null) return
        optionsKey = key
        viewModelScope.launch {
            val r = repo.filters(category, key.takeIf { it != ShopProductListUi.ALL })
            if (r is ApiResult.Success && optionsKey == key) _state.update { it.copy(options = r.data) }
        }
    }

    // === 관심 ===
    fun toggleScrap(card: ShopProductCard): Boolean {
        if (!loggedIn) return false
        if (!scrapBusy.add(card.id)) return true
        val on = !card.scrapped
        lists.applyScrap(card.id, on, optimisticCount(card.scrapCount, on))
        viewModelScope.launch {
            when (val r = repo.scrapProduct(card.id, on)) {
                is ApiResult.Success -> {
                    lists.applyScrap(card.id, r.data.scrapped, r.data.scrapCount)
                    toast(if (r.data.scrapped) ShopToast.Kind.PRODUCT_SAVED else ShopToast.Kind.UNSAVED, card.thumbnailUrl)
                }
                is ApiResult.Error -> {
                    lists.applyScrap(card.id, card.scrapped, card.scrapCount)
                    toast(ShopToast.Kind.FAILED)
                }
            }
            scrapBusy.remove(card.id)
        }
        return true
    }

    fun applyChange(change: ShopScrapChange) {
        if (change.kind == ShopScrapChange.Kind.PRODUCT) lists.applyScrap(change.id, change.scrapped, change.count)
    }

    private fun toast(kind: ShopToast.Kind, image: String? = null) = _state.update { it.copy(toast = ShopToast(++toastSeq, kind, image)) }

    companion object {
        const val ARG_CATEGORY = "category"
        const val ARG_SUB = "sub"
        const val ARG_TITLE = "title"
        private const val KEY_SUB = "shop.list.sub"
        private const val KEY_SORT = "shop.list.sort"
    }
}
