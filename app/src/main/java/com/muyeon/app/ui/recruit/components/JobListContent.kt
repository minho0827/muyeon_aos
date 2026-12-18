package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.recruit.HireUiState
import com.muyeon.app.ui.recruit.JobListLayout
import com.muyeon.app.ui.recruit.JobPage
import com.muyeon.app.ui.theme.Dimensions

/** 공고 카드 목록 — 끝에 가까우면 다음 쪽. */
@Composable
fun JobListContent(s: HireUiState, page: JobPage, grid: LazyGridState, onOpen: (Long) -> Unit, onLike: (Long) -> Unit, onLoadMore: () -> Unit) {
    val l = page.list
    CursorLoadMoreEffect(grid, canLoad = l.cursor.canAutoLoad && !l.isLoadingMore, onLoadMore = onLoadMore)
    val applied = stringResource(R.string.home_job_applied)
    val viewed = stringResource(R.string.home_job_viewed)
    val side = if (s.layout == JobListLayout.ROW) Dimensions.spacingM else Dimensions.spacingL
    // ★ 12-18 파워 줄이 늦게 오면 목록은 첫 공고 카드에 붙어 있어 줄이 화면 위로 숨는다 — 맨 위를 보던 중이면 줄이 보이게 맨 위로.
    val hasPower = s.power.isNotEmpty()
    // 목록이 줄 없이 먼저 그려졌는지 — 그 뒤에 온 줄만 페이드.
    val lateRail = androidx.compose.runtime.remember { !hasPower }
    androidx.compose.runtime.LaunchedEffect(hasPower) {
        if (hasPower && grid.firstVisibleItemIndex <= 1 && grid.firstVisibleItemScrollOffset == 0) grid.scrollToItem(0)
    }
    LazyVerticalGrid(
        GridCells.Fixed(s.layout.columns), Modifier.fillMaxSize().testTag("recruit.list"), grid,
        contentPadding = PaddingValues(start = side, end = side, top = Dimensions.spacingXS, bottom = tabBarBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        // ★ 2026-12-18 맨 위 "파워 공고" 가로 줄 — 0개면 칸 자체를 넣지 않는다(맨 위 판정이 어긋나지 않게).
        if (s.power.isNotEmpty()) item(key = "power", span = { GridItemSpan(maxLineSpan) }, contentType = "power") {
            // 늦게 온 줄(목록이 먼저 그려진 뒤)은 0.2초 페이드로 나타난다.
            val fade = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (grid.layoutInfo.totalItemsCount > 0 && lateRail) 0f else 1f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { fade.animateTo(1f, androidx.compose.animation.core.tween(200)) }
            com.muyeon.app.ui.jobposting.power.PowerRail(s.power, onOpen, modifier = Modifier.graphicsLayer { alpha = fade.value }, contentPadding = PaddingValues(0.dp))
        }
        items(l.items, key = { it.id }) { j ->
            val status = when (j.id) { in s.applied -> applied; in s.viewed -> viewed; else -> null }
            JobCell(s.layout, j, status, j.id in s.liked, onClick = { onOpen(j.id) }, onLike = { onLike(j.id) })
        }
        item(key = "more", span = { GridItemSpan(maxLineSpan) }) { CursorListFooter(l.isLoadingMore, l.moreError, l.cursor.needsTap || l.moreError != null, onLoadMore) }
    }
}
