package com.muyeon.app.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.muyeon.app.ui.lessonlist.components.LessonListRow
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.quotefeed.QuoteFeedLabels
import com.muyeon.app.ui.quotefeed.components.QuoteFeedSection
import com.muyeon.domain.model.teacher.LessonGenres

/**
 * ★ 2026-12-14 홈 [레슨] 탭 한 장(추천 · 장르) — 좌우로 넘기는 장마다 따로 그린다.
 *   ★ 11-10 추천 탭 · 장르 탭 같은 배치 — 맨 위 '레슨을 찾는 회원들' 가로 줄(비면 안 그림) · 아래 레슨 한 줄 목록(끝없이 내려 받기).
 *   목록 줄은 전체보기 레슨 목록 '목록 보기'(LessonListRow) 그대로. 장르는 위 탭.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeLessonPage(
    tab: String,
    state: HomeUiState,
    isCurrent: Boolean,
    actions: HomeActions,
    grids: SnapshotStateMap<String, LazyGridState>,
    onAppear: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: (String) -> Unit,
    onRetry: (String) -> Unit,
    onToggleLike: (Long) -> Unit,
    footer: LazyGridScope.() -> Unit,
) {
    val grid = rememberLazyGridState()
    DisposableEffect(tab, grid) { grids[tab] = grid; onDispose { if (grids[tab] === grid) grids.remove(tab) } }
    LaunchedEffect(tab) { onAppear(tab) }
    val l = state.lessonsOf(tab)
    val quotes = state.quotesOf(tab)
    val genre = state.genreOf(tab)
    // ★ 11-10 레슨 한 줄 목록도 끝에 다다르면 더 받는다(전체보기 레슨 목록과 같은 방식).
    CursorLoadMoreEffect(grid, canLoad = isCurrent && state.mode == HomeMode.LESSONS && l.cursor.canAutoLoad && !l.isLoadingMore, onLoadMore = { onLoadMore(tab) })

    // ★ 2026-12-14 요청 줄이 레슨보다 늦게 오면 맨 앞에 끼워져도 목록은 보던 줄(첫 레슨)에 머문다 — 맨 위에 있었으면 맨 위로.
    val hasQuotes = quotes.isNotEmpty()
    LaunchedEffect(hasQuotes) {
        if (hasQuotes && grid.firstVisibleItemIndex == 1 && grid.firstVisibleItemScrollOffset == 0) grid.scrollToItem(0)
    }
    val initialLoading = l.items.isEmpty() && l.isInitialLoading

    PullToRefreshBox(state.isRefreshing && isCurrent, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize(), grid,
            contentPadding = PaddingValues(bottom = homeListBottomPadding()),
        ) {
            val category = genre?.let { LessonGenres.QUOTE_CATEGORY[it] }
            // ★ 11-16 비면 칸 자체를 넣지 않는다 — 높이 0 칸이 맨 앞에 있으면 목록이 그 칸을 건너뛰어
            //  '맨 위'를 늘 아니라고 보고, 맨 위로 올리기도 끝나지 않았다(홈 칸 다시 누르기 실기기 확인).
            if (quotes.isNotEmpty()) item(key = "quoteFeed", span = FULL) {
                QuoteFeedSection(
                    quotes,
                    sentOf = { q -> state.quoteFeedPro && !q.isMine && !q.canRespond },
                    pro = state.quoteFeedPro,
                    onOpen = { q ->
                        val sent = state.quoteFeedPro && !q.isMine && !q.canRespond
                        val card = q.card
                        // ★ 2026-12-18 강사 · 학원 + 남의 요청 → 새 목록으로 가서 그 요청 상세 시트를 바로 연다(웹 ?open= 과 같다).
                        if (state.quoteFeedPro && !q.isMine && card != null) {
                            com.muyeon.app.ui.reqlist.ReqListOpen.put(card.copy(mySent = card.mySent || sent))
                            actions.openPath("/quoteFeed?open=${q.id}")
                        } else if (!q.isMine && card != null) {
                            // ★ 2026-12-24 일반 회원 · 비회원도 새 상세 시트(예전엔 여기서만 예전 견적 화면이 열렸다).
                            com.muyeon.app.ui.quotefeed.QuoteFeedOpen.put(q)
                            actions.openPath("/quoteFeed?open=${q.id}")
                        } else actions.openPath(QuoteFeedLabels.path(q, sent))
                    },
                    onAll = { actions.openPath(if (category != null) "/quoteFeed?category=$category" else "/quoteFeed") },
                )
            }
            // ★ 2026-12-14 처음 받는 중엔 로딩 칸 하나만 — 아래 '더 보기'·사업자 정보를 먼저 그리면 레슨이 그 앞에 끼워져도
            //  목록이 그 칸에 머물러 앱을 켜자마자 맨 아래(사업자 정보)가 보였다(실기기 S20 확인).
            if (initialLoading) {
                item(key = "loading", span = FULL) { HomePageLoading() }
                return@LazyVerticalGrid
            }
            when {
                // 못 읽었으면 다시 시도, 아니면 '아직 없어요'(장르 탭은 장르 문구).
                l.items.isEmpty() -> item(key = "empty", span = FULL) {
                    EmptyView(
                        stringResource(when {
                            l.errorMessage != null -> R.string.home_lessons_failed
                            genre != null -> R.string.home_lessons_genre_empty
                            else -> R.string.home_lessons_empty
                        }),
                        buttonText = l.errorMessage?.let { stringResource(R.string.common_retry) }, onButton = { onRetry(tab) },
                    )
                }
                else -> items(l.items, key = { "lesson-${it.id}" }, span = { GridItemSpan(maxLineSpan) }, contentType = { "lessonRow" }) { lesson ->
                    LessonListRow(lesson, lesson.id in state.likedLessons, onClick = { actions.openPath("/lessons/${lesson.id}") }, onToggleLike = { onToggleLike(lesson.id) })
                }
            }
            item(key = "lessonMore", span = FULL) { CursorListFooter(l.isLoadingMore, l.moreError, l.cursor.needsTap || l.moreError != null, onLoadMore = { onLoadMore(tab) }) }
            // 사업자 정보는 목록 끝(더 받을 게 없을 때) — 강사 그리드와 같다.
            if (l.items.isEmpty() || !l.cursor.hasMore) {
                item(key = "gap", span = FULL) { Spacer(Modifier.height(24.dp)) }
                footer()
            }
        }
    }
}
