package com.muyeon.app.ui.style

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonPillTab
import com.muyeon.app.ui.common.MuyeonPillTabs
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.style.components.StyleGrid
import com.muyeon.app.ui.style.components.StyleStatGrid
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleQuery
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-05 내 스타일 — 위 전체 합계(누르면 전체 통계) · 칩 [내가 올린 스타일][관심][보관함] · 2열 격자.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyStyleScreen(
    onBack: () -> Unit,
    onOpenPost: (Long) -> Unit,
    onAllInsights: () -> Unit,
    onWrite: () -> Unit,
    vm: MyStyleViewModel = koinViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val grid = rememberLazyStaggeredGridState()
    LaunchedEffect(vm) { vm.scrollTop.collect { grid.animateScrollToItem(0) } }
    val mine = state.filter == MyStyleViewModel.MINE

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        MainTopBar(stringResource(R.string.style_my_title), primary = false, onBack = onBack)
        PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = { vm.refresh(pull = true); vm.loadTotals() }, modifier = Modifier.fillMaxSize()) {
            StyleGrid(
                state = state, gridState = grid,
                onOpen = { onOpenPost(it.id) }, onLoadMore = vm::loadMore,
                bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                header = {
                    Column {
                        totals?.let { t ->
                            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                StyleStatGrid(styleTotalCells(t.totals, withPosts = true))
                                Text(
                                    stringResource(R.string.style_stats_button), style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp).clickable(onClick = onAllInsights),
                                )
                            }
                        }
                        MuyeonPillTabs(
                            tabs = listOf(
                                MuyeonPillTab(MyStyleViewModel.MINE, stringResource(R.string.style_my_chip_mine)),
                                MuyeonPillTab(StyleQuery.SCOPE_SCRAPPED, stringResource(R.string.style_my_chip_scrapped)),
                                MuyeonPillTab(StyleQuery.SCOPE_ARCHIVED, stringResource(R.string.style_my_chip_archived)),
                            ),
                            selected = state.filter, onSelect = vm::select, tagPrefix = "style.my", showDivider = false, compact = true,
                        )
                    }
                },
                empty = {
                    when {
                        state.errorMessage != null -> EmptyView(
                            title = stringResource(R.string.common_list_failed),
                            buttonText = stringResource(R.string.common_retry), onButton = { vm.refresh() },
                        )
                        mine -> EmptyView(
                            title = stringResource(R.string.style_my_empty),
                            buttonText = stringResource(R.string.style_first_post), onButton = onWrite,
                        )
                        state.filter == StyleQuery.SCOPE_ARCHIVED -> EmptyView(title = stringResource(R.string.style_archived_empty))
                        else -> EmptyView(title = stringResource(R.string.style_scrapped_empty))
                    }
                },
            )
        }
    }
}
