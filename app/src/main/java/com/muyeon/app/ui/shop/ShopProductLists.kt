package com.muyeon.app.ui.shop

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopProductCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 상품 목록 한 칸(하위 카테고리 하나 · 브랜드 탭 하나)의 진행 상태. */
data class ShopProductPage(
    val items: List<ShopProductCard> = emptyList(),
    val cursor: CursorState = CursorState.Initial,
    val total: Int = 0,
    val initialLoading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val moreError: String? = null,
) {
    /** 화면이 그릴 상태 하나 — 처음 받는 중 · 첫 장 실패 · 빈 목록 · 내용. */
    val ui: ShopUiState<List<ShopProductCard>>
        get() = when {
            items.isNotEmpty() -> ShopUiState.Content(items)
            initialLoading -> ShopUiState.Loading
            error != null -> ShopUiState.Error(error)
            cursor.loaded -> ShopUiState.Empty
            else -> ShopUiState.Loading
        }
    val canLoadMore: Boolean get() = cursor.canAutoLoad && !loadingMore && !initialLoading && !refreshing
}

/**
 * ★ 2026-12-06 상품 목록 여러 칸(키 = 하위 카테고리·브랜드 탭)을 한 번에 쥐는 도우미 — ViewModel 이 갖는다.
 *   처음·당겨서·이어서 받기, 중복 요청 막기, 새로 고치면 1페이지부터(StyleGridViewModel 과 같은 흐름).
 *   [fetch] 는 그 칸의 한 페이지를 받는다(조건은 ViewModel 이 지금 값으로 넣는다).
 */
class ShopProductLists<K>(
    private val scope: CoroutineScope,
    private val fetch: suspend (key: K, cursor: String?) -> ApiResult<ShopPage<ShopProductCard>>,
) {
    private val _pages = MutableStateFlow<Map<K, ShopProductPage>>(emptyMap())
    val pages: StateFlow<Map<K, ShopProductPage>> = _pages.asStateFlow()
    private val jobs = HashMap<K, Job>()
    /** 조건이 바뀔 때마다 올린다 — 옛 조건으로 늦게 온 응답은 버린다. */
    private var generation = 0L

    fun page(key: K): ShopProductPage = _pages.value[key] ?: ShopProductPage()

    /** 그 칸을 처음 볼 때만 받는다(이미 받았거나 받는 중이면 그대로). */
    fun ensure(key: K) {
        if (_pages.value.containsKey(key)) return
        refresh(key)
    }

    fun refresh(key: K, pull: Boolean = false) {
        jobs[key]?.cancel()
        val gen = generation
        _pages.update { m ->
            val cur = m[key] ?: ShopProductPage()
            m + (key to cur.copy(initialLoading = !pull && cur.items.isEmpty(), refreshing = pull, loadingMore = false, error = null, moreError = null))
        }
        jobs[key] = scope.launch {
            var total = -1
            val got = fetchCursorPages(null, emptySet<Long>(), { it.id }) { c -> fetch(key, c).map { p -> total = p.total; CursorPage(p.items, p.nextCursor) } }
            if (gen != generation) return@launch
            _pages.update { m ->
                val cur = m[key] ?: ShopProductPage()
                m + (key to cur.copy(
                    items = if (got.pages > 0) mergeCursorPage(cur.items, got.items, replace = true) { it.id } else cur.items,
                    cursor = CursorState.Initial.applied(got),
                    total = if (total >= 0) total else cur.total,
                    initialLoading = false,
                    refreshing = false,
                    error = if (got.pages == 0) got.error else null,
                ))
            }
        }
    }

    fun loadMore(key: K) {
        val cur = page(key)
        if (!cur.cursor.hasMore || cur.loadingMore || cur.initialLoading || cur.refreshing) return
        if (jobs[key]?.isActive == true) return
        val gen = generation
        _pages.update { m -> m + (key to cur.copy(loadingMore = true, moreError = null, cursor = cur.cursor.retrying())) }
        jobs[key] = scope.launch {
            val existing = cur.items.mapTo(HashSet()) { it.id }
            val got = fetchCursorPages(cur.cursor.nextCursor, existing, { it.id }) { c -> fetch(key, c).map { p -> CursorPage(p.items, p.nextCursor) } }
            if (gen != generation) return@launch
            _pages.update { m ->
                val now = m[key] ?: return@update m
                m + (key to now.copy(
                    items = mergeCursorPage(now.items, got.items, replace = false) { it.id },
                    cursor = now.cursor.applied(got),
                    loadingMore = false,
                    moreError = got.error,
                ))
            }
        }
    }

    /** 조건(필터·정렬)이 바뀌었다 — 모든 칸을 비우고 [keep] 칸만 다시 받는다. */
    fun resetAll(keep: K) {
        generation++
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        _pages.value = emptyMap()
        refresh(keep)
    }

    /** 관심이 바뀐 상품 줄만 고친다(모든 칸). */
    fun applyScrap(id: Long, scrapped: Boolean, count: Int) {
        _pages.update { m ->
            var changed = false
            val next = m.mapValues { (_, p) ->
                val items = p.items.withScrap(id, scrapped, count)
                if (items !== p.items) { changed = true; p.copy(items = items) } else p
            }
            if (changed) next else m
        }
    }
}
