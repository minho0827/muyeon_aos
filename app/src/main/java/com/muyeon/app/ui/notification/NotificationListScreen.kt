package com.muyeon.app.ui.notification

import com.muyeon.app.ui.common.setEdgeContent

import com.muyeon.app.ui.common.muyeonCardBorder
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.ChatActivity
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.appliedPills
import com.muyeon.app.webview.ActiveRole
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.findActivity
import com.muyeon.app.result.launchScreen
import com.muyeon.app.ui.quote.QuoteHubActivity
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.NativeWebRoute
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView

/**
 * 알림 목록 — iOS `NotificationListView.swift` 이식.
 *  종류 칩 + 커서 페이징 + 탭 시 읽음 처리 후 딥링크 이동. 안읽음은 행 배경으로만 표시.
 *
 * ⚠️ 칩 목록(라벨·순서·무엇을 보여줄지)은 서버가 활동유형 기준으로 내려준다.
 *    앱에 표를 두지 말 것 — 알림 설정 화면·웹·iOS 와 즉시 어긋난다.
 * ⚠️ 칩은 목록을 좁힐 뿐이고 '전체'에는 모든 알림이 그대로 있다.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NotificationListScreen(
    api: NotificationApi,
    onClose: () -> Unit,
    onOpen: (AppNotification) -> Unit,
    /** ★ 2026-12-14 상세에서 뒤로 나와 다시 열림 — 보던 장·목록·스크롤 그대로. */
    restore: NotiListSnapshot? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // ★ 2026-12-14 칩마다 장 하나(좌우로 넘김) — 장마다 목록·스크롤 따로. 상태는 NotiListState 하나가 쥔다.
    val s = remember { NotiListState(api, scope, restore) }
    var filterSheet by remember { mutableStateOf(false) }
    val failedText = stringResource(R.string.noti_action_failed)
    val onChanged = { markNotificationsChanged(ctx) }
    val onFailed = { android.widget.Toast.makeText(ctx, failedText, android.widget.Toast.LENGTH_SHORT).show() }

    val tabs = s.tabs
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = tabs.indexOf(s.current).coerceAtLeast(0)) { tabs.size }
    // 장마다 스크롤 자리 — 장이 화면 밖으로 나가 지워졌다 다시 그려져도 그 자리.
    val lists = remember {
        mutableStateMapOf<String, androidx.compose.foundation.lazy.LazyListState>().apply {
            restore?.scroll?.forEach { (cat, pos) -> put(cat, androidx.compose.foundation.lazy.LazyListState(pos.first, pos.second)) }
        }
    }
    fun listStateOf(cat: String) = lists.getOrPut(cat) { androidx.compose.foundation.lazy.LazyListState() }

    // ★ 2026-12-14 아래로 굴리면 칩 줄이 접히고, 위로 굴리면 다시 편다(Gmail 검색줄과 같은 결).
    var chipsShown by remember { mutableStateOf(true) }
    val hideOnScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y < -8f) chipsShown = false else if (available.y > 8f) chipsShown = true
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    LaunchedEffect(Unit) { s.loadChips() }
    // 멈춘 장 = 지금 장. 바뀌면 고르기·실행취소를 끝내고 칩 줄을 편다.
    val tabsNow by rememberUpdatedState(tabs)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { i -> tabsNow.getOrNull(i)?.let { s.select(it); chipsShown = true } }
    }
    // 보던 칩이 사라져 '전체'로 돌아갔을 때(유형 전환 등) 장도 맞춘다.
    LaunchedEffect(s.current, tabs) {
        val i = tabs.indexOf(s.current)
        if (i >= 0 && i != pager.currentPage && !pager.isScrollInProgress) pager.scrollToPage(i)
    }
    // 실행취소 띠는 4초 뒤 스스로 내려간다(장·필터를 바꾸면 바로).
    LaunchedEffect(s.undo) { if (s.undo != null) { kotlinx.coroutines.delay(4000); s.undo = null } }
    // 고르는 중 뒤로(제스처·시스템) = 고르기 끝내기. 화면은 닫지 않는다.
    androidx.activity.compose.BackHandler(enabled = s.selecting) { s.selectedIds = emptySet() }
    // ★ 실시간 — 서버 알림이 오면 지금 장 첫 쪽만 다시 받아 새 것만 맨 위에(iOS onSocket 과 같다).
    //  맨 위를 보고 있을 때만 새 행이 보이게 맨 위로.
    LaunchedEffect(Unit) {
        com.muyeon.app.chat.socket.ChatEventBus.events.collect { e ->
            if (e !is com.muyeon.app.chat.socket.ChatEvent.ServerNotification) return@collect
            val st = listStateOf(s.current)
            val wasTop = st.firstVisibleItemIndex == 0 && st.firstVisibleItemScrollOffset < 24
            if (s.onServerNotification() && wasTop) st.animateScrollToItem(0)
        }
    }

    // 10-27 목록 화면 틀(ui/common/MuyeonListKit) — ✕ + 왼쪽 굵은 제목, 캡슐 탭, 회색 바탕 위 흰 카드.
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        // 고르는 중이면 위 줄이 [✕ N개 선택 · 전체 선택 · 읽음] 줄로 바뀐다(0.12초 겹쳐 바뀜 — Gmail 과 같은 자리).
        androidx.compose.animation.Crossfade(s.selecting, animationSpec = androidx.compose.animation.core.tween(120), label = "notiHeader") { sel ->
            if (sel) {
                val visibleIds = s.page(s.current).items.map { it.id }.toSet()
                NotiSelectionHeader(
                    count = s.selectedIds.size,
                    allSelected = visibleIds.isNotEmpty() && s.selectedIds.containsAll(visibleIds),
                    canRead = !s.acting && s.page(s.current).items.any { it.id in s.selectedIds && !it.isRead },
                    canDelete = !s.acting,
                    onClose = { s.selectedIds = emptySet() },
                    onToggleAll = { s.selectedIds = if (s.selectedIds.containsAll(visibleIds)) emptySet() else visibleIds },
                    onRead = { s.readSelected(onChanged, onFailed) },
                    onDelete = { s.deleteSelected(onChanged, onFailed) },
                )
            } else {
                com.muyeon.app.ui.common.MuyeonListHeader("알림", onClose = onClose) {
                    // 알림 설정으로 가는 톱니 — 시끄럽다고 느낀 자리에서 바로 연다.
                    com.muyeon.app.ui.common.MuyeonHeaderIcon(Icons.Outlined.Settings, "알림 설정") { NotificationSettingsActivity.start(ctx) }
                }
            }
        }

        // 종류 캡슐 탭(고름=검정, 넘기는 중에도 장을 따라간다) + 오른쪽 필터. '모두 읽음' 없음.
        androidx.compose.animation.AnimatedVisibility(
            visible = chipsShown || s.selecting,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)),
        ) {
            com.muyeon.app.ui.common.MuyeonPillTabs(
                listOf(com.muyeon.app.ui.common.MuyeonPillTab(NotiCategory.ALL, "전체")) + s.chips.map { com.muyeon.app.ui.common.MuyeonPillTab(it.key, it.label) },
                tabs.getOrElse(pager.currentPage) { NotiCategory.ALL },
                { cat -> val i = tabs.indexOf(cat); if (i >= 0) scope.launch { pager.animateScrollToPage(i) } },
                tagPrefix = "noti.tab",
                leadingPills = s.filter.appliedPills(notiStatusOptions) { s.applyFilter(it) },
            ) {
                com.muyeon.app.ui.common.ListFilterButton(s.filter.isActive, { filterSheet = true }, tag = "noti.filter")
            }
        }

        androidx.compose.foundation.pager.HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(hideOnScroll),
            beyondViewportPageCount = 1,
            key = { tabs.getOrElse(it) { it } },
            // 고르는 중에도 넘길 수 있다 — 장이 바뀌면 고르기가 끝난다(iOS 와 같다).
            //  넘기기를 막으면 가로 밀기가 행 누르기로 잡혀 고름이 하나 더 들어갔다(실기기 S20).
        ) { i ->
            val cat = tabs.getOrElse(i) { NotiCategory.ALL }
            NotiListPage(s, cat, listStateOf(cat)) { n ->
                // 고르는 중엔 누르기 = 고름 넣고 빼기(화면 이동 없음).
                if (s.selecting) {
                    s.selectedIds = if (n.id in s.selectedIds) s.selectedIds - n.id else s.selectedIds + n.id
                } else scope.launch {
                    if (!n.isRead) { s.markOneRead(n.id); onChanged() }
                    // 열면서 이 화면이 닫히는 이동(탭 위 상세)도 있다 — 돌아오면 이 자리로.
                    NotiListSnapshot.last = s.snapshot(lists.mapValues { it.value.firstVisibleItemIndex to it.value.firstVisibleItemScrollOffset })
                    onOpen(n)
                }
            }
        }
    }

    NotiUndoBar(
        visible = s.undo != null && !s.selecting,
        text = stringResource(if (s.undo?.deleted == true) R.string.noti_delete_done else R.string.noti_read_done, s.undo?.changedIds?.size ?: 0),
        onUndo = {
            // 맨 위를 보던 중이면 되살린 행이 보이게 맨 위로(목록은 보던 행을 붙잡고 있어 맨 위 행이 화면 위로 숨는다).
            val st = listStateOf(s.current)
            val wasTop = st.firstVisibleItemIndex == 0 && st.firstVisibleItemScrollOffset < 24
            s.undoRead(onChanged, onFailed)
            if (wasTop) scope.launch { st.animateScrollToItem(0) }
        },
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }

    if (filterSheet) {
        com.muyeon.app.ui.common.ListFilterSheet(
            s.filter, notiStatusOptions,
            onApply = { s.applyFilter(it); filterSheet = false },
            onDismiss = { filterSheet = false },
        )
    }
}

/**
 * 알림 한 줄.
 *
 *  안읽음은 **행 배경 한 가지**로만 말한다(점·뱃지·숫자를 같이 쓰지 않는다).
 *  ⚠️ 다만 제목의 굵기는 남긴다. 색만으로 상태를 말하면 색각 이상이 있는 사람과
 *     밝은 햇빛 아래에서는 아무 표시도 없는 것과 같다(WCAG 1.4.1).
 *  ⚠️ 배경은 4% 로는 흰 화면에서 거의 사라진다. 6% — "연하게" 를 지키면서 알아볼 수 있는 선.
 *  iOS `NotificationListView.row` 와 같은 규칙이다.
 */
@Composable
internal fun NotificationRow(
    n: AppNotification,
    isFresh: Boolean = false,
    onFreshShown: () -> Unit = {},
    selecting: Boolean = false,
    selected: Boolean = false,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val selectedAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (selected) 0.14f else 0f, androidx.compose.animation.core.tween(120), label = "notiSelected",
    )
    // ★ 2026-12-14 안 읽음 → 읽음: 바탕이 0.2초에 걸쳐 흐려진다(예전엔 한 번에 바뀌었다).
    val unreadAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (n.isRead) 0f else 0.07f, androidx.compose.animation.core.tween(200), label = "notiUnread",
    )
    // ★ 새 알림 — 진한 강조(0.18)에서 0.6초 머문 뒤 0.6초에 걸쳐 0 으로. 끝나면 목록에서 '새 것' 표시를 지운다.
    val freshAlpha = remember { androidx.compose.animation.core.Animatable(if (isFresh) 0.18f else 0f) }
    LaunchedEffect(isFresh) {
        if (!isFresh) return@LaunchedEffect
        freshAlpha.snapTo(0.18f)
        kotlinx.coroutines.delay(600)
        freshAlpha.animateTo(0f, androidx.compose.animation.core.tween(600))
        onFreshShown()
    }
    Row(
        // 10-27 흰 카드 한 장씩 — 안 읽음은 카드 바탕을 연한 주황으로(행 배경 한 가지 규칙 그대로).
        modifier.fillMaxWidth()
            .clip(com.muyeon.app.ui.common.MuyeonList.cardShape).muyeonCardBorder()
            .background(MuyeonColors.surface)
            .background(MuyeonColors.primary.copy(alpha = unreadAlpha + freshAlpha.value + selectedAlpha))
            // ★ 12-14 길게 누르기 = 고르기 시작(진동 한 번).
            .combinedClickable(onClick = onClick, onLongClick = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onLongClick()
            })
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 고르는 중엔 왼쪽에 고르기 동그라미가 펼쳐진다.
        androidx.compose.animation.AnimatedVisibility(
            selecting,
            enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
            exit = androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.tween(150)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)),
        ) { NotiSelectCheck(selected, Modifier.padding(top = 2.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                n.title,
                fontFamily = customFontFamily,
                fontWeight = if (n.isRead) FontWeight.Normal else FontWeight.SemiBold,
                fontSize = 16.sp, lineHeight = 21.sp, color = MuyeonColors.textHead,
            )
            n.body?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    it,
                    fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 19.sp,
                    color = MuyeonColors.textSub, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                n.relativeTime,
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 15.sp, color = MuyeonColors.textSub,
            )
        }
    }
}

/** 알림을 읽음 처리함 — 닫힐 때 웹 알림 배지·플로팅 배지가 다시 읽도록 NOTIFICATIONS 를 싣는다. */
private fun markNotificationsChanged(ctx: Context) {
    (ctx.findActivity() as? ResultActivity)?.addResultKeys(ResultKeys.NOTIFICATIONS)
}

/** 웹 `openNotifications` 브릿지 진입점. 결과: NOTIFICATIONS. */
class NotificationActivity : ResultActivity() {

    override val defaultResultKeys = setOf(ResultKeys.NOTIFICATIONS)

    companion object {
        fun intent(context: Context): Intent = Intent(context, NotificationActivity::class.java)

        fun start(context: Context) = context.launchScreen(intent(context))

        private const val EXTRA_RESTORE = "muyeon.noti.restore"

        /** ★ 2026-12-14 알림에서 연 탭 위 상세에서 뒤로 나옴 — 보던 자리 그대로 다시 연다. */
        fun reopen(context: Context) = context.launchScreen(intent(context).putExtra(EXTRA_RESTORE, true))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setEdgeContent {
            val api = remember {
                // 활동유형은 서버가 칩 구성을 정하는 기준이다(X-Active-Type).
                NotificationApi(TokenManager.getAccessToken(this), ActiveRole.current(this))
            }
            val restore = remember { if (intent.getBooleanExtra(EXTRA_RESTORE, false)) NotiListSnapshot.last else null }
            NotificationListScreen(api = api, onClose = { finish() }, onOpen = ::route, restore = restore)
        }
    }

    /**
     * 알림 탭 → 딥링크. data.type 으로 네이티브 화면을 먼저 시도하고,
     *  매핑이 없으면 linkUrl 을 웹 경로로 넘긴다(무반응 금지 규약).
     */
    private fun route(n: AppNotification) {
        val roomId = n.data["roomId"]?.toIntOrNull()
        val quoteId = n.data["quoteId"]?.toIntOrNull()
        when {
            n.data["type"] == "chat_message" && roomId != null -> ChatActivity.startRoom(this, roomId)
            // ★ 2026-11-16 대타 지원 알림 — 서버가 연 지원자와의 채팅방으로 바로(방이 없으면 아래 linkUrl).
            n.type == "SUB_APPLY" && roomId != null -> ChatActivity.startRoom(this, roomId)
            // ★ 2026-12-21 대타 평가 알림 — data.applicationId 로 앱 평가 화면(주소가 없어도).
            n.type in com.muyeon.app.ui.main.MainActivity.SUB_RATE_PUSH_TYPES && (n.data["applicationId"]?.toLongOrNull() ?: 0L) > 0L ->
                openLink("/sub-rating/${n.data["applicationId"]}")
            quoteId != null -> QuoteHubActivity.start(
                this, isPro = false, initialTab = 0, quoteId = quoteId,
                responseId = n.data["r"]?.toIntOrNull(),
            )
            // ★ 12-05 스타일 알림 — data.stylePostId(+ 댓글·답글·태그면 commentId) → 상세 + 댓글 시트(그 댓글로). 푸시 탭과 같은 주소(iOS 같음).
            (n.data["stylePostId"]?.toLongOrNull() ?: 0L) > 0L -> {
                val postId = n.data["stylePostId"]!!.toLong()
                val cid = n.data["commentId"]?.toLongOrNull()?.takeIf { n.type == "STYLE_COMMENT" || n.type == "STYLE_REPLY" || n.type == "STYLE_MENTION" }
                openLink("/style/post/$postId" + (cid?.let { "?commentId=$it" } ?: ""))
            }
            !n.linkUrl.isNullOrEmpty() -> openLink(n.linkUrl)
        }
    }

    /**
     * ★ 2026-12-14 알림 주소 열기 — 뒤로 가면 알림 목록으로 돌아오게(예전엔 모두 앱 루트로 넘기고 이 화면을 닫아 홈으로 갔다).
     *  - 따로 뜨는 앱 화면(견적·레슨 허브 등)·웹 창: 이 화면 위에 연다.
     *  - 탭 위 상세(공고·대타·지원 내역 등): 앱 루트가 연다 — 뒤로 나오면 루트가 알림을 보던 자리 그대로 다시 연다.
     *  - 탭 주소(/home 등)·로그인: 예전대로(탭으로 가며 닫힌다).
     */
    private fun openLink(url: String) {
        val base = com.muyeon.app.utils.Constants.getBaseUrl(this).trimEnd('/')
        val path = if (url.startsWith(base)) url.removePrefix(base).ifEmpty { "/" } else url
        if (!path.startsWith("/") || com.muyeon.app.ui.auth.LoginActivity.isLoginPath(path)) {
            NativeWebRoute.openWebAndFinish(this, url); return
        }
        when (val t = com.muyeon.app.navigation.NativeRoutes.resolve(path)) {
            is com.muyeon.app.navigation.NativeRoutes.Target.Tab -> NativeWebRoute.openWebAndFinish(this, path)
            is com.muyeon.app.navigation.NativeRoutes.Target.Route -> {
                com.muyeon.app.ui.main.MainActivity.openPath(this, path, returnToNotifications = true)
                finish()
            }
            is com.muyeon.app.navigation.NativeRoutes.Target.Action ->
                if (!com.muyeon.app.webview.NativeActionRouter.open(this, t.action, org.json.JSONObject(t.data))) {
                    com.muyeon.app.webview.WebViewActivity.startPath(this, path)
                }
            null -> com.muyeon.app.webview.WebViewActivity.startPath(this, path)
        }
    }
}

