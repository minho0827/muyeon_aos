package com.muyeon.app.ui.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopSort
import com.muyeon.domain.repository.ShopBenefitRepository
import com.muyeon.domain.repository.ShopRepository
import com.muyeon.app.ui.shop.benefit.ShopBenefitClaimState
import com.muyeon.app.ui.shop.benefit.ShopBenefitDelegate
import com.muyeon.app.ui.shop.benefit.ShopBenefitRules
import com.muyeon.app.ui.shop.benefit.ShopBenefitVariant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 브랜드 상세 탭 키 — 홈 · 전체 · 1단 카테고리(id). */
sealed interface ShopBrandTabKey {
    data object Home : ShopBrandTabKey
    data object All : ShopBrandTabKey
    data class Category(val id: Long, val name: String) : ShopBrandTabKey
}

data class ShopBrandDetailUi(
    val detail: ShopUiState<ShopBrandDetail> = ShopUiState.Loading,
    val query: ShopQuery = ShopQuery(),
    val sortOpen: Boolean = false,
    /** 필터 시트 보기(사이즈·가격대·색상) — 이 브랜드 상품 것만(서버 /shop/filters?brand=). */
    val options: ShopFilterOptions? = null,
    val scrapBusy: Boolean = false,
    val toast: ShopToast? = null,
    /** 이 화면에서 관심이 바뀌었다 — 돌아갈 때 앞 화면에 알린다. */
    val change: ShopScrapChange? = null,
    /** ★ 2026-12-22 혜택(할인 코드) — 받은 CODE_POOL 코드 · 받는 중. */
    val benefit: ShopBenefitClaimState = ShopBenefitClaimState(),
) {
    /** ★ 2026-12-22 혜택 배너 모양 — null 이면 배너 없음(옛 서버 · 혜택 없음 · 모르는 종류). */
    val benefitVariant: ShopBenefitVariant?
        get() = detail.dataOrNull()?.let { ShopBenefitRules.variant(it.benefit, it.mall, benefit) }

    val tabs: List<ShopBrandTabKey>
        get() = listOf(ShopBrandTabKey.Home, ShopBrandTabKey.All) +
            detail.dataOrNull()?.tabs.orEmpty().map { ShopBrandTabKey.Category(it.id, it.name) }
}

/**
 * ★ 2026-12-06 브랜드 상세 — 헤더(로고·이름·인증·관심 n·스타일 n) · [관심 저장][브랜드 공유] · Brand Story · 탭(홈/전체/카테고리).
 *   탭마다 목록을 따로 쥔다(밀어서 넘겨도 각자 스크롤·페이지 그대로).
 */
class ShopBrandDetailViewModel(
    savedState: SavedStateHandle,
    private val repo: ShopRepository,
    private val tokens: TokenStore,
    benefitRepo: ShopBenefitRepository,
) : ViewModel() {
    val brandId: Long = savedState.get<String>(ARG_ID)?.toLongOrNull() ?: 0L
    /** ★ 12-06 어디서 눌렀는지 — 서버 이용 기록용. */
    val from: String? = savedState.get<String>(ARG_FROM)?.takeIf { it.isNotBlank() }
    private val _state = MutableStateFlow(ShopBrandDetailUi())
    val state: StateFlow<ShopBrandDetailUi> = _state.asStateFlow()
    private val productBusy = HashSet<Long>()
    private var toastSeq = 0L

    val lists = ShopProductLists<ShopBrandTabKey>(viewModelScope) { key, cursor ->
        val base = _state.value.query
        val q = when (key) {
            ShopBrandTabKey.Home -> ShopQuery(sort = ShopSort.RECOMMEND)
            ShopBrandTabKey.All -> base
            is ShopBrandTabKey.Category -> base.copy(category = key.id)
        }
        repo.products(q, cursor, limit = if (key == ShopBrandTabKey.Home) HOME_LIMIT else 20, brandId = brandId)
    }

    val loggedIn: Boolean get() = ShopDataSwitch.loggedIn(tokens)

    /** ★ 2026-12-22 혜택 배너 — 복사 기록 · CODE_POOL 받기. */
    private val benefit = ShopBenefitDelegate(
        viewModelScope, benefitRepo, productId = null, from = "brand",
        read = { _state.value.benefit },
        write = { f -> _state.update { it.copy(benefit = f(it.benefit)) } },
        toast = { kind, arg -> _state.update { it.copy(toast = ShopToast(++toastSeq, kind, arg = arg)) } },
    )

    fun benefitCopied(text: String) { _state.value.detail.dataOrNull()?.benefit?.let { benefit.copied(it, text) } }
    /** 로그인 전이면 false(화면이 로그인으로). */
    fun claimBenefit(): Boolean = _state.value.detail.dataOrNull()?.benefit?.let { benefit.claim(it, loggedIn) } ?: true

    /** 필터 시트를 연 탭의 1단 카테고리(전체 탭은 null) — 숫자·보기를 그 범위로. */
    private var sheetCategory: Long? = null
    private var optionsKey: Long? = -1L

    /** 필터 시트 — 숫자는 이 브랜드 + 연 탭의 카테고리 범위로 0.3초 debounce 뒤 센다. */
    val filter = ShopFilterDraft(viewModelScope) { q -> repo.productCount(q.copy(category = sheetCategory), brandId) }

    init { load() }

    fun load() {
        if (_state.value.detail !is ShopUiState.Content) _state.update { it.copy(detail = ShopUiState.Loading) }
        viewModelScope.launch {
            when (val r = repo.brand(brandId, from)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(detail = ShopUiState.Content(r.data)) }
                    lists.ensure(ShopBrandTabKey.Home)
                }
                is ApiResult.Error -> _state.update { if (it.detail is ShopUiState.Content) it else it.copy(detail = ShopUiState.Error(r.message)) }
            }
        }
    }

    fun refresh(key: ShopBrandTabKey) {
        load()
        lists.refresh(key, pull = true)
    }

    fun ensure(key: ShopBrandTabKey) = lists.ensure(key)
    fun loadMore(key: ShopBrandTabKey) = lists.loadMore(key)
    fun retry(key: ShopBrandTabKey) = lists.refresh(key)

    /** 필터·정렬 시트를 연 탭 — 적용하면 이 탭부터 다시 받는다(다른 탭은 볼 때). */
    var activeKey: ShopBrandTabKey = ShopBrandTabKey.All
        private set

    fun setSortOpen(open: Boolean) = _state.update { it.copy(sortOpen = open) }
    fun openSort(current: ShopBrandTabKey) { activeKey = current; setSortOpen(true) }
    fun selectSort(sort: ShopSort, current: ShopBrandTabKey) {
        _state.update { it.copy(sortOpen = false) }
        if (sort == _state.value.query.sort) return
        applyQuery(_state.value.query.copy(sort = sort), current)
    }
    fun toggleOnSale(current: ShopBrandTabKey) = applyQuery(_state.value.query.let { it.copy(onSale = !it.onSale) }, current)
    fun toggleInStock(current: ShopBrandTabKey) = applyQuery(_state.value.query.let { it.copy(inStock = !it.inStock) }, current)

    private fun applyQuery(q: ShopQuery, current: ShopBrandTabKey) {
        if (q == _state.value.query) return
        _state.update { it.copy(query = q) }
        lists.resetAll(current)
    }

    // === 필터 시트(전체·카테고리 탭) ===
    fun openSheet(tab: ShopRules.FilterTab, current: ShopBrandTabKey) {
        activeKey = current
        sheetCategory = (current as? ShopBrandTabKey.Category)?.id
        filter.open(_state.value.query, tab, lists.page(current).total.takeIf { it > 0 })
        loadOptions(sheetCategory)
    }

    fun selectSheetTab(tab: ShopRules.FilterTab) = filter.selectTab(tab)
    fun editDraft(change: (ShopQuery) -> ShopQuery) = filter.edit(change)
    fun resetDraft() = filter.reset()
    fun applyDraft(current: ShopBrandTabKey) { filter.close()?.let { applyQuery(it, current) } }
    fun closeSheet() { filter.close() }
    fun resetFilters(current: ShopBrandTabKey) = applyQuery(_state.value.query.clearedSheetFilters(), current)

    private fun loadOptions(category: Long?) {
        if (optionsKey == category && _state.value.options != null) return
        optionsKey = category
        _state.update { it.copy(options = null) }
        viewModelScope.launch {
            val r = repo.filters(category, null, brandId)
            if (r is ApiResult.Success && optionsKey == category) _state.update { it.copy(options = r.data) }
        }
    }

    /** [관심 저장] — 요청 중에는 버튼을 끈다. 로그인 전이면 false. */
    fun toggleBrandScrap(): Boolean {
        if (!loggedIn) return false
        val d = _state.value.detail.dataOrNull() ?: return true
        if (_state.value.scrapBusy) return true
        val on = !d.row.scrapped
        setBrand(d, on, optimisticCount(d.row.scrapCount, on), busy = true)
        viewModelScope.launch {
            when (val r = repo.scrapBrand(brandId, on)) {
                is ApiResult.Success -> {
                    setBrand(d, r.data.scrapped, r.data.scrapCount, busy = false)
                    _state.update { it.copy(change = ShopScrapChange(ShopScrapChange.Kind.BRAND, brandId, r.data.scrapped, r.data.scrapCount)) }
                    toast(if (r.data.scrapped) ShopToast.Kind.BRAND_SAVED else ShopToast.Kind.UNSAVED, d.row.logoUrl, round = true)
                }
                is ApiResult.Error -> {
                    setBrand(d, d.row.scrapped, d.row.scrapCount, busy = false)
                    toast(ShopToast.Kind.FAILED)
                }
            }
        }
        return true
    }

    private fun setBrand(d: ShopBrandDetail, on: Boolean, count: Int, busy: Boolean) = _state.update {
        val cur = it.detail.dataOrNull() ?: d
        it.copy(detail = ShopUiState.Content(cur.copy(row = cur.row.copy(scrapped = on, scrapCount = count.coerceAtLeast(0)))), scrapBusy = busy)
    }

    fun toggleProductScrap(card: ShopProductCard): Boolean {
        if (!loggedIn) return false
        if (!productBusy.add(card.id)) return true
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
            productBusy.remove(card.id)
        }
        return true
    }

    fun applyChange(change: ShopScrapChange) {
        if (change.kind == ShopScrapChange.Kind.PRODUCT) lists.applyScrap(change.id, change.scrapped, change.count)
    }

    private fun toast(kind: ShopToast.Kind, image: String? = null, round: Boolean = false) =
        _state.update { it.copy(toast = ShopToast(++toastSeq, kind, image, round)) }

    companion object {
        const val ARG_ID = "id"
        const val ARG_FROM = "from"
        const val HOME_LIMIT = 12
    }
}

data class ShopProductDetailUi(
    val detail: ShopUiState<ShopProductDetail> = ShopUiState.Loading,
    val scrapBusy: Boolean = false,
    val toast: ShopToast? = null,
    val change: ShopScrapChange? = null,
    /** ★ 2026-12-22 혜택(할인 코드) — 받은 CODE_POOL 코드 · 받는 중. */
    val benefit: ShopBenefitClaimState = ShopBenefitClaimState(),
) {
    /** ★ 2026-12-22 혜택 배너 모양 — null 이면 배너 없음(옛 서버 · 혜택 없음 · 모르는 종류). */
    val benefitVariant: ShopBenefitVariant?
        get() = detail.dataOrNull()?.let { ShopBenefitRules.variant(it.benefit, it.mall, benefit) }
}

/** ★ 2026-12-06 상품 상세(영상에 없음 — 최소 구성): 사진 넘기기 · 브랜드 · 이름 · 가격 · 색상/사이즈 · [관심][쇼핑몰에서 보기]. */
class ShopProductDetailViewModel(
    savedState: SavedStateHandle,
    private val repo: ShopRepository,
    private val tokens: TokenStore,
    benefitRepo: ShopBenefitRepository,
) : ViewModel() {
    val productId: Long = savedState.get<String>(ARG_ID)?.toLongOrNull() ?: 0L
    /** ★ 12-06 어디서 눌렀는지 — 상세 요청과 쇼핑몰 나가기 주소에 붙인다. */
    val from: String? = savedState.get<String>(ARG_FROM)?.takeIf { it.isNotBlank() }
    private val _state = MutableStateFlow(ShopProductDetailUi())
    val state: StateFlow<ShopProductDetailUi> = _state.asStateFlow()
    private var toastSeq = 0L

    val loggedIn: Boolean get() = ShopDataSwitch.loggedIn(tokens)

    /** ★ 2026-12-22 혜택 배너 · [공식몰 열기] 자동 복사 — 기록에 상품 id · 누른 곳(product)을 붙인다. */
    private val benefit = ShopBenefitDelegate(
        viewModelScope, benefitRepo, productId = productId, from = "product",
        read = { _state.value.benefit },
        write = { f -> _state.update { it.copy(benefit = f(it.benefit)) } },
        toast = { kind, arg -> _state.update { it.copy(toast = ShopToast(++toastSeq, kind, arg = arg)) } },
    )

    fun benefitCopied(text: String) { _state.value.detail.dataOrNull()?.benefit?.let { benefit.copied(it, text) } }
    /** 로그인 전이면 false(화면이 로그인으로). */
    fun claimBenefit(): Boolean = _state.value.detail.dataOrNull()?.benefit?.let { benefit.claim(it, loggedIn) } ?: true
    /** [공식몰 열기] — 자동 복사할 코드(없으면 null). 기록은 여기서 보낸다. */
    fun mallOpening(): String? = benefit.mallOpening(_state.value.detail.dataOrNull()?.benefit)

    init { load() }

    fun load() {
        _state.update { it.copy(detail = ShopUiState.Loading) }
        viewModelScope.launch {
            val r = repo.product(productId, from)
            _state.update { it.copy(detail = if (r is ApiResult.Success) ShopUiState.Content(r.data) else ShopUiState.Error((r as ApiResult.Error).message)) }
        }
    }

    fun toggleScrap(): Boolean {
        if (!loggedIn) return false
        val d = _state.value.detail.dataOrNull() ?: return true
        if (_state.value.scrapBusy) return true
        val on = !d.card.scrapped
        set(d, on, optimisticCount(d.card.scrapCount, on), busy = true)
        viewModelScope.launch {
            when (val r = repo.scrapProduct(productId, on)) {
                is ApiResult.Success -> {
                    set(d, r.data.scrapped, r.data.scrapCount, busy = false)
                    _state.update { it.copy(change = ShopScrapChange(ShopScrapChange.Kind.PRODUCT, productId, r.data.scrapped, r.data.scrapCount), toast = ShopToast(++toastSeq, if (r.data.scrapped) ShopToast.Kind.PRODUCT_SAVED else ShopToast.Kind.UNSAVED, d.card.thumbnailUrl)) }
                }
                is ApiResult.Error -> {
                    set(d, d.card.scrapped, d.card.scrapCount, busy = false)
                    _state.update { it.copy(toast = ShopToast(++toastSeq, ShopToast.Kind.FAILED)) }
                }
            }
        }
        return true
    }

    private fun set(d: ShopProductDetail, on: Boolean, count: Int, busy: Boolean) = _state.update {
        val cur = it.detail.dataOrNull() ?: d
        it.copy(detail = ShopUiState.Content(cur.copy(card = cur.card.copy(scrapped = on, scrapCount = count.coerceAtLeast(0)))), scrapBusy = busy)
    }

    companion object {
        const val ARG_ID = "id"
        const val ARG_FROM = "from"
    }
}
