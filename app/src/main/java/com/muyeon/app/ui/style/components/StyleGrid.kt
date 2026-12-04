package com.muyeon.app.ui.style.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.style.StyleGridUiState
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleCard

/**
 * ★ 2026-12-05 스타일 2열 사진 격자(메이슨리) — PACERA StyleHubScreen 의 LazyVerticalStaggeredGrid.
 *   [header] 는 두 칸을 다 쓰는 맨 위 줄(정렬 칩·합계 등), [empty] 는 빈 목록·실패 안내.
 */
@Composable
fun StyleGrid(
    state: StyleGridUiState,
    gridState: LazyStaggeredGridState,
    onOpen: (StyleCard) -> Unit,
    onLoadMore: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    /** ★ 12-05 카드 작성자 줄 누름 → 상대 스타일 페이지(null 이면 카드 전체가 상세). */
    onAuthor: ((Long) -> Unit)? = null,
    /** 맨 위 여백(칩 줄이 격자 밖에 있을 때). */
    topPadding: Dp = 0.dp,
    empty: @Composable () -> Unit,
) {
    StaggeredLoadMoreEffect(gridState, canLoad = state.cursor.canAutoLoad && !state.isLoadingMore, onLoadMore = onLoadMore)
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPadding, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 18.dp,
    ) {
        if (header != null) item(key = "header", span = StaggeredGridItemSpan.FullLine) { header() }
        when {
            state.items.isEmpty() && state.isInitialLoading -> Unit
            state.items.isEmpty() -> item(key = "empty", span = StaggeredGridItemSpan.FullLine) { empty() }
            else -> items(state.items, key = { "s${it.id}" }) { card -> StyleCardView(card, onClick = { onOpen(card) }, onAuthor = onAuthor) }
        }
        item(key = "footer", span = StaggeredGridItemSpan.FullLine) {
            CursorListFooter(
                loading = state.isLoadingMore,
                error = state.moreError,
                hasMore = state.cursor.needsTap || state.moreError != null,
                onLoadMore = onLoadMore,
                modifier = Modifier.padding(bottom = Dimensions.spacingL),
            )
        }
    }
}

/** 끝 가까이 오면 이어 받기(CursorLoadMoreEffect 의 격자판). */
@Composable
fun StaggeredLoadMoreEffect(state: LazyStaggeredGridState, canLoad: Boolean, threshold: Int = 6, onLoadMore: () -> Unit) {
    val latest by rememberUpdatedState(onLoadMore)
    val can by rememberUpdatedState(canLoad)
    val nearEnd by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - threshold
        }
    }
    LaunchedEffect(nearEnd) { if (nearEnd && can) latest() }
}
