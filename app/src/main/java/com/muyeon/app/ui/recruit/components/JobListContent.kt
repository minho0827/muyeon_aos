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
    LazyVerticalGrid(
        GridCells.Fixed(s.layout.columns), Modifier.fillMaxSize().testTag("recruit.list"), grid,
        contentPadding = PaddingValues(start = side, end = side, top = Dimensions.spacingXS, bottom = tabBarBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        items(l.items, key = { it.id }) { j ->
            val status = when (j.id) { in s.applied -> applied; in s.viewed -> viewed; else -> null }
            JobCell(s.layout, j, status, j.id in s.liked, onClick = { onOpen(j.id) }, onLike = { onLike(j.id) })
        }
        item(key = "more", span = { GridItemSpan(maxLineSpan) }) { CursorListFooter(l.isLoadingMore, l.moreError, l.cursor.needsTap || l.moreError != null, onLoadMore) }
    }
}
