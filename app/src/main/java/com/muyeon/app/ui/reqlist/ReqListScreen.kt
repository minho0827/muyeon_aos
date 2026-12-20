package com.muyeon.app.ui.reqlist

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.result.launchScreen
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.Chip
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.FilterIconButton
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.components.ViewModeButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.navigationBarsPadding
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointCostTable
import com.muyeon.app.ui.points.PointCosts
import com.muyeon.app.ui.points.shortage.PointShortageHost
import com.muyeon.app.ui.points.shortage.rememberPointShortage
import com.muyeon.app.ui.quote.QuoteBrowseActivity
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.quote.compose.QuoteComposeOpener
import com.muyeon.app.ui.quote.compose.QuoteComposeRequest
import com.muyeon.app.ui.quote.gate.QuoteProfileGateHost
import com.muyeon.app.ui.quote.gate.rememberQuoteProfileGate
import com.muyeon.app.ui.reqlist.components.ReqCardActions
import com.muyeon.app.ui.reqlist.components.ReqCompactCard
import com.muyeon.app.ui.reqlist.components.ReqDetailAction
import com.muyeon.app.ui.reqlist.components.ReqDetailSheet
import com.muyeon.app.ui.reqlist.components.ReqFilterSheet
import com.muyeon.app.ui.reqlist.components.ReqJobCard
import com.muyeon.app.ui.reqlist.components.ReqGu
import com.muyeon.app.ui.reqlist.components.ReqHideSheet
import com.muyeon.app.ui.reqlist.components.ReqOverlay
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.reqlist.ReqCollapseTracker
import com.muyeon.domain.model.reqlist.ReqListFilter
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqRequesterType
import com.muyeon.domain.model.reqlist.ReqSort
import com.muyeon.domain.model.reqlist.ReqViewMode
import com.muyeon.domain.repository.RegionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private val Ease = CubicBezierEasing(.2f, .8f, .2f, 1f)

/**
 * ★ 2026-12-18 레슨을 찾는 회원(강사가 보는 요청 목록) 새 화면 — 시안 muyeon-backend docs/plans/req-list-mock.html 그대로.
 *   위: [뒤로] 제목 · 탭(일반 회원 | 학원 · 단체) · 빠른 칩 · "요청 n건 / 최신순 / 보기 셋".
 *   아래로 내리면 제목이 올라가 사라지고, 고른 탭 이름이 [뒤로] 옆으로 옮겨 간다(0.28초). 위로 12 넘게 올리면 되돌아온다.
 *   카드 · 카드의 [견적 보내기]는 같은 상세 시트 하나를 연다. 시트의 [견적 보내기] → 견적 작성 전체 화면(결과를 돌려받음).
 */
@Composable
fun ReqListScreen(
    viewModel: ReqListViewModel,
    onBack: () -> Unit,
    openId: Long? = null,
    /** ★ 12-19 푸시 · 알림톡 링크로 왔다 — 목록에 없으면 찾아보고, 그래도 없으면 예전 화면 대신 짧은 알림. */
    fromLink: Boolean = false,
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    val costs by PointCosts.state.collectAsStateWithLifecycle()
    val cost = costs.cost(PointCostTable.QUOTE_SEND)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.list) { now = System.currentTimeMillis() }

    // 시트 — 한 번에 하나만.
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var hideId by rememberSaveable { mutableStateOf<Long?>(null) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf(ReqListFilter()) }
    var draftCount by remember { mutableStateOf<Int?>(null) }
    // ★ 12-18 홈 '레슨을 찾는 회원' 카드에서 왔으면 첫 쪽을 받은 뒤 그 요청 상세 시트를 한 번 연다.
    //   목록에 없으면(다른 탭 · 필터) 홈 카드 칸으로 시트를 열고, 그것도 없으면 예전 요청 화면.
    var extraDetail by remember { mutableStateOf<ReqListItem?>(null) }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openId, s.list) {
        if (openId == null || opened || s.list is ReqListUiState.Loading) return@LaunchedEffect
        opened = true
        val found = s.items.firstOrNull { it.id == openId }
        val pending = ReqListOpen.take(openId)
        when {
            found != null -> detailId = found.id
            pending != null -> { extraDetail = pending; detailId = pending.id }
            fromLink -> viewModel.openLink(openId)
            else -> context.launchScreen(QuoteBrowseActivity.requestIntent(context, openId.toInt()))
        }
    }
    // 카드를 열면 [신규] 배지를 지우고 서버에도 본 것으로 알린다(iOS markSeen). 나갈 때 방문 끝(다음 신규 기준 시각).
    LaunchedEffect(detailId) {
        val id = detailId ?: return@LaunchedEffect
        if (viewModel.markSeen(id)) runCatching { com.muyeon.app.ui.quote.QuoteApi(com.muyeon.app.utils.TokenManager.getAccessToken(context)).markQuoteBrowseSeen(id.toInt()) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { scope.launch(kotlinx.coroutines.NonCancellable) { runCatching { com.muyeon.app.ui.quote.QuoteApi(com.muyeon.app.utils.TokenManager.getAccessToken(context)).endQuoteBrowseVisit() } } }
    }
    val detail = s.items.firstOrNull { it.id == detailId } ?: extraDetail?.takeIf { it.id == detailId }
    val hideItem = s.items.firstOrNull { it.id == hideId }
    LaunchedEffect(detailId, detail) { if (detailId != null && detail == null && s.list !is ReqListUiState.Loading) detailId = null }

    // 알림 — 위(보냄 · 다시 보이기) · 아래(숨김 + 되돌리기 4초).
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var undo by remember { mutableStateOf<MuyeonToastData?>(null) }
    val tSent = stringResource(R.string.reqlist_toast_sent)
    val tHidden = stringResource(R.string.reqlist_toast_hidden)
    val tHiddenN = stringResource(R.string.reqlist_toast_hidden_n)
    val tUnhidden = stringResource(R.string.reqlist_toast_unhidden)
    val tFailed = stringResource(R.string.reqlist_toast_failed)
    val tDeclined = stringResource(R.string.reqlist_toast_declined)
    val tUndo = stringResource(R.string.reqlist_undo)
    val tLinkGone = stringResource(R.string.reqlist_toast_link_gone)
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            val seq = System.nanoTime()
            when (e) {
                is ReqListEvent.Hidden -> undo = MuyeonToastData(seq, if (e.count > 1) tHiddenN.format(e.count) else tHidden, tUndo, { undo = null; viewModel.undoHide() }, stayMs = 4_000)
                ReqListEvent.Unhidden -> toast = MuyeonToastData(seq, tUnhidden, stayMs = 2_000)
                ReqListEvent.Failed -> toast = MuyeonToastData(seq, tFailed, stayMs = 2_000)
                ReqListEvent.Sent -> toast = MuyeonToastData(seq, tSent, stayMs = 2_000)
                ReqListEvent.Declined -> toast = MuyeonToastData(seq, tDeclined, stayMs = 2_000)
                is ReqListEvent.OpenLink -> { extraDetail = e.item; detailId = e.item.id }
                ReqListEvent.LinkGone -> toast = MuyeonToastData(seq, tLinkGone, stayMs = 2_000)
            }
        }
    }

    // 견적 작성 — 프로필 확인(gate)을 지나면 전체 화면을 띄우고 결과를 받는다.
    val gate = rememberQuoteProfileGate()
    val shortage = rememberPointShortage(onEnough = { viewModel.loadPoints() })
    val chargeLabel = stringResource(R.string.points_feature_quote)

    // 구·군 — GET /regions 한 번.
    val regionRepo: RegionRepository = koinInject()
    var gus by remember { mutableStateOf<Map<String, List<ReqGu>>>(emptyMap()) }
    LaunchedEffect(filterOpen) {
        if (filterOpen && gus.isEmpty()) {
            (regionRepo.allRegions() as? ApiResult.Success)?.data?.let { all ->
                gus = all.filter { it.code.length >= 5 }.groupBy { it.code.take(2) }
                    .mapValues { (_, v) -> v.map { ReqGu(it.code.take(5), it.sigungu.ifBlank { it.name }) }.distinctBy { it.code } }
            }
        }
    }
    LaunchedEffect(filterOpen, draft) {
        if (!filterOpen) return@LaunchedEffect
        draftCount = if (draft == s.filter && !s.hiddenOnly) s.total.takeIf { s.list !is ReqListUiState.Loading } else null
        delay(250)
        viewModel.previewCount(draft)?.let { draftCount = it }
    }

    // 스크롤 접힘.
    val tracker = remember { ReqCollapseTracker() }
    var collapsed by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val y = if (grid.firstVisibleItemIndex > 0) 10_000f else grid.firstVisibleItemScrollOffset.toFloat() / density.density
                if (tracker.onScroll(y, -available.y / density.density)) collapsed = tracker.collapsed
                return Offset.Zero
            }
        }
    }
    // ★ 탭 · 보기 · 필터 · 정렬이 바뀌면 맨 위 · 펼친 머리로(접힌 채 짧은 목록이면 위가 비어 보인다).
    LaunchedEffect(s.tab, s.hiddenOnly, s.view, s.filter, s.sort) { tracker.reset(); collapsed = false; grid.scrollToItem(0) }
    // 숨기기 등으로 목록이 한 화면 안에 들어오면 다시 편다.
    LaunchedEffect(grid) {
        androidx.compose.runtime.snapshotFlow { !grid.canScrollForward && !grid.canScrollBackward }
            .collect { fits -> if (fits && collapsed) { tracker.reset(); collapsed = false } }
    }
    val progress by animateFloatAsState(if (collapsed) 1f else 0f, tween(280, easing = Ease), label = "collapse")
    val floatState = com.muyeon.app.ui.components.rememberLessonRequestFloatState {
        if (grid.firstVisibleItemIndex == 0) grid.firstVisibleItemScrollOffset / density.density else Float.MAX_VALUE
    }
    CursorLoadMoreEffect(grid, canLoad = s.hasMore && !s.loadingMore) { viewModel.loadMore() }

    var headerH by remember { mutableFloatStateOf(0f) }
    var tabRowH by remember { mutableFloatStateOf(0f) }
    val actions = remember {
        ReqCardActions(
            // iOS 와 같게 — 카드를 눌러도 · [견적 보내기] · [보낸 견적]을 눌러도 같은 상세 시트 하나.
            onOpen = { detailId = it.id },
            onSend = { detailId = it.id },
            onHide = { hideId = it.id },
            onUnhide = { viewModel.unhide(it) },
        )
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            // ★ 12-18 오후 앱 채용 화면과 같은 위 바(주황 · 제목 왼쪽 · 뒤로).
            MainTopBar(stringResource(R.string.reqlist_title), onBack = onBack, modifier = Modifier.testTag("reqlist.topbar"))
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                // 목록 — 위 머리 높이만큼 비우고 시작.
                val topPad = with(density) { headerH.toDp() }
                Box(Modifier.fillMaxSize().nestedScroll(floatState.connection).nestedScroll(nested)) {
                    when (val l = s.list) {
                        ReqListUiState.Loading -> ReqLoadingView(s.view, Modifier.fillMaxSize().padding(top = topPad))
                        is ReqListUiState.Error -> ReqMessageView(
                            title = l.message ?: stringResource(R.string.common_list_failed), sub = null,
                            button = stringResource(R.string.common_retry), tag = "reqlist.retry",
                            modifier = Modifier.padding(top = topPad + 80.dp),
                        ) { viewModel.refresh() }
                        else -> {
                            val items = (l as? ReqListUiState.Content)?.items.orEmpty()
                            val cols = if (s.view == ReqViewMode.GRID) 2 else 1
                            val side = Dimensions.spacingL
                            LazyVerticalGrid(
                                GridCells.Fixed(cols), Modifier.fillMaxSize().testTag("reqlist.list"), grid,
                                contentPadding = PaddingValues(start = side, end = side, top = topPad + Dimensions.spacingXS, bottom = 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
                            ) {
                                if (s.hiddenOnly) item(key = "hhead", span = { GridItemSpan(maxLineSpan) }) {
                                    HiddenHead(s.total) { viewModel.showHidden(false) }
                                }
                                if (items.isEmpty()) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                    if (s.hiddenOnly) HiddenEmptyBlock()
                                    else ListEmptyBlock(canReset = s.filter.count > 0) { viewModel.applyFilter(ReqListFilter()) }
                                }
                                items(items, key = { it.id }) { item ->
                                    val m = Modifier.animateItem()
                                    when (s.view) {
                                        ReqViewMode.GRID -> ReqJobCard(item, now, big = false, hiddenList = s.hiddenOnly, actions = actions, modifier = m, newIds = s.newIds)
                                        ReqViewMode.COMPACT -> ReqCompactCard(item, now, s.hiddenOnly, actions, m)
                                        ReqViewMode.LARGE -> ReqJobCard(item, now, big = true, hiddenList = s.hiddenOnly, actions = actions, modifier = m, newIds = s.newIds)
                                    }
                                }
                                if (s.loadingMore) item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = AppColors.Primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                    }
                                }
                                item(key = "foot", span = { GridItemSpan(maxLineSpan) }) {
                                    // ★ 12-19 컴포넌트 분리 — 숨긴 목록 끝 · 보통 목록 끝은 따로 만든 컴포넌트.
                                    if (s.hiddenOnly) HiddenListFoot() else HiddenCountFoot(s.hiddenCount ?: 0) { viewModel.showHidden(true) }
                                }
                            }
                        }
                    }
                }

                // 위 머리 — 접히면 탭 줄만 위 바 밑으로 숨는다(칩 · 보기 줄은 따라 올라와 남는다).
                Header(
                    s = s, progress = progress, collapsed = collapsed,
                    onTab = viewModel::selectTab, onSort = viewModel::selectSort, onView = viewModel::selectView,
                    onFilter = { draft = s.filter; filterOpen = true },
                    onQuick = viewModel::applyFilter,
                    onTabRowHeight = { tabRowH = it },
                    modifier = Modifier.onSizeChanged { if (progress == 0f) headerH = it.height.toFloat() }
                        .graphicsLayer { translationY = -tabRowH * progress },
                )
                ReqTopToast(toast, Modifier.align(Alignment.TopCenter))
            }
        }
        ReqUndoBar(undo, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        // ★ 2026-12-19 떠 있는 [레슨 / 요청] — 강사도 배우는 쪽으로 요청할 수 있다. 되돌리기 줄(아래 66) 위에 둔다.
        // ★ 12-19 사용자: 강사가 요청을 보는 목록이라 [레슨 요청] 떠 있는 카드 없음.

        // 필터 시트.
        ReqOverlay(filterOpen, onDismiss = { filterOpen = false }) {
            ReqFilterSheet(
                draft = draft, onDraft = { draft = it }, count = draftCount, sidoCounts = s.sidoCounts, mySido = s.mySido,
                guOf = { gus[it].orEmpty() },
                onReset = { draft = ReqListFilter() },
                onApply = { filterOpen = false; viewModel.applyFilter(draft) },
                onClose = { filterOpen = false },
            )
        }
        // 상세 시트(H안).
        var shownDetail by remember { mutableStateOf<ReqListItem?>(null) }
        if (detail != null) shownDetail = detail
        ReqOverlay(detail != null, onDismiss = { detailId = null }, dim = .45f, durationMs = 320) {
            shownDetail?.let { d ->
                ReqDetailSheet(
                    item = d, now = now, balance = s.balance, cost = cost, busy = gate.checking,
                    onClose = { detailId = null },
                    onAction = { a ->
                        when (a) {
                            ReqDetailAction.SEND -> scope.launch { gate.request(d.toQuoteFull()) }
                            ReqDetailAction.VIEW_SENT -> context.launchScreen(QuoteBrowseActivity.requestIntent(context, d.id.toInt()))
                            ReqDetailAction.CHARGE -> {
                                val bal = s.balance ?: 0
                                shortage.show(PointShortage(PointCostTable.QUOTE_SEND, cost, bal, (cost - bal).coerceAtLeast(0), emptyList()))
                                shortage.buy(chargeLabel)
                            }
                        }
                    },
                )
            }
        }
        // 숨기기 시트.
        var shownHide by remember { mutableStateOf<ReqListItem?>(null) }
        if (hideItem != null) shownHide = hideItem
        ReqOverlay(hideItem != null, onDismiss = { hideId = null }, dim = .4f, durationMs = 280) {
            shownHide?.let { h ->
                ReqHideSheet(
                    h, viewModel.canHideRequester(h),
                    onPick = { mode -> hideId = null; viewModel.hide(h, mode) },
                    onCancel = { hideId = null },
                )
            }
        }
    }

    QuoteProfileGateHost(gate) { quote ->
        val item = s.items.firstOrNull { it.id == quote.id.toLong() }
        QuoteComposeOpener(
            gate, quote,
            QuoteComposeRequest(
                quoteId = quote.id, categoryId = quote.categoryId,
                title = item?.let { ReqLabels.title(it) }, sub = item?.let { ReqLabels.whoRegion(it) },
            ),
        ) { out ->
            if (out != null) {
                // 보냄 — 상세 시트를 닫고, 그 카드만 '보낸 견적'으로 · "견적을 보냈습니다".
                detailId = null
                if (extraDetail?.id == out.quoteId.toLong()) extraDetail = extraDetail?.copy(mySent = !out.declined)
                viewModel.onSent(out.quoteId.toLong(), out.declined)
            }
        }
    }
    PointShortageHost(shortage, chargeLabel)
}

/** 목록 카드 → 견적 작성에 넘길 최소 요청 값(작성 화면이 GET /quotes/:id 로 다시 읽는다). */
fun ReqListItem.toQuoteFull(): QuoteFull = QuoteFull(
    id = id.toInt(), categoryId = categoryId, region = region ?: regionLabel, status = "OPEN", createdAt = createdAt,
    acceptedResponseId = null, answers = null, targetTeacherId = targetTeacherId?.toInt(), targetTeacher = null,
    expiresAt = expiresAt, guestRequest = guestRequest, requesterType = requesterType, placeOwner = placeOwner,
)

@Composable
private fun Header(
    s: ReqListState,
    progress: Float,
    collapsed: Boolean,
    onTab: (ReqRequesterType) -> Unit,
    onSort: (ReqSort) -> Unit,
    onView: (ReqViewMode) -> Unit,
    onFilter: () -> Unit,
    onQuick: (ReqListFilter) -> Unit,
    onTabRowHeight: (Float) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxWidth().background(AppColors.Surface).testTag("reqlist.header")) {
        // 탭 — 채용 [구인 · 대타공고 · 공간] 칩과 같은 칩(고르면 검정). 접히면 흐려지며 위 바 밑으로.
        Row(
            Modifier.fillMaxWidth().onSizeChanged { onTabRowHeight(it.height.toFloat()) }
                .graphicsLayer { alpha = 1f - progress }
                .padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingM),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReqRequesterType.entries.forEach { t ->
                Chip(
                    stringResource(if (t == ReqRequesterType.GENERAL) R.string.reqlist_tab_general else R.string.reqlist_tab_academy),
                    selected = t == s.tab, onClick = { if (!collapsed) onTab(t) }, modifier = Modifier.testTag("reqlist.tab.${t.code}"),
                )
            }
        }
        // 빠른 칩 — 같은 칩 모양. 쓸 수 없는 칩(내 지역 모름 등)은 자리를 지키고 흐리게.
        val f = s.filter
        val myCat = s.myCategoryIds.firstOrNull()
        // 숨긴 목록을 보는 동안은 빠른 칩을 흐리게 · 누를 수 없게(iOS 와 같다).
        Row(
            Modifier.fillMaxWidth().padding(top = Dimensions.spacingS).fadeAlpha(if (s.hiddenOnly) .35f else 1f)
                .horizontalScroll(rememberScrollState(), enabled = !s.hiddenOnly)
                .padding(start = Dimensions.gutter, end = Dimensions.gutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val off = s.hiddenOnly
            QuickChip(stringResource(R.string.reqlist_quick_region), s.mySido != null && s.mySido in f.regionCodes, enabled = s.mySido != null, locked = off, tag = "reqlist.q.region") {
                s.mySido?.let { onQuick(f.toggleSido(it)) }
            }
            QuickChip(stringResource(R.string.reqlist_quick_genre), myCat != null && myCat in f.categories, enabled = myCat != null, locked = off, tag = "reqlist.q.genre") {
                myCat?.let { onQuick(f.copy(categories = ReqListFilter.toggle(f.categories, it))) }
            }
            QuickChip(stringResource(R.string.reqlist_quick_asap), f.asap, locked = off, tag = "reqlist.q.asap") { onQuick(f.copy(asap = !f.asap)) }
            QuickChip(stringResource(R.string.reqlist_quick_private), "private" in f.formats, locked = off, tag = "reqlist.q.private") {
                onQuick(f.copy(formats = ReqListFilter.toggle(f.formats, "private")))
            }
            QuickChip(stringResource(R.string.reqlist_quick_not_sent), f.notSent, locked = off, tag = "reqlist.q.notSent") { onQuick(f.copy(notSent = !f.notSent)) }
        }
        // 보기 3개(채용 보기 버튼) · 요청 n건 · 정렬 · 필터 아이콘(적용 중이면 주황 점).
        //   ★ 12-18 저녁 iOS barRow 숫자 그대로 — 좌우 20 · 위아래 12 · 모든 칸 사이 12 · 32 칸 아이콘.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    Triple(ReqViewMode.GRID, R.drawable.ic_web_square, R.string.reqlist_view_grid),
                    Triple(ReqViewMode.COMPACT, R.drawable.ic_web_menu, R.string.reqlist_view_list),
                    Triple(ReqViewMode.LARGE, R.drawable.ic_req_view_card, R.string.reqlist_view_card),
                ).forEach { (mode, icon, cd) ->
                    ViewModeButton(
                        icon, stringResource(cd), mode == s.view, Modifier.testTag("reqlist.view.${mode.key}"),
                        iconSize = if (mode == ReqViewMode.LARGE) 16.dp else 32.dp,
                    ) { onView(mode) }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.reqlist_count_prefix)); append(" ")
                    withStyle(SpanStyle(color = AppColors.TextHead, fontWeight = FontWeight.SemiBold)) { append(s.total.toString()) }
                    append(stringResource(R.string.reqlist_count_suffix))
                },
                style = AppTypography.Sub13, color = AppColors.TextSub,
                modifier = Modifier.fadeAlpha(if (s.list is ReqListUiState.Loading) 0f else 1f).testTag("reqlist.count"),
            )
            SortButton(s.sort, onSort)
            ReqFilterButton(s.filter.count > 0, stringResource(R.string.reqlist_filter), onFilter, Modifier.testTag("reqlist.q.filter"))
        }
    }
}

/** 필터 아이콘 — iOS 와 같은 32 칸 · 24 아이콘(진한 색) · 고르면 오른쪽 위 주황 점 7(자리는 늘 지킨다). */
@Composable
private fun ReqFilterButton(on: Boolean, cd: String, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.size(32.dp).clickable(onClickLabel = cd, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_web_filter), cd, tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconL))
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-2).dp, y = 3.dp).size(7.dp).fadeAlpha(if (on) 1f else 0f)
                .background(AppColors.Primary, androidx.compose.foundation.shape.CircleShape),
        )
    }
}

@Composable
private fun QuickChip(text: String, on: Boolean, enabled: Boolean = true, locked: Boolean = false, tag: String, onClick: () -> Unit) {
    Chip(text, on, onClick = { if (enabled && !locked) onClick() }, modifier = Modifier.fadeAlpha(if (enabled) 1f else .35f).testTag(tag))
}

@Composable
private fun SortButton(sort: ReqSort, onSort: (ReqSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(32.dp).clickable { open = true }.testTag("reqlist.sort"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(if (sort == ReqSort.NEW) R.string.reqlist_sort_new else R.string.reqlist_sort_deadline),
                style = AppTypography.Sub13SemiBold, color = AppColors.TextBody,
            )
            // 작은 채운 삼각형(▾) — iOS ReqCaretIcon: 8 칸 · 위 30% ~ 아래 80% · #4A4A4A.
            Box(
                Modifier.size(8.dp).drawBehind {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(0f, size.height * .3f); lineTo(size.width, size.height * .3f); lineTo(size.width / 2, size.height * .8f); close()
                    }
                    drawPath(p, Color(0xFF4A4A4A))
                },
            )
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = AppColors.Surface, shape = RoundedCornerShape(12.dp)) {
            listOf(ReqSort.NEW to R.string.reqlist_sort_new, ReqSort.DEADLINE to R.string.reqlist_sort_deadline).forEach { (k, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(label), style = if (k == sort) AppTypography.Body14SemiBold else AppTypography.Body14,
                            color = AppColors.TextHead,
                        )
                    },
                    onClick = { open = false; onSort(k) },
                    modifier = Modifier.background(if (k == sort) AppColors.SurfaceMuted else AppColors.Surface).testTag("reqlist.sort.${k.code}"),
                )
            }
        }
    }
}

/** 목록이 비어 있음 — iOS ReqMessageView: 굵은 15 제목 · 12.5 안내 · [필터 초기화](고른 필터가 없으면 자리만). */
@Composable
private fun ListEmptyBlock(canReset: Boolean, onReset: () -> Unit) {
    ReqMessageView(
        title = stringResource(R.string.reqlist_empty),
        sub = stringResource(R.string.reqlist_empty_sub),
        button = if (canReset) stringResource(R.string.reqlist_reset_filter) else null,
        tag = "reqlist.reset",
        modifier = Modifier.padding(top = 80.dp),
        onClick = onReset,
    )
}

/** 숨긴 요청이 없음 — 제목만(안내 · 버튼 자리는 투명으로 지킨다). */
@Composable
private fun HiddenEmptyBlock() {
    ReqMessageView(
        title = stringResource(R.string.reqlist_hidden_empty), sub = null, button = null,
        tag = "reqlist.reset", modifier = Modifier.padding(top = 60.dp), onClick = {},
    )
}

@Composable
private fun ReqMessageView(title: String, sub: String?, button: String?, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = reqStyle(15f, 700, Color(0xFF101116)))
        Text(sub ?: " ", style = reqStyle(12.5f, 500, ReqPalette.Muted), modifier = Modifier.fadeAlpha(if (sub == null) 0f else 1f))
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier.padding(top = 6.dp).size(140.dp, 40.dp).fadeAlpha(if (button == null) 0f else 1f)
                .clip(shape).border(1.5.dp, Color(0xFFF58232), shape)
                .clickable(enabled = button != null, onClick = onClick).testTag(tag),
            contentAlignment = Alignment.Center,
        ) { Text(button ?: " ", style = reqStyle(13f, 700, ReqPalette.Deadline)) }
    }
}

/** 숨긴 목록 위 — "숨긴 요청 · n개" + 오른쪽 "‹ 목록으로 돌아가기" · 아래 작은 안내(iOS hiddenHead). */
@Composable
private fun HiddenHead(count: Int, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.reqlist_hidden_head, count), style = reqStyle(13f, 700, Color(0xFF101116)), modifier = Modifier.weight(1f))
            Text(
                "‹ " + stringResource(R.string.reqlist_hidden_back), style = reqStyle(12f, 600, ReqPalette.Deadline),
                modifier = Modifier.clickable(onClick = onBack).testTag("reqlist.hidden.back"),
            )
        }
        Text(stringResource(R.string.reqlist_hidden_head_sub), style = reqStyle(11.5f, 500, ReqPalette.Muted))
    }
}

/** 보통 목록 끝 — "숨긴 요청 n개 [보기]"(0개면 자리만 · 투명). */
@Composable
private fun HiddenCountFoot(count: Int, onView: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).fadeAlpha(if (count > 0) 1f else 0f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Text(stringResource(R.string.reqlist_hidden_foot, count), style = reqStyle(12f, 600, ReqPalette.Muted))
        Text(
            stringResource(R.string.reqlist_hidden_view), style = reqStyle(12f, 700, ReqPalette.Deadline).copy(textDecoration = TextDecoration.Underline),
            modifier = Modifier.clickable(enabled = count > 0, onClick = onView).testTag("reqlist.hidden.view"),
        )
    }
    Spacer(Modifier.height(70.dp))
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

/** 숨긴 목록 끝 — 빈 자리만(돌아가기는 위 머리에). */
@Composable
private fun HiddenListFoot() = Column(Modifier.fillMaxWidth()) {
    Spacer(Modifier.height(90.dp))
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

/** 불러오는 중 — 카드 자리 흐린 칸(보기 방식에 맞춘 모양 · iOS ReqLoadingView). 보기마다 따로 만든 컴포넌트를 고르기만. */
@Composable
private fun ReqLoadingView(view: ReqViewMode, modifier: Modifier) {
    Column(modifier.padding(horizontal = Dimensions.spacingL, vertical = Dimensions.spacingXS).clipToBounds().testTag("reqlist.loading"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (view) {
            ReqViewMode.GRID -> ReqGridSkeleton()
            ReqViewMode.LARGE -> ReqRowSkeleton(360.dp)
            ReqViewMode.COMPACT -> ReqRowSkeleton(90.dp)
        }
    }
}

/** 2칸 격자 흐린 칸 3줄. */
@Composable
private fun ReqGridSkeleton() {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    repeat(3) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) { Box(Modifier.weight(1f).height(300.dp).background(AppColors.SurfaceMuted, shape)) }
        }
    }
}

/** 한 줄 카드 흐린 칸 5개. */
@Composable
private fun ReqRowSkeleton(height: androidx.compose.ui.unit.Dp) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    repeat(5) { Box(Modifier.fillMaxWidth().height(height).background(AppColors.SurfaceMuted, shape)) }
}

/** 위 알림 — 진한 회색 둥근 네모 · 흰 13 글(iOS toast). 2초 뒤 사라진다. */
@Composable
private fun ReqTopToast(toast: MuyeonToastData?, modifier: Modifier) {
    var shown by remember { mutableStateOf<MuyeonToastData?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(toast?.seq) {
        if (toast == null) return@LaunchedEffect
        shown = toast; visible = true
        delay(toast.stayMs.toLong()); visible = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible, modifier,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it / 2 },
    ) {
        Text(
            shown?.message.orEmpty(), style = reqStyle(13f, 600, Color.White),
            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1F1F1F))
                .padding(horizontal = 16.dp, vertical = 11.dp).testTag("reqlist.toast"),
        )
    }
}

/** 아래 되돌리기 줄(4초) — 검정 둥근 14 · 높이 48 · 오른쪽 주황 [되돌리기] 84×34(iOS ReqUndoBar). */
@Composable
private fun ReqUndoBar(undo: MuyeonToastData?, modifier: Modifier) {
    var shown by remember { mutableStateOf<MuyeonToastData?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(undo?.seq) {
        if (undo == null) { visible = false; return@LaunchedEffect }
        shown = undo; visible = true
        delay(undo.stayMs.toLong()); visible = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible, modifier,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it },
    ) {
        val u = shown ?: return@AnimatedVisibility
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, bottom = 18.dp).fillMaxWidth().height(48.dp)
                .clip(RoundedCornerShape(14.dp)).background(AppColors.ChipSelectedBg)
                .padding(start = 16.dp, end = 8.dp).testTag("muyeon.toast"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(u.message, style = AppTypography.Sub13SemiBold, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(84.dp, 34.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.Primary)
                    .clickable { visible = false; u.onAction?.invoke() }.testTag("muyeon.toast.action"),
                contentAlignment = Alignment.Center,
            ) { Text(u.actionLabel.orEmpty(), style = AppTypography.Sub13SemiBold, color = Color.White, maxLines = 1) }
        }
    }
}
