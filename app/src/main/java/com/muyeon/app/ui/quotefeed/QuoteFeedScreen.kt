package com.muyeon.app.ui.quotefeed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.muyeon.app.ui.reqlist.components.ReqDetailSheet
import com.muyeon.app.ui.reqlist.components.ReqGeneralAction
import com.muyeon.app.ui.reqlist.components.ReqOverlay
import com.muyeon.app.ui.reqlist.components.ReqViewer
import com.muyeon.app.ui.reqlist.components.reqViewerOf
import com.muyeon.domain.model.reqlist.ReqViewMode
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.quotefeed.components.QuoteFeedReqCard
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions

/**
 * 홈 '레슨을 찾는 회원들' 전체보기 — 레슨 전체보기(LessonListScreen)와 같은 틀(주황 위 바 · 장르 칩 · 그리드/목록 전환).
 *   위 안내(웹 AvailableQuotes GuideBanner) · 2열 카드(홈 카드 그대로) 또는 한 줄 목록. 누르면 견적 응답 화면(/availableQuotes/:id).
 *
 * @param openId 홈 카드에서 온 요청 — 상세 시트를 바로 연다
 * @param onOpenPath 웹 주소로 열기(앱 화면이 있으면 앱 — NativeRoutes)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteFeedScreen(
    viewModel: QuoteFeedViewModel,
    onBack: () -> Unit,
    onOpenPath: (String) -> Unit,
    openId: Long? = null,
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    CursorLoadMoreEffect(grid, canLoad = s.hasMore && s.moreError == null && !s.isLoadingMore, onLoadMore = viewModel::loadMore)
    val all = stringResource(R.string.common_all)
    val chips = viewModel.categoryOptions.map { id -> ChipOption(id, if (id == QuoteFeedViewModel.ALL) all else QuoteFeedLabels.genre(id) ?: id) }
    // ★ 2026-12-19 카드를 누르면 요청서 상세 시트(일반 회원 · 비회원 · 내 요청 버튼). 새 카드 칸이 없으면(예전 서버) 예전 화면.
    var sheetId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(openId) { openId?.let(viewModel::takeHanded)?.let { sheetId = it } }
    val loggedIn = !com.muyeon.app.utils.TokenManager.getAccessToken(context).isNullOrEmpty()
    val open: (com.muyeon.domain.model.quotefeed.QuoteFeedItem) -> Unit = { q ->
        val viewer = reqViewerOf(q.isMine, loggedIn, s.canBrowseAll)
        if (q.card != null && viewer != ReqViewer.TEACHER) sheetId = q.id else onOpenPath(QuoteFeedLabels.path(q, viewModel.sent(q)))
    }
    // [신규] 기준 시각 — 목록이 바뀔 때만 다시 잰다.
    val now = androidx.compose.runtime.remember(s.items) { System.currentTimeMillis() }
    // 떠 있는 [레슨 / 요청] — 홈과 같은 버튼 · 내리면 숨김.
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val floatState = com.muyeon.app.ui.components.rememberLessonRequestFloatState {
        if (grid.firstVisibleItemIndex == 0) grid.firstVisibleItemScrollOffset / density else Float.MAX_VALUE
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        MainTopBar(title = stringResource(R.string.quote_feed_title), onBack = onBack)
        PullToRefreshBox(s.isRefreshing, onRefresh = { viewModel.refresh(pull = true) }, modifier = Modifier.fillMaxSize().nestedScroll(floatState.connection)) {
            LazyVerticalGrid(
                GridCells.Fixed(if (s.view == ReqViewMode.GRID) 2 else 1), Modifier.fillMaxSize(), grid,
                contentPadding = PaddingValues(bottom = Dimensions.spacing3XL + 72.dp),
            ) {
                // ★ 11-09 안내 문구(강사용·일반 회원 '10건까지')는 모두 뺐다(사용자 결정).
                item(key = "chips", span = { GridItemSpan(maxLineSpan) }) {
                    ChipRow(chips, s.categoryId, viewModel::selectCategory, Modifier.padding(top = Dimensions.spacingM))
                }
                item(key = "toggle", span = { GridItemSpan(maxLineSpan) }) {
                    // ★ 12-19 보기 셋 — 강사 목록과 같은 아이콘(그리드 · 줄 · 큰 카드), 기기에 기억.
                    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM), horizontalArrangement = Arrangement.End) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                Triple(ReqViewMode.GRID, R.drawable.ic_web_square, R.string.reqlist_view_grid),
                                Triple(ReqViewMode.COMPACT, R.drawable.ic_web_menu, R.string.reqlist_view_list),
                                Triple(ReqViewMode.LARGE, R.drawable.ic_req_view_card, R.string.reqlist_view_card),
                            ).forEach { (mode, icon, cd) ->
                                com.muyeon.app.ui.components.ViewModeButton(
                                    icon, stringResource(cd), mode == s.view, Modifier.testTag("quoteFeed.view.${mode.key}"),
                                    iconSize = if (mode == ReqViewMode.LARGE) 16.dp else 32.dp,
                                ) { viewModel.setView(mode) }
                            }
                        }
                    }
                }
                when {
                    s.items.isEmpty() && s.isInitialLoading -> Unit
                    s.items.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyView(
                            when {
                                s.errorMessage != null -> stringResource(R.string.common_list_failed)
                                s.categoryId == QuoteFeedViewModel.ALL -> stringResource(R.string.quote_feed_list_empty)
                                else -> stringResource(R.string.quote_feed_list_genre_empty, QuoteFeedLabels.genre(s.categoryId) ?: s.categoryId)
                            },
                            buttonText = s.errorMessage?.let { stringResource(R.string.common_retry) },
                            onButton = { viewModel.refresh() },
                        )
                    }
                    s.view == ReqViewMode.GRID -> itemsIndexed(s.items, key = { _, q -> q.id }) { i, q ->
                        // 2열 — 바깥 20 · 가운데 10(레슨 전체보기와 같은 간격).
                        val left = i % 2 == 0
                        QuoteFeedReqCard(
                            q, viewModel.sent(q), s.canBrowseAll, now, onOpen = { open(q) },
                            modifier = Modifier.animateItem().padding(start = if (left) 20.dp else 5.dp, end = if (left) 5.dp else 20.dp, bottom = 22.dp),
                        )
                    }
                    s.view == ReqViewMode.COMPACT -> itemsIndexed(s.items, key = { _, q -> q.id }) { _, q ->
                        QuoteFeedReqCard(
                            q, viewModel.sent(q), s.canBrowseAll, now, onOpen = { open(q) }, compact = true,
                            modifier = Modifier.animateItem().padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                        )
                    }
                    else -> itemsIndexed(s.items, key = { _, q -> q.id }) { _, q ->
                        QuoteFeedReqCard(
                            q, viewModel.sent(q), s.canBrowseAll, now, onOpen = { open(q) }, big = true,
                            modifier = Modifier.animateItem().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                        )
                    }
                }
                item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                    CursorListFooter(s.isLoadingMore, s.moreError, s.moreError != null, viewModel::loadMore)
                }
                item(key = "end", span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.padding(bottom = Dimensions.spacingL)) }
            }
        }
    }
        // ★ 12-19 사용자: 강사가 요청을 보는 목록이라 [레슨 요청] 떠 있는 카드 없음.

    // 요청서 상세 시트 — 일반 회원 · 비회원 · 내 요청.
    val sheetItem = s.items.firstOrNull { it.id == sheetId } ?: s.handed?.takeIf { it.id == sheetId }
    var shown by remember { mutableStateOf<com.muyeon.domain.model.quotefeed.QuoteFeedItem?>(null) }
    if (sheetItem != null) shown = sheetItem
    var confirmClose by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val gate = com.muyeon.app.ui.common.rememberTypeGate()
    val closedToast = stringResource(R.string.req_general_closed_toast)
    ReqOverlay(sheetItem != null, onDismiss = { sheetId = null }, dim = .45f, durationMs = 320) {
        val q = shown ?: return@ReqOverlay
        val card = q.card ?: return@ReqOverlay
        ReqDetailSheet(
            item = card, now = now, balance = null, cost = 0, busy = busy,
            onClose = { sheetId = null }, onAction = {},
            viewer = reqViewerOf(q.isMine, loggedIn, s.canBrowseAll),
            onGeneral = { a ->
                when (a) {
                    ReqGeneralAction.LOGIN -> { sheetId = null; com.muyeon.app.ui.auth.LoginActivity.start(context, null) }
                    ReqGeneralAction.REQUEST_TOO -> {
                        sheetId = null
                        com.muyeon.app.ui.quote.QuoteWizardActivity.start(context, card.categoryId, null, region = card.region)
                    }
                    ReqGeneralAction.SWITCH_TEACHER -> gate.require(com.muyeon.domain.model.member.TypeFeature.LESSON_PROVIDE) {
                        // 전환 뒤 강사 목록 + 이 요청 상세 시트로([견적 보내기]).
                        // 새 목록 첫 쪽에 없는 요청이어도 바로 열리게 카드를 넘긴다(iOS ReqListHandoff 와 같다).
                        sheetId = null
                        com.muyeon.app.ui.reqlist.ReqListOpen.put(card)
                        onOpenPath("/quoteFeed?open=${q.id}")
                    }
                    ReqGeneralAction.CLOSE_REQUEST -> confirmClose = true
                    ReqGeneralAction.VIEW_RECEIVED -> { sheetId = null; onOpenPath("/myQuotes/${q.id}") }
                }
            },
        )
    }
    // ★ 2026-12-25 이 창이 빠져 있어 [강사로 전환하기]를 눌러도 아무 일이 없었다(TypeGateHostTest 가 지킨다).
    com.muyeon.app.ui.common.TypeGateHost(gate)
    if (confirmClose) {
        val q = shown
        com.muyeon.app.ui.common.MuyeonDialog(
            title = stringResource(R.string.req_general_close_title),
            message = stringResource(R.string.req_general_close_msg),
            actions = listOf(
                com.muyeon.app.ui.common.MuyeonDialogAction(stringResource(R.string.req_general_close_ok)) {
                    val id = q?.id ?: return@MuyeonDialogAction
                    busy = true
                    scope.launch {
                        com.muyeon.app.ui.quote.QuoteApi(com.muyeon.app.utils.TokenManager.getAccessToken(context)).closeQuote(id.toInt())
                            .onSuccess {
                                sheetId = null; viewModel.onClosed(id)
                                android.widget.Toast.makeText(context, closedToast, android.widget.Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { android.widget.Toast.makeText(context, it.message ?: "", android.widget.Toast.LENGTH_SHORT).show() }
                        busy = false
                    }
                },
                com.muyeon.app.ui.common.MuyeonDialogAction(stringResource(R.string.common_cancel_1219), com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL),
            ),
            onDismiss = { confirmClose = false },
        )
    }
    }
}
