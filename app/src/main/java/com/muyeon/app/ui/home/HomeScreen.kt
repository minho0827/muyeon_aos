package com.muyeon.app.ui.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.UnderlineTabs
import com.muyeon.app.ui.format.KstDates
import com.muyeon.app.ui.home.components.ArtistCard
import com.muyeon.app.ui.home.components.HomeBanner
import com.muyeon.app.ui.home.components.HomeBannerPager
import com.muyeon.app.ui.home.components.ArtistsHeading
import com.muyeon.app.ui.home.components.HomeLegalFooter
import com.muyeon.app.ui.home.components.HomeTopBar
import com.muyeon.app.ui.lessonlist.components.LessonListRow
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.quotefeed.QuoteFeedLabels
import com.muyeon.app.ui.quotefeed.components.QuoteFeedSection
import com.muyeon.app.ui.main.TabReselectEffect
import com.muyeon.app.ui.recruit.isAtTop
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.domain.model.home.HomeLesson
import com.muyeon.domain.model.teacher.LessonGenres
import com.muyeon.domain.model.teacher.TeacherCard
import kotlinx.coroutines.launch
import com.muyeon.domain.usecase.home.HomeArtistsUseCase
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-11-08 홈 — 모든 회원·비회원 같은 화면(사용자 결정). 위 바 [舞踊緣][강사 | 레슨][🔔] + 밑줄 탭.
 *   강사: COREO 에이전시형 — 넓은 사진 띠 · ARTISTS · 2열 큰 세로 사진 그리드(끝없이 내려 받기).
 *   레슨: 추천 탭 · 장르 탭 모두 같은 배치 — ★ 11-10 '레슨을 찾는 회원들' 가로 줄 + 레슨 한 줄 목록(끝없이 내려 받기, 사용자 결정).
 *         장르 탭은 그 장르로 거른다. ★ 2026-11-09 배너·장르 그림 줄은 뺐다(장르는 위 탭 하나로 — 사용자 결정).
 *   맨 아래 사업자 정보. 홈 칸 다시 누르기 = 강사 ↔ 레슨.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(isLoggedIn: Boolean, actions: HomeActions, viewModel: HomeViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(isLoggedIn) { viewModel.onSession(isLoggedIn) }
    LifecycleResumeEffect(Unit) { viewModel.onSession(isLoggedIn); onPauseOrDispose { } }
    com.muyeon.app.ui.main.TabSelectedEffect(com.muyeon.app.ui.main.MainTab.HOME) { viewModel.onTabSelected() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is HomeEvent.ScrapToast -> Toast.makeText(context, if (e.added) R.string.common_scrap_added else R.string.common_scrap_removed, Toast.LENGTH_SHORT).show()
                is HomeEvent.Message -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                HomeEvent.LoginRequired -> actions.login()
            }
        }
    }

    val all = stringResource(R.string.common_all)
    val recommend = stringResource(R.string.home_lesson_recommend)
    val teacherTabs = listOf(ChipOption(HomeArtistsUseCase.ALL, all)) + s.genres.map { ChipOption(it, it) }
    val lessonTabs = listOf(ChipOption(HomeUiState.LESSON_RECOMMEND, recommend)) + s.genres.map { ChipOption(it, it) }
    var editOrder by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // 오른쪽 끝 순서편집 아이콘(흰 그라데이션 위 검정).
    val orderButton: @Composable () -> Unit = {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Rounded.SwapVert, stringResource(R.string.home_order_edit), tint = AppColors.TextHead,
            modifier = Modifier.clickable { editOrder = true }.padding(8.dp).size(22.dp),
        )
    }
    val openLesson: (HomeLesson) -> Unit = { actions.openPath("/lessons/${it.id}") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // 강사·레슨 그리드를 따로 둔다 — 토글을 오가도 각자 스크롤 자리를 지킨다.
    val teacherGrid = rememberLazyGridState()
    val lessonGrid = rememberLazyGridState()
    val grid = if (s.mode == HomeMode.TEACHERS) teacherGrid else lessonGrid
    // 홈 칸 다시 누르기 — ★ 2026-11-16 PACERA 와 같은 규칙(iOS 와 같다): 지금 목록이 내려가 있으면 맨 위로,
    //  맨 위면 반대 토글(강사 ↔ 레슨)로. 2026-11-08 처음엔 누르면 바로 토글이었다.
    TabReselectEffect(MainTab.HOME) {
        if (grid.isAtTop()) viewModel.setMode(if (s.mode == HomeMode.TEACHERS) HomeMode.LESSONS else HomeMode.TEACHERS)
        else grid.animateScrollToItem(0)
    }
    CursorLoadMoreEffect(teacherGrid, canLoad = s.mode == HomeMode.TEACHERS && s.artists.cursor.canAutoLoad && !s.artists.isLoadingMore, onLoadMore = viewModel::loadMoreArtists)
    // ★ 11-10 레슨 한 줄 목록도 끝에 다다르면 더 받는다(전체보기 레슨 목록과 같은 방식).
    CursorLoadMoreEffect(lessonGrid, canLoad = s.mode == HomeMode.LESSONS && s.lessonFeed.cursor.canAutoLoad && !s.lessonFeed.isLoadingMore, onLoadMore = viewModel::loadMoreLessons)

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        HomeTopBar(
            s.mode, viewModel::setMode, s.unread, onBell = { if (s.isLoggedIn) actions.native("openNotifications", emptyMap()) else actions.login() }, // ★ 11-17 비회원 → 로그인(빈 알림 화면이 열렸다)
            chatUnread = com.muyeon.app.ui.floating.FloatingState.chatUnread,
            onChat = if (s.isLoggedIn) ({ actions.native("openChatList", emptyMap()) }) else null,
        )
        if (s.mode == HomeMode.TEACHERS) UnderlineTabs(teacherTabs, s.teacherGenre, viewModel::selectTeacherGenre, trailing = orderButton)
        else UnderlineTabs(lessonTabs, s.lessonTab, { t ->
            if (t != s.lessonTab) scope.launch { lessonGrid.scrollToItem(0) }
            viewModel.selectLessonTab(t)
        }, trailing = orderButton)

        PullToRefreshBox(s.isRefreshing, onRefresh = viewModel::pullRefresh, modifier = Modifier.fillMaxSize()) {
            if (s.mode == HomeMode.TEACHERS) {
                LazyVerticalGrid(
                    GridCells.Fixed(2), Modifier.fillMaxSize(), teacherGrid,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = tabBarBottomPadding()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val a = s.artists
                    if (s.teacherGenre == HomeArtistsUseCase.ALL) item(key = "hero", span = FULL) {
                        // 띠는 화면 끝까지(그리드 좌우 여백을 넘어선다).
                        // 맨 위 넘기는 배너 — 사진 있는 강사(부스트 먼저, 서버 순서) 최대 10명.
                        HomeBannerPager(
                            a.items.filter { it.image != null }.take(BANNER_COUNT).map { t ->
                                HomeBanner(t.id, t.image!!, t.name, t.genres.joinToString(" · ").ifBlank { null }) { openArtist(actions, t) }
                            },
                            onAll = null, modifier = Modifier.bleed(16.dp),
                        )
                    }
                    item(key = "heading", span = FULL) { ArtistsHeading(s.teacherGenre.takeIf { it != HomeArtistsUseCase.ALL }) }
                    when {
                        a.items.isEmpty() && a.isInitialLoading -> Unit
                        a.items.isEmpty() -> item(key = "empty", span = FULL) {
                            EmptyView(stringResource(if (a.errorMessage != null) R.string.home_artists_failed else R.string.home_artists_empty),
                                buttonText = a.errorMessage?.let { stringResource(R.string.common_retry) }, onButton = viewModel::pullRefresh)
                        }
                        else -> items(a.items, key = { it.id }) { t -> ArtistCard(t, onClick = { openArtist(actions, t) }) }
                    }
                    item(key = "more", span = FULL) { CursorListFooter(a.isLoadingMore, a.moreError, a.cursor.needsTap || a.moreError != null, viewModel::loadMoreArtists) }
                    if (!a.cursor.hasMore && a.items.isNotEmpty()) footer(s, actions)
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Fixed(2), Modifier.fillMaxSize(), lessonGrid,
                    contentPadding = PaddingValues(bottom = tabBarBottomPadding()),
                ) {
                    // ★ 11-10 추천 탭 · 장르 탭 같은 배치 — 맨 위 '레슨을 찾는 회원들' 가로 줄(비면 안 그림) · 아래 레슨 한 줄 목록(끝없이 내려 받기).
                    //   목록 줄은 전체보기 레슨 목록 '목록 보기'(LessonListRow) 그대로. 장르 칩·보기 전환은 홈에 없다(장르는 위 탭).
                    val category = s.lessonGenre?.let { LessonGenres.QUOTE_CATEGORY[it] }
                    // ★ 11-16 비면 칸 자체를 넣지 않는다 — 높이 0 칸이 맨 앞에 있으면 목록이 그 칸을 건너뛰어
                    //  '맨 위'를 늘 아니라고 보고, 맨 위로 올리기도 끝나지 않았다(홈 칸 다시 누르기 실기기 확인).
                    if (s.quoteFeed.isNotEmpty()) item(key = "quoteFeed", span = FULL) {
                        QuoteFeedSection(
                            s.quoteFeed,
                            sentOf = { q -> s.quoteFeedPro && !q.isMine && !q.canRespond },
                            onOpen = { q -> actions.openPath(QuoteFeedLabels.path(q, s.quoteFeedPro && !q.isMine && !q.canRespond)) },
                            onAll = { actions.openPath(if (category != null) "/quoteFeed?category=$category" else "/quoteFeed") },
                        )
                    }
                    val l = s.lessonFeed
                    when {
                        l.items.isEmpty() && l.isInitialLoading -> Unit
                        // 못 읽었으면 다시 시도, 아니면 '아직 없어요'(장르 탭은 장르 문구).
                        l.items.isEmpty() -> item(key = "empty", span = FULL) {
                            EmptyView(
                                stringResource(when {
                                    l.errorMessage != null -> R.string.home_lessons_failed
                                    s.lessonGenre != null -> R.string.home_lessons_genre_empty
                                    else -> R.string.home_lessons_empty
                                }),
                                buttonText = l.errorMessage?.let { stringResource(R.string.common_retry) }, onButton = viewModel::retryLessons,
                            )
                        }
                        else -> items(l.items, key = { "lesson-${it.id}" }, span = { GridItemSpan(maxLineSpan) }, contentType = { "lessonRow" }) { lesson ->
                            LessonListRow(lesson, lesson.id in s.likedLessons, onClick = { openLesson(lesson) }, onToggleLike = { viewModel.toggleLessonLike(lesson.id) })
                        }
                    }
                    item(key = "lessonMore", span = FULL) { CursorListFooter(l.isLoadingMore, l.moreError, l.cursor.needsTap || l.moreError != null, viewModel::loadMoreLessons) }
                    // 사업자 정보는 목록 끝(더 받을 게 없을 때) — 강사 그리드와 같다.
                    if (l.items.isEmpty() || !l.cursor.hasMore) {
                        item(key = "gap", span = FULL) { Spacer(Modifier.height(24.dp)) }
                        footer(s, actions)
                    }
                }
            }
        }
    }
    if (editOrder) com.muyeon.app.ui.home.components.GenreOrderEditor(
        s.genres,
        onSave = { viewModel.saveGenreOrder(it); editOrder = false },
        onReset = { viewModel.resetGenreOrder(); editOrder = false },
        onClose = { editOrder = false },
    )
}

private const val BANNER_COUNT = 10

private val FULL: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** 그리드 좌우 여백을 넘어 화면 끝까지 그린다(COREO 첫 사진 띠). */
private fun Modifier.bleed(side: androidx.compose.ui.unit.Dp) = layout { m, c ->
    val extra = (side * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

private fun openProfile(actions: HomeActions, id: Long) = actions.native("openPublicProfile", mapOf("userId" to id.toString()))
/** ★ 2026-11-15 홈 그리드의 무용수 카드는 무용수 상세로(구직 목록 SeekScreen 과 같은 길). */
private fun openArtist(actions: HomeActions, t: TeacherCard) =
    if (t.isDancer) actions.openPath("/dancers/${t.id}") else openProfile(actions, t.id)

/** 맨 아래 — 사업자 정보(법적 고지, 두 모드 공통). 공지는 홈에서 뺐다(사용자 결정 2026-11-08 — 나중에 MY). */
private fun LazyGridScope.footer(s: HomeUiState, actions: HomeActions) {
    item(key = "legal", span = FULL) { Column(Modifier.padding(top = 32.dp)) { HomeLegalFooter(actions.openPath, actions.dial, actions.mail) } }
}
