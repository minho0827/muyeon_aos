package com.muyeon.app.ui.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 카테고리 페이지가 바뀐 방법 — 화면이 넘김 애니메이션을 고른다(레일 탭은 바로, 당기기는 아래·위에서 올라옴). */
enum class ShopPageMove { NONE, NEXT, PREV }

data class ShopBrowseUi(
    val categories: ShopUiState<List<ShopCategory>> = ShopUiState.Loading,
    val selected: Int = 0,
    val move: ShopPageMove = ShopPageMove.NONE,
    val homes: Map<Long, ShopUiState<ShopCategoryHome>> = emptyMap(),
    val refreshing: Boolean = false,
    val toast: ShopToast? = null,
) {
    val categoryList: List<ShopCategory> get() = categories.dataOrNull().orEmpty()
    val current: ShopCategory? get() = categoryList.getOrNull(selected)
    fun homeOf(id: Long): ShopUiState<ShopCategoryHome> = homes[id] ?: ShopUiState.Loading
}

/** 카테고리 · 브랜드 화면 — 카테고리 탭(레일 + 페이지). 브랜드 탭은 [ShopBrandTabViewModel]. */
class ShopBrowseViewModel(
    private val savedState: SavedStateHandle,
    private val repo: ShopRepository,
    private val tokens: TokenStore,
) : ViewModel() {
    private val _state = MutableStateFlow(ShopBrowseUi(selected = savedState[KEY_SELECTED] ?: 0))
    val state: StateFlow<ShopBrowseUi> = _state.asStateFlow()
    private val homeJobs = HashMap<Long, Job>()
    private val scrapBusy = HashSet<Long>()
    private var toastSeq = 0L

    val loggedIn: Boolean get() = ShopDataSwitch.loggedIn(tokens)

    init { loadCategories() }

    fun loadCategories(pull: Boolean = false) {
        if (!pull) _state.update { it.copy(categories = ShopUiState.Loading) } else _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            when (val r = repo.categories()) {
                is ApiResult.Success -> {
                    val list = r.data
                    _state.update {
                        it.copy(
                            categories = if (list.isEmpty()) ShopUiState.Empty else ShopUiState.Content(list),
                            selected = it.selected.coerceIn(0, (list.size - 1).coerceAtLeast(0)),
                            refreshing = false,
                            homes = if (pull) emptyMap() else it.homes,
                        )
                    }
                    _state.value.current?.let { loadHome(it.id, force = pull) }
                }
                is ApiResult.Error -> _state.update {
                    if (pull && it.categories is ShopUiState.Content) it.copy(refreshing = false) else it.copy(categories = ShopUiState.Error(r.message), refreshing = false)
                }
            }
        }
    }

    /** 레일 탭([ShopPageMove.NONE]) · 끝에서 당기기(NEXT/PREV) — 레일 표시는 바로 바뀐다. */
    fun select(index: Int, move: ShopPageMove = ShopPageMove.NONE) {
        val list = _state.value.categoryList
        if (index !in list.indices || index == _state.value.selected) return
        savedState[KEY_SELECTED] = index
        _state.update { it.copy(selected = index, move = move) }
        loadHome(list[index].id)
    }

    fun next() = select(_state.value.selected + 1, ShopPageMove.NEXT)
    fun prev() = select(_state.value.selected - 1, ShopPageMove.PREV)

    fun loadHome(id: Long, force: Boolean = false) {
        val cur = _state.value.homes[id]
        if (!force && (cur is ShopUiState.Content || homeJobs[id]?.isActive == true)) return
        if (cur !is ShopUiState.Content) _state.update { it.copy(homes = it.homes + (id to ShopUiState.Loading)) }
        homeJobs[id] = viewModelScope.launch {
            val r = repo.categoryHome(id)
            _state.update {
                val ui: ShopUiState<ShopCategoryHome> = when (r) {
                    is ApiResult.Success -> {
                        val h = r.data
                        if (h.children.isEmpty() && h.brands.isEmpty() && h.popular.isEmpty()) ShopUiState.Empty else ShopUiState.Content(h)
                    }
                    is ApiResult.Error -> if (cur is ShopUiState.Content) cur else ShopUiState.Error(r.message)
                }
                it.copy(homes = it.homes + (id to ui))
            }
        }
    }

    fun refreshCurrent() {
        _state.value.current?.let { loadHome(it.id, force = true) } ?: loadCategories()
    }

    /** 인기 상품 관심 — 바로 바꿔 보이고, 실패하면 되돌린다. 로그인 전이면 false(화면이 로그인으로). */
    fun toggleScrap(card: ShopProductCard): Boolean {
        if (!loggedIn) return false
        if (!scrapBusy.add(card.id)) return true
        val on = !card.scrapped
        applyScrap(card.id, on, optimisticCount(card.scrapCount, on))
        viewModelScope.launch {
            when (val r = repo.scrapProduct(card.id, on)) {
                is ApiResult.Success -> {
                    applyScrap(card.id, r.data.scrapped, r.data.scrapCount)
                    showToast(if (r.data.scrapped) ShopToast.Kind.PRODUCT_SAVED else ShopToast.Kind.UNSAVED, card.thumbnailUrl)
                }
                is ApiResult.Error -> {
                    applyScrap(card.id, card.scrapped, card.scrapCount)
                    showToast(ShopToast.Kind.FAILED)
                }
            }
            scrapBusy.remove(card.id)
        }
        return true
    }

    /** 상세에서 돌아온 결과 — 그 줄만. */
    fun applyScrap(id: Long, scrapped: Boolean, count: Int) {
        _state.update { s ->
            var changed = false
            val homes = s.homes.mapValues { (_, h) ->
                val c = h as? ShopUiState.Content ?: return@mapValues h
                val popular = c.data.popular.withScrap(id, scrapped, count)
                if (popular !== c.data.popular) { changed = true; ShopUiState.Content(c.data.copy(popular = popular)) } else h
            }
            if (changed) s.copy(homes = homes) else s
        }
    }

    fun applyChange(change: ShopScrapChange) {
        if (change.kind == ShopScrapChange.Kind.PRODUCT) applyScrap(change.id, change.scrapped, change.count)
    }

    private fun showToast(kind: ShopToast.Kind, image: String? = null) = _state.update { it.copy(toast = ShopToast(++toastSeq, kind, image)) }

    companion object {
        const val KEY_SELECTED = "shop.selected"
    }
}
