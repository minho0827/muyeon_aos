package com.muyeon.app.ui.points.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsHistoryContent
import com.muyeon.app.ui.points.PointsHistoryList
import com.muyeon.app.ui.points.PointsLabels
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointsHistoryType

/**
 * ★ 2026-12-08 [내역] 탭 — 칩 [전체·적립·사용·소멸] + 칩마다 따로 된 목록(스크롤 자리도 칩마다 따로 기억).
 *   목록은 4상태 중 하나만 그리고, 모두 당겨서 새로 고침 안에 둔다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PointsHistoryTab(
    filter: PointsHistoryType,
    lists: Map<PointsHistoryType, PointsHistoryList>,
    refreshing: Boolean,
    onFilter: (PointsHistoryType) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 칩마다 스크롤 자리 — 고정된 순서로 만들어 회전·되돌아오기에도 그대로(rememberLazyListState 는 저장된다).
    val listStates = PointsHistoryType.entries.associateWith { rememberLazyListState() }
    val options = PointsHistoryType.entries.map { ChipOption(it.name, stringResource(PointsLabels.filter(it))) }
    Column(modifier.fillMaxSize()) {
        ChipRow(
            options = options,
            selected = filter.name,
            onSelect = { onFilter(PointsHistoryType.fromName(it)) },
            modifier = Modifier.fillMaxWidth().padding(vertical = Dimensions.spacingM),
        )
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            key(filter) {
                when (val ui = (lists[filter] ?: PointsHistoryList()).ui) {
                    PointsUiState.Loading -> PointsLoading(header = false)
                    is PointsUiState.Content -> PointsHistoryList(ui.data, listStates.getValue(filter), onLoadMore)
                    PointsUiState.Empty -> PointsEmpty(stringResource(R.string.points_history_empty))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.points_history_error), ui.message, onRetry)
                }
            }
        }
    }
}

/** 내용 — 달 머리(위에 붙음) + 줄 + 끝(다음 쪽 실패·멈춤이면 버튼). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PointsHistoryList(content: PointsHistoryContent, state: LazyListState, onLoadMore: () -> Unit, modifier: Modifier = Modifier) {
    val groups = remember(content.items) { PointsFormat.groupByMonth(content.items) }
    CursorLoadMoreEffect(state, canLoad = content.cursor.canAutoLoad && !content.loadingMore, onLoadMore = onLoadMore)
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize().testTag("points.history"),
        contentPadding = PaddingValues(bottom = Dimensions.spacingXXL),
    ) {
        groups.forEach { g ->
            stickyHeader(key = g.key) { PointsMonthHeader(g) }
            items(g.entries, key = { "e${it.id}" }) { e -> PointsHistoryRow(e) }
        }
        item(key = "footer") {
            CursorListFooter(
                loading = content.loadingMore,
                error = content.moreError,
                hasMore = content.cursor.needsTap || content.moreError != null,
                onLoadMore = onLoadMore,
                modifier = Modifier.padding(top = Dimensions.spacingS),
            )
        }
    }
}
