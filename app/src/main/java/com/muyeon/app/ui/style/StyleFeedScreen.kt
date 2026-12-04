package com.muyeon.app.ui.style

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.main.TabReselectEffect
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.style.components.StyleChipRow
import com.muyeon.app.ui.style.components.StyleGrid
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-05 스타일 탭 — 주황 위 바 "스타일"(오른쪽 내 스타일) · ★ 12-05 칩 줄(GET /style/chips) · 2열 사진 격자 ·
 *   오른쪽 아래 떠 있는 [＋ 스타일 올리기]. 보기는 비회원도, 쓰기는 로그인(부르는 쪽이 로그인으로 보낸다).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleFeedScreen(
    onOpenPost: (Long) -> Unit,
    onOpenUser: (Long) -> Unit,
    onWrite: () -> Unit,
    onMyStyle: () -> Unit,
    viewModel: StyleFeedViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val grid = rememberLazyStaggeredGridState()
    val chips by viewModel.chips.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.scrollTop.collect { grid.animateScrollToItem(0) } }
    // ★ 12-05 칩을 바꾸면 그 칩에서 보던 자리로(처음 고른 칩은 맨 위)
    LaunchedEffect(viewModel) { viewModel.restoreScroll.collect { (i, o) -> grid.scrollToItem(i, o) } }
    TabReselectEffect(MainTab.STYLE) { viewModel.onTabReselect() }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.tab_style), chat = true) {
                Icon(
                    Icons.Outlined.PersonOutline, stringResource(R.string.style_my_entry), tint = AppColors.TextOnPrimary,
                    modifier = Modifier.size(26.dp).clickable(onClick = onMyStyle),
                )
            }
            // ★ 12-05 칩 줄(PACERA 글자 탭) — 격자 밖에 고정(높이 44 + 구분선 1)
            StyleChipRow(
                chips = chips.items, selected = state.filter,
                onSelect = { key ->
                    if (key != state.filter) viewModel.rememberScroll(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
                    viewModel.select(key)
                },
            )
            PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = { viewModel.refresh(pull = true) }, modifier = Modifier.fillMaxSize()) {
                StyleGrid(
                    state = state,
                    gridState = grid,
                    onOpen = { onOpenPost(it.id) },
                    onLoadMore = viewModel::loadMore,
                    bottomPadding = tabBarBottomPadding() + 56.dp,
                    topPadding = 12.dp,
                    onAuthor = onOpenUser,
                    empty = {
                        if (state.errorMessage != null) EmptyView(
                            title = stringResource(R.string.common_list_failed),
                            buttonText = stringResource(R.string.common_retry), onButton = { viewModel.refresh() },
                        ) else EmptyView(
                            title = stringResource(R.string.style_list_empty),
                            buttonText = stringResource(R.string.style_first_post), onButton = onWrite,
                        )
                    },
                )
            }
        }
        StyleWriteFab(onWrite, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = tabBarBottomPadding() - 8.dp))
    }
}

/** 떠 있는 [＋] — 글쓰기(iOS 같은 자리·모양: 오른쪽 아래 주황 동그라미). */
@Composable
fun StyleWriteFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.style_write_fab)
    Box(
        modifier.size(56.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(AppColors.Primary)
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, null, tint = AppColors.TextOnPrimary, modifier = Modifier.size(28.dp))
    }
}
