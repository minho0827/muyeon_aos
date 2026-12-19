package com.muyeon.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.home.components.ArtistCard
import com.muyeon.app.ui.home.components.ArtistsHeading
import com.muyeon.app.ui.home.components.HomeBanner
import com.muyeon.app.ui.home.components.HomeBannerPager
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.domain.usecase.home.HomeArtistsUseCase

/**
 * ★ 2026-12-14 홈 [강사] 장르 탭 한 장 — 좌우로 넘기는 장(HorizontalPager)마다 따로 그린다.
 *   COREO 에이전시형: 넓은 사진 띠(전체 탭만) · ARTISTS · 2열 큰 세로 사진 그리드(끝없이 내려 받기).
 *   그리드 상태는 장마다 따로(넘겼다 돌아와도 자리 그대로) — [grids] 에 올려 홈 칸 다시 누르기가 지금 장을 맨 위로 올린다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeTeacherPage(
    genre: String,
    state: HomeUiState,
    isCurrent: Boolean,
    actions: HomeActions,
    grids: SnapshotStateMap<String, LazyGridState>,
    onAppear: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: (String) -> Unit,
    onRetry: (String) -> Unit,
    footer: LazyGridScope.() -> Unit,
) {
    val grid = rememberLazyGridState()
    DisposableEffect(genre, grid) { grids[genre] = grid; onDispose { if (grids[genre] === grid) grids.remove(genre) } }
    LaunchedEffect(genre) { onAppear(genre) }
    val a = state.artistsOf(genre)
    CursorLoadMoreEffect(grid, canLoad = isCurrent && state.mode == HomeMode.TEACHERS && a.cursor.canAutoLoad && !a.isLoadingMore, onLoadMore = { onLoadMore(genre) })

    // ★ 2026-12-19 프로필을 넘기다 돌아오면 마지막에 본 강사 카드가 보이게(머리 칸 수만큼 밀어 맞춘다).
    val backScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.lifecycle.compose.LifecycleResumeEffect(isCurrent) {
        val last = com.muyeon.app.ui.resume.ProfilePagerList.lastViewed
        if (isCurrent && last != null) {
            com.muyeon.app.ui.resume.ProfilePagerList.lastViewed = null
            val i = a.items.indexOfFirst { it.id.toInt() == last }
            val head = if (genre == HomeArtistsUseCase.ALL) 2 else 1
            if (i >= 0 && grid.layoutInfo.visibleItemsInfo.none { it.key == a.items[i].id }) {
                backScope.launch { grid.scrollToItem(i + head) }
            }
        }
        onPauseOrDispose { }
    }
    PullToRefreshBox(state.isRefreshing && isCurrent, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize(), grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = homeListBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (genre == HomeArtistsUseCase.ALL) item(key = "hero", span = FULL) {
                // 띠는 화면 끝까지(그리드 좌우 여백을 넘어선다).
                // 맨 위 넘기는 배너 — 사진 있는 강사(부스트 먼저, 서버 순서) 최대 10명.
                HomeBannerPager(
                    a.items.filter { it.image != null }.take(BANNER_COUNT).map { t ->
                        HomeBanner(t.id, t.image!!, t.name, t.genres.joinToString(" · ").ifBlank { null }) { openArtist(actions, t, a.items) }
                    },
                    onAll = null, modifier = Modifier.bleed(16.dp),
                )
            }
            item(key = "heading", span = FULL) { ArtistsHeading(genre.takeIf { it != HomeArtistsUseCase.ALL }) }
            when {
                a.items.isEmpty() && a.isInitialLoading -> item(key = "loading", span = FULL) { HomePageLoading() }
                a.items.isEmpty() -> item(key = "empty", span = FULL) {
                    EmptyView(stringResource(if (a.errorMessage != null) R.string.home_artists_failed else R.string.home_artists_empty),
                        buttonText = a.errorMessage?.let { stringResource(R.string.common_retry) }, onButton = { onRetry(genre) })
                }
                else -> items(a.items, key = { it.id }) { t -> ArtistCard(t, onClick = { openArtist(actions, t, a.items) }) }
            }
            if (!(a.items.isEmpty() && a.isInitialLoading)) item(key = "more", span = FULL) { CursorListFooter(a.isLoadingMore, a.moreError, a.cursor.needsTap || a.moreError != null, onLoadMore = { onLoadMore(genre) }) }
            if (!a.cursor.hasMore && a.items.isNotEmpty()) footer()
        }
    }
}

/** ★ 2026-12-14 장을 처음 받는 중 — 가운데 도는 표시(빈 장이 그냥 하얗게 보이지 않게). */
@Composable
internal fun HomePageLoading() {
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().padding(vertical = 80.dp), contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.CircularProgressIndicator(color = com.muyeon.app.ui.theme.AppColors.TextHead, strokeWidth = 2.dp) }
}
