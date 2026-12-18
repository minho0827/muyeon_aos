package com.muyeon.app.ui.reqlist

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
import com.muyeon.app.ui.components.EmptyView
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
import com.muyeon.app.ui.reqlist.components.ReqGridCard
import com.muyeon.app.ui.reqlist.components.ReqGu
import com.muyeon.app.ui.reqlist.components.ReqHideSheet
import com.muyeon.app.ui.reqlist.components.ReqLargeCard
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
private val Orange = Color(0xFFF58232)
private val OrangeDeep = Color(0xFFC2540F)

/**
 * ★ 2026-12-18 레슨을 찾는 회원(강사가 보는 요청 목록) 새 화면 — 시안 muyeon-backend docs/plans/req-list-mock.html 그대로.
 *   위: [뒤로] 제목 · 탭(일반 회원 | 학원 · 단체) · 빠른 칩 · "요청 n건 / 최신순 / 보기 셋".
 *   아래로 내리면 제목이 올라가 사라지고, 고른 탭 이름이 [뒤로] 옆으로 옮겨 간다(0.28초). 위로 12 넘게 올리면 되돌아온다.
 *   카드 · 카드의 [견적 보내기]는 같은 상세 시트 하나를 연다. 시트의 [견적 보내기] → 견적 작성 전체 화면(결과를 돌려받음).
 */
@Composable
fun ReqListScreen(viewModel: ReqListViewModel, onBack: () -> Unit) {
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
    val detail = s.items.firstOrNull { it.id == detailId }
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
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            val seq = System.nanoTime()
            when (e) {
                is ReqListEvent.Hidden -> undo = MuyeonToastData(seq, if (e.count > 1) tHiddenN.format(e.count) else tHidden, tUndo, { undo = null; viewModel.undoHide() }, stayMs = 4_000)
                ReqListEvent.Unhidden -> toast = MuyeonToastData(seq, tUnhidden, stayMs = 2_000)
                ReqListEvent.Failed -> toast = MuyeonToastData(seq, tFailed, stayMs = 2_000)
                ReqListEvent.Sent -> toast = MuyeonToastData(seq, tSent, stayMs = 2_000)
                ReqListEvent.Declined -> toast = MuyeonToastData(seq, tDeclined, stayMs = 2_000)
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
    CursorLoadMoreEffect(grid, canLoad = s.hasMore && !s.loadingMore) { viewModel.loadMore() }

    var headerH by remember { mutableFloatStateOf(0f) }
    val actions = remember {
        ReqCardActions(
            onOpen = { detailId = it.id },
            onSend = { item ->
                if (item.mySent) context.launchScreen(QuoteBrowseActivity.requestIntent(context, item.id.toInt()))
                else detailId = item.id
            },
            onHide = { hideId = it.id },
            onUnhide = { viewModel.unhide(it) },
        )
    }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Box(Modifier.statusBarsPadding().fillMaxWidth().weight(1f).background(ReqPalette.PageBg)) {
            // 목록 — 위 머리 높이만큼 비우고 시작(머리 아래 8 띄움).
            val topPad = with(density) { headerH.toDp() } + 8.dp
            Box(Modifier.fillMaxSize().nestedScroll(nested)) {
                when (val l = s.list) {
                    ReqListUiState.Loading -> Box(Modifier.fillMaxSize().padding(top = topPad), contentAlignment = Alignment.TopCenter) {
                        CircularProgressIndicator(color = Orange, strokeWidth = 2.dp, modifier = Modifier.padding(top = 60.dp).size(28.dp))
                    }
                    is ReqListUiState.Error -> EmptyView(
                        title = l.message ?: stringResource(R.string.common_list_failed),
                        modifier = Modifier.fillMaxSize().padding(top = topPad),
                        buttonText = stringResource(R.string.common_retry), onButton = { viewModel.refresh() },
                    )
                    else -> {
                        val items = (l as? ReqListUiState.Content)?.items.orEmpty()
                        val cols = if (s.view == ReqViewMode.GRID) 2 else 1
                        LazyVerticalGrid(
                            GridCells.Fixed(cols), Modifier.fillMaxSize().testTag("reqlist.list"), grid,
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPad, bottom = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(if (s.view == ReqViewMode.GRID) 8.dp else if (s.view == ReqViewMode.COMPACT) 8.dp else 12.dp),
                        ) {
                            if (s.hiddenOnly) item(key = "hhead", span = { GridItemSpan(maxLineSpan) }) {
                                Column(Modifier.padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 2.dp)) {
                                    Text(stringResource(R.string.reqlist_hidden_head, s.total), style = reqStyle(14f, 800, Color(0xFF3A2A22)))
                                    Text(stringResource(R.string.reqlist_hidden_head_sub), style = reqStyle(11.5f, 600, ReqPalette.Muted), modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                            if (items.isEmpty()) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                EmptyBlock(s.hiddenOnly) { viewModel.applyFilter(ReqListFilter()) }
                            }
                            items(items, key = { it.id }) { item ->
                                val m = Modifier.animateItem()
                                when (s.view) {
                                    ReqViewMode.GRID -> ReqGridCard(item, now, s.hiddenOnly, actions, m)
                                    ReqViewMode.COMPACT -> ReqCompactCard(item, now, s.hiddenOnly, actions, m)
                                    ReqViewMode.LARGE -> ReqLargeCard(item, now, s.hiddenOnly, actions, m)
                                }
                            }
                            if (s.loadingMore) item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Orange, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                }
                            }
                            item(key = "foot", span = { GridItemSpan(maxLineSpan) }) {
                                HiddenFoot(s.hiddenOnly, s.hiddenCount ?: 0) { viewModel.showHidden(!s.hiddenOnly) }
                            }
                        }
                    }
                }
            }

            // 위 머리(접히면 48 올라감).
            Header(
                s = s, progress = progress, collapsed = collapsed,
                onTab = viewModel::selectTab, onSort = viewModel::selectSort, onView = viewModel::selectView,
                onFilter = { draft = s.filter; filterOpen = true },
                onQuick = viewModel::applyFilter,
                modifier = Modifier.onSizeChanged { if (progress == 0f) headerH = it.height.toFloat() }
                    .graphicsLayer { translationY = -48.dp.toPx() * progress },
            )
            // [뒤로] — 늘 그 자리.
            Box(
                Modifier.padding(start = 6.dp).size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(onClick = onBack).testTag("reqlist.back"),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_req_back), stringResource(R.string.reqlist_back), tint = Color.Unspecified, modifier = Modifier.size(20.dp)) }

            MuyeonToastHost(toast, Modifier.align(Alignment.TopCenter).padding(top = 56.dp), bottomPadding = 0.dp)
            MuyeonToastHost(undo, Modifier.align(Alignment.BottomCenter), bottomPadding = 18.dp)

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
                        item = d, now = now, balance = s.balance, cost = cost, pointsOn = s.pointsOn, busy = gate.checking,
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
    modifier: Modifier,
) {
    val density = LocalDensity.current
    Column(modifier.fillMaxWidth().background(ReqPalette.PageBg).testTag("reqlist.header")) {
        Box(Modifier.fillMaxWidth().height(48.dp).background(Color.White), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.reqlist_title), style = reqStyle(15f, 700, Color(0xFF101116), 1f),
                modifier = Modifier.graphicsLayer { alpha = 1f - progress; translationY = -10.dp.toPx() * progress },
            )
        }
        // 탭 — 접히면 고른 탭 글자가 [뒤로] 옆(왼쪽 52)으로 옮겨 가고 15 크기, 다른 탭은 사라진다.
        Row(Modifier.fillMaxWidth().height(48.dp).background(Color.White).drawBehind {
            drawLine(Color(0xFFEEEEEE), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }) {
            ReqRequesterType.entries.forEach { t ->
                val on = t == s.tab
                var labelX by remember { mutableFloatStateOf(0f) }
                val targetX = with(density) { 52.dp.toPx() }
                Box(
                    Modifier.weight(1f).fillMaxSize()
                        .graphicsLayer { alpha = if (on) 1f else 1f - progress }
                        .clickable(enabled = !collapsed) { onTab(t) }
                        .drawBehind {
                            if (on) drawRect(Color(0xFF101116).copy(alpha = 1f - progress), Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
                        }
                        .testTag("reqlist.tab.${t.code}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(if (t == ReqRequesterType.GENERAL) R.string.reqlist_tab_general else R.string.reqlist_tab_academy),
                        style = reqStyle(13f, if (on) 800 else 600, if (on) Color(0xFF101116) else Color(0xFF8E8E8E), 1f),
                        modifier = Modifier
                            .onGloballyPositioned { if (progress == 0f) labelX = it.positionInRoot().x }
                            .graphicsLayer {
                                if (on) {
                                    transformOrigin = TransformOrigin(0f, .5f)
                                    translationX = (targetX - labelX) * progress
                                    val sc = 1f + (15f / 13f - 1f) * progress
                                    scaleX = sc; scaleY = sc
                                }
                            },
                    )
                }
            }
        }
        // 빠른 칩.
        val f = s.filter
        val myCat = s.myCategoryIds.firstOrNull()
        Row(
            Modifier.fillMaxWidth().background(Color.White).drawBehind {
                drawLine(Color(0xFFF0F0F0), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
            }.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChipButton(f.count, onFilter)
            QuickChip(stringResource(R.string.reqlist_quick_region), s.mySido != null && s.mySido in f.regionCodes, enabled = s.mySido != null, tag = "reqlist.q.region") {
                s.mySido?.let { onQuick(f.toggleSido(it)) }
            }
            QuickChip(stringResource(R.string.reqlist_quick_genre), myCat != null && myCat in f.categories, enabled = myCat != null, tag = "reqlist.q.genre") {
                myCat?.let { onQuick(f.copy(categories = ReqListFilter.toggle(f.categories, it))) }
            }
            QuickChip(stringResource(R.string.reqlist_quick_asap), f.asap, tag = "reqlist.q.asap") { onQuick(f.copy(asap = !f.asap)) }
            QuickChip(stringResource(R.string.reqlist_quick_private), "private" in f.formats, tag = "reqlist.q.private") {
                onQuick(f.copy(formats = ReqListFilter.toggle(f.formats, "private")))
            }
            QuickChip(stringResource(R.string.reqlist_quick_not_sent), f.notSent, tag = "reqlist.q.notSent") { onQuick(f.copy(notSent = !f.notSent)) }
        }
        // 요청 n건 · 정렬 · 보기.
        Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.reqlist_count_prefix)); append(" ")
                    withStyle(SpanStyle(color = Color(0xFF101116), fontWeight = FontWeight(800))) { append(s.total.toString()) }
                    append(stringResource(R.string.reqlist_count_suffix))
                },
                style = reqStyle(12f, 600, Color(0xFF6E5E55), 1f),
                modifier = Modifier.weight(1f).alpha(if (s.list is ReqListUiState.Loading) 0f else 1f).testTag("reqlist.count"),
            )
            SortButton(s.sort, onSort)
            Spacer(Modifier.size(6.dp))
            ViewToggle(s.view, onView)
        }
    }
}

@Composable
private fun FilterChipButton(n: Int, onClick: () -> Unit) {
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Color(0xFF101116), RoundedCornerShape(16.dp)).background(Color.White)
            .clickable(onClick = onClick).padding(horizontal = 11.dp).testTag("reqlist.q.filter"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(R.drawable.ic_req_filter), null, tint = Color.Unspecified, modifier = Modifier.size(14.dp))
        Text(stringResource(R.string.reqlist_filter), style = reqStyle(12f, 600, Color(0xFF101116), 1f))
        Box(
            Modifier.alpha(if (n > 0) 1f else 0f).widthIn(min = 16.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(Orange).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) { Text(n.toString(), style = reqStyle(10f, 700, Color.White, 1f)) }
    }
}

@Composable
private fun QuickChip(text: String, on: Boolean, enabled: Boolean = true, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.height(32.dp).alpha(if (enabled) 1f else .35f).clip(RoundedCornerShape(16.dp))
            .border(1.dp, if (on) Orange else Color(0xFFE3E3E3), RoundedCornerShape(16.dp))
            .background(if (on) Color(0xFFFFF6EF) else Color.White)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 11.dp).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = reqStyle(12f, 600, if (on) OrangeDeep else Color(0xFF4A4A4A), 1f), maxLines = 1) }
}

@Composable
private fun SortButton(sort: ReqSort, onSort: (ReqSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            stringResource(if (sort == ReqSort.NEW) R.string.reqlist_sort_new else R.string.reqlist_sort_deadline) + " ▾",
            style = reqStyle(12f, 600, Color(0xFF4A4A4A), 1f),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { open = true }.padding(horizontal = 2.dp, vertical = 6.dp).testTag("reqlist.sort"),
        )
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Color.White, shape = RoundedCornerShape(12.dp)) {
            listOf(ReqSort.NEW to R.string.reqlist_sort_new, ReqSort.DEADLINE to R.string.reqlist_sort_deadline).forEach { (k, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label), style = reqStyle(13f, 600, if (k == sort) OrangeDeep else Color(0xFF101116))) },
                    onClick = { open = false; onSort(k) },
                    modifier = Modifier.background(if (k == sort) Color(0xFFFFF6EF) else Color.White).testTag("reqlist.sort.${k.code}"),
                )
            }
        }
    }
}

@Composable
private fun ViewToggle(view: ReqViewMode, onView: (ReqViewMode) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xFFEFE9E4)).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            Triple(ReqViewMode.GRID, R.drawable.ic_req_view_grid, R.string.reqlist_view_grid),
            Triple(ReqViewMode.COMPACT, R.drawable.ic_req_view_list, R.string.reqlist_view_list),
            Triple(ReqViewMode.LARGE, R.drawable.ic_req_view_card, R.string.reqlist_view_card),
        ).forEach { (mode, icon, cd) ->
            val on = mode == view
            Box(
                Modifier.size(28.dp, 26.dp)
                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(7.dp)) else Modifier)
                    .clip(RoundedCornerShape(7.dp)).background(if (on) Color.White else Color.Transparent)
                    .clickable { onView(mode) }.testTag("reqlist.view.${mode.key}"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), stringResource(cd), tint = if (on) Color(0xFF221A15) else Color(0xFFA89A90), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyBlock(hiddenOnly: Boolean, onReset: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(if (hiddenOnly) R.string.reqlist_hidden_empty else R.string.reqlist_empty), style = reqStyle(13f, 600, Color(0xFF8E8E8E), 1.6f))
        if (!hiddenOnly) {
            Text(stringResource(R.string.reqlist_empty_sub), style = reqStyle(13f, 600, Color(0xFF8E8E8E), 1.6f))
            Box(
                Modifier.padding(top = 10.dp).height(36.dp).clip(RoundedCornerShape(9.dp)).border(1.dp, Orange, RoundedCornerShape(9.dp))
                    .background(Color.White).clickable(onClick = onReset).padding(horizontal = 14.dp).testTag("reqlist.reset"),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.reqlist_reset_filter), style = reqStyle(12f, 700, OrangeDeep, 1f)) }
        }
    }
}

/** 목록 끝 — "숨긴 요청 n개 [보기]"(0개면 자리만) · 숨긴 목록에서는 "‹ 목록으로 돌아가기". */
@Composable
private fun HiddenFoot(hiddenOnly: Boolean, count: Int, onToggle: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 22.dp), contentAlignment = Alignment.Center) {
        if (hiddenOnly) {
            Text(
                "‹ " + stringResource(R.string.reqlist_hidden_back), style = reqStyle(12f, 800, OrangeDeep).copy(textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable(onClick = onToggle).padding(6.dp).testTag("reqlist.hidden.back"),
            )
        } else {
            Row(Modifier.alpha(if (count > 0) 1f else 0f), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.reqlist_hidden_foot, count), style = reqStyle(12f, 600, ReqPalette.Muted))
                Text(
                    stringResource(R.string.reqlist_hidden_view), style = reqStyle(12f, 800, OrangeDeep).copy(textDecoration = TextDecoration.Underline),
                    modifier = Modifier.clickable(enabled = count > 0, onClick = onToggle).padding(start = 4.dp, top = 6.dp, bottom = 6.dp, end = 6.dp).testTag("reqlist.hidden.view"),
                )
            }
        }
    }
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}
