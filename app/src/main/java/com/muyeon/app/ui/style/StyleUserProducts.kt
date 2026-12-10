package com.muyeon.app.ui.style

import com.muyeon.app.ui.style.feed.hasName
import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleUserProduct

/**
 * ★ 2026-12-05 상대 스타일 페이지 [태그 상품] — 종류 칩마다 따로 된 목록.
 *   칩 한 장의 화면 상태는 4가지 중 하나(로딩 뼈대 · 내용 · 빈 화면 · 오류).
 */
sealed interface StyleProductUiState {
    /** 처음 보는 칩 — 2열 정사각 뼈대. */
    data object Loading : StyleProductUiState

    data class Content(
        val items: List<StyleUserProduct>,
        val cursor: CursorState,
        val loadingMore: Boolean = false,
        val moreError: String? = null,
    ) : StyleProductUiState

    data object Empty : StyleProductUiState

    /** 첫 쪽을 못 받음 — [다시 시도]. */
    data class Error(val message: String?) : StyleProductUiState
}

/**
 * 칩 한 장.
 * @param generation 첫 쪽을 다시 받을 때마다 +1 — 늦게 온 이전 응답(이어 받기 포함)을 버리는 표.
 */
data class StyleProductPage(
    val ui: StyleProductUiState = StyleProductUiState.Loading,
    val refreshing: Boolean = false,
    val generation: Int = 0,
)

/**
 * [태그 상품] 전체 묶음.
 * @param categories 서버 첫 쪽의 종류(개수 있는 것만, 고정 순서). 비었으면(옛 서버 포함) 칩 줄은 자리만.
 * @param selected 고른 칩 key — [ALL] 또는 종류 코드.
 */
data class StyleUserProducts(
    val categories: List<StyleCategory> = emptyList(),
    val selected: String = ALL,
    val pages: Map<String, StyleProductPage> = emptyMap(),
) {
    /** 종류가 2개 이상일 때만 칩 줄을 보인다(1개면 "전체"와 같다). */
    val chipsVisible: Boolean get() = categories.size >= 2

    /** 페이지 순서 — 칩 줄이 안 보이면 "전체" 한 장. */
    val keys: List<String> get() = if (chipsVisible) listOf(ALL) + categories.map { it.code } else listOf(ALL)

    fun page(key: String): StyleProductPage = pages[key] ?: StyleProductPage()

    fun with(key: String, page: StyleProductPage): StyleUserProducts = copy(pages = pages + (key to page))

    companion object {
        const val ALL = "all"

        /** 칩 key → 요청 category(전체는 null). */
        fun categoryOf(key: String): String? = key.takeIf { it != ALL }
    }
}

/** [태그 상품] 상태 바꾸기 규칙 — 모두 순수 함수(단위 시험: StyleUserProductsRulesTest). */
object StyleProductRules {
    /** 첫 쪽 요청 시작. 이미 내용·빈 화면이면 그대로 두고(당겨서·조용히) 없으면 뼈대. */
    fun startFirst(p: StyleProductPage, pull: Boolean): StyleProductPage = p.copy(
        ui = if (p.ui is StyleProductUiState.Content || p.ui is StyleProductUiState.Empty) p.ui else StyleProductUiState.Loading,
        refreshing = pull,
        generation = p.generation + 1,
    )

    /** 첫 쪽 결과 — 표가 다르면 버린다. 실패: 내용이 있으면 그대로 · 없으면 오류. */
    fun firstLoaded(p: StyleProductPage, gen: Int, fetch: CursorFetch<StyleUserProduct>): StyleProductPage {
        if (gen != p.generation) return p
        if (fetch.pages == 0) {
            val ui = if (p.ui is StyleProductUiState.Content || p.ui is StyleProductUiState.Empty) p.ui else StyleProductUiState.Error(fetch.error)
            return p.copy(ui = ui, refreshing = false)
        }
        val items = mergeCursorPage(emptyList(), fetch.items, replace = true) { it.tagId }
        val ui = if (items.isEmpty() && fetch.nextCursor == null) StyleProductUiState.Empty
        else StyleProductUiState.Content(items, CursorState.Initial.applied(fetch))
        return p.copy(ui = ui, refreshing = false)
    }

    /** 이어 받기를 시작해도 되나 — 내용 상태 · 다음 쪽 있음 · 이미 받는 중 아님. */
    fun canLoadMore(p: StyleProductPage): Boolean {
        val c = p.ui as? StyleProductUiState.Content ?: return false
        return !c.loadingMore && !p.refreshing && c.cursor.hasMore
    }

    fun startMore(p: StyleProductPage): StyleProductPage {
        val c = p.ui as? StyleProductUiState.Content ?: return p
        return p.copy(ui = c.copy(loadingMore = true, moreError = null, cursor = c.cursor.retrying()))
    }

    fun moreLoaded(p: StyleProductPage, gen: Int, fetch: CursorFetch<StyleUserProduct>): StyleProductPage {
        if (gen != p.generation) return p
        val c = p.ui as? StyleProductUiState.Content ?: return p
        return p.copy(
            ui = c.copy(
                items = mergeCursorPage(c.items, fetch.items, replace = false) { it.tagId },
                cursor = c.cursor.applied(fetch),
                loadingMore = false,
                moreError = fetch.error,
            ),
        )
    }

    /**
     * 첫 쪽의 categories 반영 — null(옛 서버)이면 그대로.
     *   고른 칩이 사라졌거나 칩 줄이 안 보이게 되면 "전체"로, 사라진 종류의 페이지는 버린다.
     */
    fun applyCategories(s: StyleUserProducts, categories: List<StyleCategory>?): StyleUserProducts {
        if (categories == null) return s
        val next = s.copy(categories = categories.filter { it.hasName })
        val keys = next.keys.toSet()
        val selected = if (s.selected in keys) s.selected else StyleUserProducts.ALL
        return next.copy(selected = selected, pages = s.pages.filterKeys { it in keys })
    }
}
