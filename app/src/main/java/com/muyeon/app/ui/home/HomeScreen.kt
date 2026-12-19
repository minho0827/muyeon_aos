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
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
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

    // ★ 2026-12-14 탭마다 따로 그리는 장(HorizontalPager) — 탭 누르기 · 좌우 넘기기 둘 다. 장마다 그리드·스크롤 자리를 따로 둔다.
    //   강사·레슨도 각자 넘기기 상태를 둔다 — 토글을 오가도 각자 자리를 지킨다.
    val teacherGrids = remember { mutableStateMapOf<String, LazyGridState>() }
    val lessonGrids = remember { mutableStateMapOf<String, LazyGridState>() }
    val teacherPager = rememberPagerState(teacherTabs.indexOfValue(s.teacherGenre)) { teacherTabs.size }
    val lessonPager = rememberPagerState(lessonTabs.indexOfValue(s.lessonTab)) { lessonTabs.size }
    // 홈 칸 다시 누르기 — ★ 2026-11-16 PACERA 와 같은 규칙(iOS 와 같다): 지금 목록이 내려가 있으면 맨 위로,
    //  맨 위면 반대 토글(강사 ↔ 레슨)로. 2026-11-08 처음엔 누르면 바로 토글이었다.
    TabReselectEffect(MainTab.HOME) {
        val grid = if (s.mode == HomeMode.TEACHERS) teacherGrids[s.teacherGenre] else lessonGrids[s.lessonTab]
        if (grid == null || grid.isAtTop()) viewModel.setMode(if (s.mode == HomeMode.TEACHERS) HomeMode.LESSONS else HomeMode.TEACHERS)
        else grid.animateScrollToItem(0)
    }
    PagerTabSync(teacherPager, teacherTabs, s.teacherGenre, viewModel::selectTeacherGenre)
    PagerTabSync(lessonPager, lessonTabs, s.lessonTab, viewModel::selectLessonTab)

    // ★ 2026-12-17 위 바 P 동전 — 로그인이면 늘(★ 12-18 포인트 상시: GET /points/me 결과·서버 스위치와 상관없이).
    //   홈을 볼 때마다 잔액을 다시 받는다. 비로그인은 칸 자체가 없다.
    val benefitsAccess = org.koin.compose.koinInject<com.muyeon.app.ui.benefits.BenefitsAccess>()
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LifecycleResumeEffect(isLoggedIn) {
        if (isLoggedIn) scope.launch { benefitsAccess.refreshMe() }
        onPauseOrDispose { }
    }
    // 화면이 맨 위(RESUMED)일 때만 — 두 번 눌러 혜택이 두 장 쌓이지 않게.
    val onPoints: (() -> Unit)? = if (isLoggedIn) ({
        if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) actions.openBenefits()
    }) else null

    // ★ 2026-12-19 떠 있는 [레슨 / 요청] — 내리면 숨고 올리면 보임. 맨 위 8dp 안은 늘 보임.
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val floatState = com.muyeon.app.ui.components.rememberLessonRequestFloatState {
        val grid = if (s.mode == HomeMode.TEACHERS) teacherGrids[s.teacherGenre] else lessonGrids[s.lessonTab]
        when {
            grid == null -> 0f
            grid.firstVisibleItemIndex == 0 -> grid.firstVisibleItemScrollOffset / density
            else -> Float.MAX_VALUE
        }
    }
    // 강사 ↔ 레슨 · 탭을 바꾸면 다시 보인다.
    LaunchedEffect(s.mode, s.teacherGenre, s.lessonTab) { floatState.show() }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().nestedScroll(floatState.connection)) {
    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        HomeTopBar(
            s.mode, viewModel::setMode, s.unread, onBell = { if (s.isLoggedIn) actions.native("openNotifications", emptyMap()) else actions.login() }, // ★ 11-17 비회원 → 로그인(빈 알림 화면이 열렸다)
            chatUnread = com.muyeon.app.ui.floating.FloatingState.chatUnread,
            onChat = if (s.isLoggedIn) ({ actions.native("openChatList", emptyMap()) }) else null,
            onPoints = onPoints,
        )
        // 밑줄은 넘기는 중에도 따라간다(반 넘게 넘기면 옆 탭) — 목록 받기는 멈춘 장 기준(PagerTabSync).
        if (s.mode == HomeMode.TEACHERS) {
            UnderlineTabs(teacherTabs, teacherTabs.getOrNull(teacherPager.currentPage)?.value ?: s.teacherGenre, { t ->
                scope.launch { teacherPager.animateScrollToPage(teacherTabs.indexOfValue(t)) }
            }, trailing = orderButton)
            HorizontalPager(teacherPager, Modifier.fillMaxSize(), key = { teacherTabs[it].value }, beyondViewportPageCount = 1) { page ->
                val genre = teacherTabs[page].value
                HomeTeacherPage(
                    genre = genre, state = s, isCurrent = genre == s.teacherGenre, actions = actions,
                    grids = teacherGrids, onAppear = viewModel::ensureArtists, onRefresh = viewModel::pullRefresh,
                    onLoadMore = viewModel::loadMoreArtists, onRetry = viewModel::retryArtists,
                    footer = { footer(s, actions) },
                )
            }
        } else {
            UnderlineTabs(lessonTabs, lessonTabs.getOrNull(lessonPager.currentPage)?.value ?: s.lessonTab, { t ->
                scope.launch { lessonPager.animateScrollToPage(lessonTabs.indexOfValue(t)) }
            }, trailing = orderButton)
            HorizontalPager(lessonPager, Modifier.fillMaxSize(), key = { lessonTabs[it].value }, beyondViewportPageCount = 1) { page ->
                val tab = lessonTabs[page].value
                HomeLessonPage(
                    tab = tab, state = s, isCurrent = tab == s.lessonTab, actions = actions,
                    grids = lessonGrids, onAppear = viewModel::ensureLessons, onRefresh = viewModel::pullRefresh,
                    onLoadMore = viewModel::loadMoreLessons, onRetry = viewModel::retryLessons,
                    onToggleLike = viewModel::toggleLessonLike,
                    footer = { footer(s, actions) },
                )
            }
        }
    }
    // 탭바(72) 위 14 · 오른쪽 아래. 강사 · 일반 회원 · 비회원 모두(제출 때 로그인).
    // ★ 12-19 홈 위 [레슨] 쪽에서만 보임 — [강사] 쪽은 흐려져 숨음(자리 유지 · 누를 수 없음).
    val nav = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    com.muyeon.app.ui.components.LessonRequestFloatButton(
        visible = floatState.visible && s.mode == HomeMode.LESSONS,
        onClick = { com.muyeon.app.ui.quote.QuoteWizardActivity.start(context, null, null) },
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 16.dp, bottom = nav + HOME_TAB_BAR_H + 14.dp),
    )
    }
    if (editOrder) com.muyeon.app.ui.home.components.GenreOrderEditor(
        s.genres,
        onSave = { viewModel.saveGenreOrder(it); editOrder = false },
        onReset = { viewModel.resetGenreOrder(); editOrder = false },
        onClose = { editOrder = false },
    )
}

internal const val BANNER_COUNT = 10

/** 홈(1계층) 탭바 칸 높이 — MorphingTabBar BAR_HEIGHT. */
private val HOME_TAB_BAR_H = 72.dp

/** ★ 2026-12-19 홈 목록 맨 아래 여백 — 탭바 여백 + 떠 있는 버튼(58) 자리 — 마지막 카드를 가리지 않게. */
@Composable
internal fun homeListBottomPadding(): androidx.compose.ui.unit.Dp = tabBarBottomPadding() + 58.dp

internal val FULL: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** 그리드 좌우 여백을 넘어 화면 끝까지 그린다(COREO 첫 사진 띠). */
internal fun Modifier.bleed(side: androidx.compose.ui.unit.Dp) = layout { m, c ->
    val extra = (side * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

internal fun openProfile(actions: HomeActions, id: Long) = actions.native("openPublicProfile", mapOf("userId" to id.toString()))
/** ★ 2026-11-15 홈 그리드의 무용수 카드는 무용수 상세로(구직 목록 SeekScreen 과 같은 길). */
internal fun openArtist(actions: HomeActions, t: TeacherCard, list: List<TeacherCard> = emptyList()) =
    if (t.isDancer) actions.openPath("/dancers/${t.id}") else {
        // ★ 2026-12-19 프로필 넘기기 — 이 그리드의 강사 순서를 맡긴다(무용수는 다른 화면이라 뺀다).
        com.muyeon.app.ui.resume.ProfilePagerList.offer(
            list.filter { !it.isDancer }.map { com.muyeon.app.ui.resume.ProfilePage(it.id.toInt(), it.name) }, t.id.toInt(),
        )
        openProfile(actions, t.id)
    }

/** 맨 아래 — 사업자 정보(법적 고지, 두 모드 공통). 공지는 홈에서 뺐다(사용자 결정 2026-11-08 — 나중에 MY). */
internal fun LazyGridScope.footer(s: HomeUiState, actions: HomeActions) {
    item(key = "legal", span = FULL) { Column(Modifier.padding(top = 32.dp)) { HomeLegalFooter(actions.openPath, actions.dial, actions.mail) } }
}

private fun List<ChipOption>.indexOfValue(v: String): Int = indexOfFirst { it.value == v }.coerceAtLeast(0)

/**
 * ★ 2026-12-14 탭 ↔ 넘기는 장 맞추기.
 *   - 장이 멈추면(settledPage) 그 탭을 고른다(뷰모델 — 처음 보는 장만 받는다).
 *   - 탭 목록이 바뀌면(순서 편집) 고른 탭이 있는 장으로 바로 옮긴다(움직임 없이).
 */
@Composable
private fun PagerTabSync(pager: PagerState, tabs: List<ChipOption>, selected: String, onSelect: (String) -> Unit) {
    val cur by androidx.compose.runtime.rememberUpdatedState(selected)
    val select by androidx.compose.runtime.rememberUpdatedState(onSelect)
    LaunchedEffect(pager, tabs) {
        snapshotFlow { pager.settledPage }.collect { p -> tabs.getOrNull(p)?.value?.let { if (it != cur) select(it) } }
    }
    LaunchedEffect(tabs) {
        val i = tabs.indexOfValue(selected)
        if (!pager.isScrollInProgress && pager.currentPage != i) pager.scrollToPage(i)
    }
}
