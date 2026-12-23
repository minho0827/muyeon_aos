package com.muyeon.app.ui.style

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.main.TabReselectEffect
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.style.components.StyleChipRow
import com.muyeon.app.ui.style.components.StyleSortRow
import com.muyeon.app.ui.style.components.StyleTopBar
import com.muyeon.app.ui.style.feed.StyleChipPage
import com.muyeon.app.ui.style.feed.StyleChipPageView
import com.muyeon.app.ui.style.feed.StyleFeedRules
import com.muyeon.app.ui.style.feed.StyleGridExtras
import com.muyeon.app.ui.style.feed.StylePageEmptyText
import com.muyeon.app.ui.style.search.StyleSearchHome
import com.muyeon.app.ui.style.search.StyleSearchResults
import com.muyeon.app.ui.style.search.StyleSearchViewModel
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleSort
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-05 3차 스타일 탭 — 흰 위 바(검색칸 알약 · [+ 🔔 내 사진] 알약) · 칩 줄 · 칩마다 따로 된 페이지(HorizontalPager).
 *   칩을 누르거나 좌우로 밀면 옆 칩으로 — 밑줄과 페이지 위치는 늘 같다. 칩마다 스크롤 자리를 기억한다(상세 다녀와도 그대로).
 *   검색칸을 누르면 위 바가 그 자리에서 검색 모드로 바뀌고 아래만 검색 첫 화면·결과로 바뀐다(휴대폰 뒤로 = [취소]).
 *   탭이 보이는 동안만 실시간 소켓을 잇는다(백그라운드·다른 화면이면 끊고, 돌아오면 다시 잇고 놓친 새 글을 맞춘다).
 */
@Composable
fun StyleFeedScreen(
    onOpenPost: (Long) -> Unit,
    onOpenUser: (Long) -> Unit,
    /** ★ 12-06 글쓰기 열기 — resume = 쓰던 글 이어 쓰기. 비회원이면 부르는 쪽이 로그인으로. */
    /** ★ 12-23 section = 보던 칩의 종류·게시판 값(글쓰기가 카테고리를 미리 고른다). */
    onWrite: (resume: Boolean, section: String?) -> Unit,
    onMyStyle: () -> Unit,
    onBell: () -> Unit,
    /** ★ 12-06 위 바 [카테고리] — 쇼핑 카테고리 · 브랜드. */
    onShop: () -> Unit = {},
    /** ★ 12-08 위 바 포인트 칩 → 혜택. */
    onBenefits: () -> Unit = {},
    /** ★ 12-08 [전체] 칩 이벤트 카드 → 이벤트 상세(웹 창 /events/style-open). */
    onGiftEvent: () -> Unit = {},
    /** ★ 12-09 [이벤트] 칩 카드 → 그 카드의 앱 안 주소(/events/...). */
    onEventCard: (String) -> Unit = {},
    /** ★ 12-06 로그인 상태 — 비회원이면 [+] 가 바로 [onWrite](로그인으로 간다). */
    canWrite: Boolean = true,
    /** ★ 12-09 바뀔 때마다 기본 칩으로(MainUiState.styleDefaultChipTick). 0 = 요청 없음. */
    defaultChipTick: Int = 0,
    /** ★ 12-09 바뀔 때마다 [+] 와 같은 올리기 시작(쓰던 글 묻기 → 바닥 시트). */
    uploadTick: Int = 0,
    viewModel: StyleFeedViewModel = koinViewModel(),
    search: StyleSearchViewModel = koinViewModel(),
    uploader: com.muyeon.app.ui.style.write.StyleUploader = org.koin.compose.koinInject(),
    files: com.muyeon.app.ui.style.write.StyleWriteFiles = org.koin.compose.koinInject(),
) {
    androidx.compose.runtime.LaunchedEffect(defaultChipTick) { viewModel.goDefaultChip(defaultChipTick) }
    val chips by viewModel.chips.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val pointChip by viewModel.pointChip.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val giftCard by viewModel.giftCard.collectAsStateWithLifecycle()
    val benefitsInfo by viewModel.benefitsInfo.collectAsStateWithLifecycle()
    val s by search.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current

    // 화면 중복 열기 막기 — 이미 다른 화면으로 넘어가는 중(이 화면이 RESUMED 가 아님)이면 무시한다.
    val guard: (() -> Unit) -> Unit = { go -> if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) go() }
    val openPost: (Long) -> Unit = { id -> guard { onOpenPost(id) } }
    val openUser: (Long) -> Unit = { id -> guard { onOpenUser(id) } }

    // 보임·숨김 → 소켓 잇기·끊기(앱 백그라운드·다른 탭·상세로 가면 ON_STOP)
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> { viewModel.onVisible(); search.reloadLocal() }
                Lifecycle.Event.ON_STOP -> viewModel.onHidden()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); viewModel.onHidden() }
    }
    // ★ 12-06 [+] → (쓰던 글이 있으면 이어 쓸지 묻고) → 아래 시트 "스타일 올리기" [사진] → 올리기 흐름.
    var uploadSheet by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var askResume by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val startWrite: () -> Unit = {
        if (!canWrite) onWrite(false, null)
        else scope.launch {
            val has = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { files.hasDraft() }
            if (has) askResume = true else uploadSheet = true
        }
    }
    androidx.compose.runtime.LaunchedEffect(uploadTick) { if (viewModel.takeUploadTick(uploadTick)) startWrite() }
    val upload by uploader.state.collectAsStateWithLifecycle()
    // ★ 12-18 스타일 글 포인트 — 서버가 준 금액 그대로 적립 팝업(적립 예정이면 날짜 안내).
    val styleReward by uploader.reward.collectAsStateWithLifecycle()
    styleReward?.let { r ->
        com.muyeon.app.ui.points.reward.PointRewardDialog(
            com.muyeon.app.ui.points.reward.PointReward(r.points, r.code, r.waitingUntil),
            androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.points_reward_style_post),
        ) { uploader.consumeReward() }
    }

    TabReselectEffect(MainTab.STYLE) { if (s.open) search.cancel() else viewModel.onTabReselect() }
    BackHandler(enabled = s.open) { search.cancel() }

    val bottom = tabBarBottomPadding() + 16.dp
    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        StyleTopBar(
            searchMode = s.open, query = s.input, header = header,
            onQuery = search::onInput, onSubmit = { search.submit() }, onOpenSearch = search::open, onCancel = search::cancel,
            onWrite = { guard(startWrite) }, onBell = { guard(onBell) }, onMe = { guard(onMyStyle) }, onShop = { guard(onShop) },
        )
        // ★ 12-06 올리는 중 띠(썸네일 · 사진 올리는 중 → 게시 중 → 완료 · 진행 막대 · ✕ · 실패면 [다시 시도])
        AnimatedVisibility(upload != null, enter = androidx.compose.animation.expandVertically(tween(200)), exit = androidx.compose.animation.shrinkVertically(tween(200))) {
            upload?.let { com.muyeon.app.ui.style.write.StyleUploadBanner(it, onRetry = uploader::retry, onDismiss = uploader::dismiss) }
        }
        Box(Modifier.weight(1f).fillMaxSize()) {
            // 피드는 검색 중에도 그대로 둔다(닫으면 떠나기 전 칩·스크롤 자리 그대로).
            StyleFeedPager(
                chips.items, pages, selected, viewModel, openPost, openUser, onWrite = { guard(startWrite) }, bottom = bottom,
                // ★ 12-08 포인트 칩은 칩 줄 오른쪽 끝(iOS 와 같게) — 검색 모드에서는 숨긴다.
                pointChip = pointChip.takeIf { !s.open }, onPointChip = { guard(onBenefits) },
                sort = sort, searchMode = s.open,
                gift = giftCard, benefitsInfo = benefitsInfo, onGift = { guard(onGiftEvent) },
                onEventCard = { path -> guard { onEventCard(path) } },
            )
            SearchLayer(s.open) {
                Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
                    val q = s.submitted
                    if (q == null) {
                        StyleSearchHome(
                            s, onQuery = { search.submit(it) }, onRemoveRecent = search::removeRecent, onClearRecent = search::clearRecent,
                            onClearViewed = search::clearViewed, onOpenPost = openPost, bottomPadding = bottom,
                        )
                    } else {
                        // 검색어마다 스크롤 자리를 따로(같은 검색어로 상세 다녀오면 그대로, 새 검색어면 맨 위)
                        key(q) {
                            StyleSearchResults(
                                s, rememberLazyStaggeredGridState(),
                                onRefresh = { search.refresh(pull = true) }, onRetry = { search.refresh(pull = false) },
                                onLoadMore = search::loadMore, onOpenPost = openPost, onAuthor = openUser, bottomPadding = bottom,
                            )
                        }
                    }
                }
            }
        }
    }
    if (uploadSheet) com.muyeon.app.ui.style.write.StyleUploadSheet(
        onPhoto = { uploadSheet = false; guard { onWrite(false, chips.items.firstOrNull { it.key == selected }?.category) } },
        onDismiss = { uploadSheet = false },
    )
    if (askResume) com.muyeon.app.ui.style.write.StyleResumeDialog(
        onResume = { askResume = false; guard { onWrite(true, null) } },
        onNew = { askResume = false; scope.launch { files.deleteDraft(); uploadSheet = true } },
        onCancel = { askResume = false },
    )
}

/** 검색 덮개 — 피드 위에 0.15초 교차 흐림으로 겹친다(Column 범위 밖 함수라 범위 없는 AnimatedVisibility 를 쓴다). */
@Composable
private fun SearchLayer(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = Modifier.fillMaxSize(), enter = fadeIn(tween(150)), exit = fadeOut(tween(150)), label = "styleSearch") {
        content()
    }
}

/** 칩 줄 + 칩 페이지 — 칩 표시와 페이지 위치를 늘 같게 맞춘다. */
@Composable
private fun StyleFeedPager(
    items: List<StyleChip>,
    pages: Map<String, StyleChipPage>,
    selected: String,
    viewModel: StyleFeedViewModel,
    openPost: (Long) -> Unit,
    openUser: (Long) -> Unit,
    onWrite: () -> Unit,
    bottom: androidx.compose.ui.unit.Dp,
    pointChip: com.muyeon.app.ui.benefits.BenefitsChip? = null,
    onPointChip: () -> Unit = {},
    sort: StyleSort = StyleSort.DEFAULT,
    searchMode: Boolean = false,
    gift: com.muyeon.app.ui.gift.GiftCardUiState? = null,
    benefitsInfo: com.muyeon.domain.model.points.BenefitsInfo? = null,
    onGift: () -> Unit = {},
    onEventCard: (String) -> Unit = {},
) {
    if (items.isEmpty()) return
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = items.indexOfFirst { it.key == selected }.coerceAtLeast(0)) { items.size }
    val latestItems by rememberUpdatedState(items)
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    val latestDragged by rememberUpdatedState(dragged)

    // 페이지 → 고른 칩(밀어서 바뀌면 사람이 고른 것)
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { i -> latestItems.getOrNull(i)?.let { viewModel.select(it.key, byUser = latestDragged) } }
    }
    // 칩 목록이 바뀌어 같은 칩의 자리가 달라졌으면 페이지를 그 자리로(애니메이션 없이)
    LaunchedEffect(items) {
        val i = items.indexOfFirst { it.key == viewModel.selected.value }
        if (i >= 0 && i != pager.currentPage) pager.scrollToPage(i)
    }
    // 뷰모델 명령(기본 칩·탭 다시 누르기) → 그 페이지로
    LaunchedEffect(pager) {
        viewModel.selectCommand.collect { k -> latestItems.indexOfFirst { it.key == k }.takeIf { it >= 0 }?.let { pager.animateScrollToPage(it) } }
    }

    Column(Modifier.fillMaxSize()) {
        val chipDots by viewModel.chipDots.collectAsStateWithLifecycle()
        StyleChipRow(
            chips = items,
            dots = chipDots,
            selected = items.getOrNull(pager.currentPage)?.key ?: selected,
            onSelect = { k ->
                val i = items.indexOfFirst { it.key == k }
                if (i >= 0) {
                    viewModel.select(k)
                    scope.launch { pager.animateScrollToPage(i) }
                }
            },
            trailing = pointChip?.let { chip ->
                { m ->
                    com.muyeon.app.ui.benefits.components.PointCapsule(
                        text = if (chip.claimable > 0) stringResource(R.string.benefits_chip_claim, com.muyeon.app.ui.points.PointsFormat.number(chip.claimable))
                        else stringResource(R.string.points_amount, com.muyeon.app.ui.points.PointsFormat.number(chip.balance)),
                        onClick = onPointChip,
                        modifier = m.testTag("style.bar.points"),
                    )
                }
            },
        )
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { latestItems.getOrNull(it)?.key ?: it }) { i ->
            val chip = items.getOrNull(i) ?: return@HorizontalPager
            // ★ 12-09 [이벤트] 칩 — 글 목록 대신 이벤트 카드(정렬 줄 없음)
            if (chip.isEvent) {
                StyleEventsPageHost(chip, viewModel, onEventCard, bottom)
                return@HorizontalPager
            }
            StyleChipPageHost(
                chip, pages[chip.key] ?: StyleChipPage(), viewModel, openPost, openUser, onWrite, bottom,
                sort = sort, showSortRow = StyleFeedRules.showsSortRow(chip, searchMode),
                gift = gift, benefitsInfo = benefitsInfo, onGift = onGift, onEventCard = onEventCard,
            )
        }
    }
}

/**
 * ★ 12-09 [이벤트] 칩 한 장 — 처음 보이면 카드 목록을 받고, 탭 다시 누르기면 맨 위로 + 다시 받기.
 *   카드 상태는 [StyleEventsViewModel](Koin) 하나가 든다.
 */
@Composable
private fun StyleEventsPageHost(
    chip: StyleChip,
    viewModel: StyleFeedViewModel,
    onOpen: (String) -> Unit,
    bottom: androidx.compose.ui.unit.Dp,
    events: com.muyeon.app.ui.style.feed.StyleEventsViewModel = koinViewModel(),
) {
    val state by events.state.collectAsStateWithLifecycle()
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(Unit) { events.ensureLoaded() }
    LaunchedEffect(chip.key) {
        viewModel.scrollTop.collect { k ->
            if (k == chip.key) { list.scrollToItem(0); events.refresh(); viewModel.scrollTopHandled(k) }
        }
    }
    com.muyeon.app.ui.style.feed.StyleEventsPageView(
        state = state,
        listState = list,
        onRefresh = { events.refresh(pull = true) },
        onRetry = { events.refresh() },
        onOpen = { onOpen(it.path) },
        bottomPadding = bottom,
    )
}

/** 칩 한 장 — 처음 보이면 첫 쪽(뼈대), 맨 위인지 알려 주기, 탭 다시 누르기 맨 위로, 새 글 알약. */
@Composable
private fun StyleChipPageHost(
    chip: StyleChip,
    page: StyleChipPage,
    viewModel: StyleFeedViewModel,
    openPost: (Long) -> Unit,
    openUser: (Long) -> Unit,
    onWrite: () -> Unit,
    bottom: androidx.compose.ui.unit.Dp,
    sort: StyleSort,
    showSortRow: Boolean,
    gift: com.muyeon.app.ui.gift.GiftCardUiState?,
    benefitsInfo: com.muyeon.domain.model.points.BenefitsInfo?,
    onGift: () -> Unit,
    onEventCard: (String) -> Unit,
    events: com.muyeon.app.ui.style.feed.StyleEventsViewModel = koinViewModel(),
) {
    val grid = rememberLazyStaggeredGridState()
    val scope = rememberCoroutineScope()
    // ★ 12-08 정렬이 바뀌면(이 칩 목록이 다른 정렬로 받아 둔 것) 다시 받는다.
    LaunchedEffect(chip.key, sort) { viewModel.ensureLoaded(chip.key) }
    // ★ 12-08 이 목록의 정렬이 바뀌면 맨 위로(처음 받을 때는 그대로 — 상세 다녀와도 자리 유지).
    var shownSort by remember(chip.key) { mutableStateOf(page.sort) }
    LaunchedEffect(page.sort) {
        if (page.sort != shownSort) {
            if (shownSort != null) grid.scrollToItem(0)
            shownSort = page.sort
        }
    }
    LaunchedEffect(grid, chip.key) { snapshotFlow { grid.firstVisibleItemIndex == 0 }.collect { viewModel.onAtTop(chip.key, it) } }
    LaunchedEffect(chip.key) {
        viewModel.scrollTop.collect { k -> if (k == chip.key) { grid.scrollToItem(0); viewModel.scrollTopHandled(k) } }
    }
    // ★ 12-08 [전체] 칩만 — 이벤트 카드(2번째 칸) · 첫 스타일 올리기 카드(4번째 칸) · 빈 화면 "첫 스타일 올리고 500P 받기".
    val isAll = chip.kind == StyleChipKind.LATEST
    val firstPostAmount = if (isAll) com.muyeon.app.ui.gift.GiftRules.firstPostAmount(page.firstPostReward, benefitsInfo) else null
    // ★ 12-09 [전체] 칩 — 글 사이 이벤트 카드(이벤트 칩과 같은 목록, 종료 빼고 최대 2장).
    val eventsState by events.state.collectAsStateWithLifecycle()
    if (isAll) LaunchedEffect(Unit) { events.ensureLoaded() }
    val eventCards = if (!isAll) emptyList() else {
        val all = (eventsState.ui as? com.muyeon.app.ui.style.feed.StyleEventsUiState.Content)?.items.orEmpty()
        remember(all, gift != null) { com.muyeon.app.ui.gift.GiftRules.feedEventCards(all, gift) }
    }
    val extras = if (isAll) StyleGridExtras(
        gift, firstPostAmount, onGift = onGift, onFirstPost = onWrite,
        eventCards = eventCards, onEventCard = { onEventCard(it.path) },
    ) else null
    val empty = when {
        chip.kind == StyleChipKind.CATEGORY ->
            StylePageEmptyText(stringResource(R.string.style_category_empty), button = stringResource(R.string.style_first_post), onButton = onWrite)
        firstPostAmount != null ->
            StylePageEmptyText(stringResource(R.string.first_post_empty, firstPostAmount.toInt()), button = stringResource(R.string.style_first_post), onButton = onWrite)
        else ->
            StylePageEmptyText(stringResource(R.string.style_list_empty), button = stringResource(R.string.style_first_post), onButton = onWrite)
    }
    Column(Modifier.fillMaxSize()) {
        if (showSortRow) StyleSortRow(selected = sort, onSelect = viewModel::selectSort)
        StyleChipPageView(
            page = page,
            gridState = grid,
            empty = empty,
            errorTitle = stringResource(R.string.common_list_failed),
            onRefresh = { viewModel.refresh(chip.key, pull = true) },
            onRetry = { viewModel.refresh(chip.key) },
            onLoadMore = { viewModel.loadMore(chip.key) },
            onOpen = openPost,
            onAuthor = openUser,
            bottomPadding = bottom,
            onShowPending = { scope.launch { grid.animateScrollToItem(0); viewModel.showPending(chip.key) } },
            modifier = Modifier.weight(1f),
            extras = extras,
        )
    }
}
