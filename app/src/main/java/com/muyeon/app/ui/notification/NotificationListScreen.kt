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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationListScreen(
    api: NotificationApi,
    onClose: () -> Unit,
    onOpen: (AppNotification) -> Unit,
) {
    var items by remember { mutableStateOf<List<AppNotification>>(emptyList()) }
    var category by remember { mutableStateOf(NotiCategory.ALL) }
    // ★ 2026-11-06 목록 필터(기간·안 읽음) — 화면을 떠나면 버린다.
    var filter by remember { mutableStateOf(com.muyeon.app.ui.common.ListFilter()) }
    var filterSheet by remember { mutableStateOf(false) }
    var chips by remember { mutableStateOf<List<NotiCategory>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var reachedEnd by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // ★ 2026-12-14 방금 소켓으로 들어온 알림 — 잠깐 강조색이 남았다 흐려진다(행이 스스로 지운다).
    var freshIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    suspend fun reload() {
        loading = items.isEmpty()
        reachedEnd = false
        api.list(null, 20, category, filter).onSuccess { items = it; reachedEnd = it.size < 20 }
        loading = false
    }

    /** 칩 재조회. 실패하면 기존 칩을 유지한다 — 칩이 통째로 사라지는 쪽이 더 나쁘다. */
    suspend fun loadChips() {
        val fresh = api.categories()
        if (fresh.isEmpty()) return
        chips = fresh
        // 보던 칩이 사라졌으면(유형 전환 등) '전체'로 되돌린다 — 빈 목록에 갇히지 않게.
        if (category != NotiCategory.ALL && fresh.none { it.key == category }) {
            category = NotiCategory.ALL
        }
    }

    // 칩·필터가 바뀌면 커서를 버리고 처음부터.
    LaunchedEffect(category, filter) { reload() }
    LaunchedEffect(Unit) { loadChips() }
    // ★ 2026-12-14 길게 눌러 고르기 — 비어 있으면 고르는 중이 아니다.
    var selectedIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val selecting = selectedIds.isNotEmpty()
    var acting by remember { mutableStateOf(false) }
    // 처리 뒤 실행취소 — 이번에 실제로 읽음이 된 id · '안 읽음만' 필터라 목록에서 뺀 행(자리 그대로 되돌린다).
    var undo by remember { mutableStateOf<NotiReadUndo?>(null) }
    val failedText = stringResource(R.string.noti_action_failed)

    fun readSelected() {
        if (acting || selectedIds.isEmpty()) return
        val ids = selectedIds
        val before = items
        val unreadOnly = filter.status == NOTI_STATUS_UNREAD
        acting = true
        selectedIds = emptySet()
        // 먼저 화면에 반영(바탕이 흐려진다 · 안 읽음만 보는 중이면 행이 접히며 빠진다), 실패하면 되돌린다.
        val removed = if (unreadOnly) before.withIndex().filter { it.value.id in ids && !it.value.isRead }.map { it.index to it.value } else emptyList()
        items = before.mapNotNull { n ->
            when {
                n.id !in ids -> n
                unreadOnly && !n.isRead -> null
                else -> n.copy(isRead = true)
            }
        }
        scope.launch {
            api.markReadMany(ids).onSuccess { changed ->
                markNotificationsChanged(ctx)
                loadChips()
                if (changed.isNotEmpty()) undo = NotiReadUndo(changed, removed)
            }.onFailure {
                items = before
                android.widget.Toast.makeText(ctx, failedText, android.widget.Toast.LENGTH_SHORT).show()
            }
            acting = false
        }
    }

    fun undoRead(u: NotiReadUndo) {
        undo = null
        val changed = u.changedIds.toSet()
        var restored = items.map { if (it.id in changed) it.copy(isRead = false) else it }
        // 뺐던 행은 원래 자리로(앞에서부터 끼워 넣어야 뒤 자리가 맞는다).
        u.removed.sortedBy { it.first }.forEach { (i, n) ->
            if (restored.none { it.id == n.id }) restored = restored.toMutableList().apply { add(i.coerceAtMost(size), n.copy(isRead = false)) }
        }
        items = restored
        scope.launch {
            api.markUnreadMany(u.changedIds).onSuccess { markNotificationsChanged(ctx); loadChips() }
                .onFailure { android.widget.Toast.makeText(ctx, failedText, android.widget.Toast.LENGTH_SHORT).show() }
        }
    }

    // 실행취소 띠는 4초 뒤 스스로 내려간다(다른 걸 하면 바로 — 칩·필터 바꿈).
    LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(4000); undo = null } }
    LaunchedEffect(category, filter) { selectedIds = emptySet(); undo = null }
    // 고르는 중 뒤로(제스처·시스템) = 고르기 끝내기. 화면은 닫지 않는다.
    androidx.activity.compose.BackHandler(enabled = selecting) { selectedIds = emptySet() }
    // ★ 2026-12-14 실시간 — 서버 알림이 오면 첫 장만 다시 받아 새 것만 맨 위에 끼운다(iOS onSocket 과 같다).
    //  전체를 다시 받지 않는다 — 읽은 페이지·스크롤 자리를 지킨다. 맨 위를 보고 있을 때만 새 행이 보이게 맨 위로.
    LaunchedEffect(category, filter) {
        com.muyeon.app.chat.socket.ChatEventBus.events.collect { e ->
            if (e !is com.muyeon.app.chat.socket.ChatEvent.ServerNotification) return@collect
            val fresh = api.list(null, 20, category, filter).getOrNull() ?: return@collect
            val known = items.mapTo(HashSet()) { it.id }
            val newOnes = fresh.filterNot { it.id in known }
            if (newOnes.isEmpty()) return@collect
            val wasTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24
            items = newOnes + items
            freshIds = freshIds + newOnes.map { it.id }
            loadChips()
            if (wasTop) listState.animateScrollToItem(0)
        }
    }

    // 10-27 목록 화면 틀(ui/common/MuyeonListKit) — ✕ + 왼쪽 굵은 제목, 캡슐 탭, 회색 바탕 위 흰 카드.
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        // ★ 2026-12-14 고르는 중이면 위 줄이 [✕ N개 선택 · 전체 선택 · 읽음] 줄로 바뀐다(0.12초 겹쳐 바뀜 — Gmail 과 같은 자리).
        androidx.compose.animation.Crossfade(selecting, animationSpec = androidx.compose.animation.core.tween(120), label = "notiHeader") { sel ->
            if (sel) {
                val visibleIds = items.map { it.id }.toSet()
                NotiSelectionHeader(
                    count = selectedIds.size,
                    allSelected = visibleIds.isNotEmpty() && selectedIds.containsAll(visibleIds),
                    canRead = !acting && items.any { it.id in selectedIds && !it.isRead },
                    onClose = { selectedIds = emptySet() },
                    onToggleAll = { selectedIds = if (selectedIds.containsAll(visibleIds)) emptySet() else visibleIds },
                    onRead = ::readSelected,
                )
            } else {
                com.muyeon.app.ui.common.MuyeonListHeader("알림", onClose = onClose) {
                    // 알림 설정으로 가는 톱니(iOS·PaceERA 와 같은 자리) — 알림이 시끄럽다고 느낀
                    //  사람이 설정을 찾으려고 MY 까지 돌아가지 않게, 느낀 자리에서 바로 연다.
                    com.muyeon.app.ui.common.MuyeonHeaderIcon(Icons.Outlined.Settings, "알림 설정") { NotificationSettingsActivity.start(ctx) }
                }
            }
        }

        // 종류 캡슐 탭(고름=검정) + 오른쪽 필터. ★ 2026-11-08 '모두 읽음' 버튼 제거(사용자 요청).
        com.muyeon.app.ui.common.MuyeonPillTabs(
            listOf(com.muyeon.app.ui.common.MuyeonPillTab(NotiCategory.ALL, "전체")) + chips.map { com.muyeon.app.ui.common.MuyeonPillTab(it.key, it.label) },
            category, { category = it }, tagPrefix = "noti.tab",
            leadingPills = filter.appliedPills(notiStatusOptions) { filter = it },
        ) {
            com.muyeon.app.ui.common.ListFilterButton(filter.isActive, { filterSheet = true }, tag = "noti.filter")
        }

        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                CircularProgressIndicator(color = MuyeonColors.primary)
            }
            items.isEmpty() && filter.isActive -> Box(Modifier.weight(1f).fillMaxWidth()) {
                com.muyeon.app.ui.common.ListFilterEmpty({ filter = com.muyeon.app.ui.common.ListFilter() })
            }
            items.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) {
                EmptyView(
                    when {
                        category != NotiCategory.ALL ->
                            stringResource(R.string.notification_list_empty_category, chips.firstOrNull { it.key == category }?.label ?: stringResource(R.string.notification_list_empty_kind))
                        else -> stringResource(R.string.notification_list_empty)
                    },
                    content = stringResource(R.string.notification_list_empty_desc),
                )
            }
            else -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; reload(); refreshing = false } },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(items, key = { _, n -> n.id }) { idx, n ->
                        // ★ 12-14 들어오고·빠지고·자리 바뀜이 움직임으로 보이게(새 알림 = 위에서 밀려 내려옴).
                        NotificationRow(
                            n, isFresh = n.id in freshIds, onFreshShown = { freshIds = freshIds - n.id },
                            selecting = selecting, selected = n.id in selectedIds,
                            onLongClick = { if (!acting) selectedIds = selectedIds + n.id },
                            modifier = Modifier.animateItem(
                                fadeInSpec = androidx.compose.animation.core.tween(220),
                                placementSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                fadeOutSpec = androidx.compose.animation.core.tween(180),
                            ),
                        ) {
                            // 고르는 중엔 누르기 = 고름 넣고 빼기(화면 이동 없음).
                            if (selecting) { selectedIds = if (n.id in selectedIds) selectedIds - n.id else selectedIds + n.id; return@NotificationRow }
                            scope.launch {
                                if (!n.isRead) {
                                    api.markRead(n.id)
                                    // 한 건만 읽어도 웹 배지 숫자가 바뀐다 — 모두 읽음과 같은 결과 키.
                                    markNotificationsChanged(ctx)
                                    items = items.map { if (it.id == n.id) it.copy(isRead = true) else it }
                                    // 어느 칩의 숫자가 줄어야 하는지는 서버만 안다(type→카테고리 매핑이 서버에 있다).
                                    loadChips()
                                }
                                onOpen(n)
                            }
                        }

                        // 마지막 항목 도달 → 다음 페이지(커서 = 마지막 id)
                        if (idx == items.lastIndex && !reachedEnd && !loadingMore) {
                            LaunchedEffect(n.id) {
                                loadingMore = true
                                api.list(n.id, 20, category, filter).onSuccess { more ->
                                    items = items + more.filterNot { m -> items.any { it.id == m.id } }
                                    reachedEnd = more.size < 20
                                }
                                loadingMore = false
                            }
                        }
                    }
                }
            }
        }
    }

    NotiUndoBar(
        visible = undo != null && !selecting,
        text = stringResource(R.string.noti_read_done, undo?.changedIds?.size ?: 0),
        onUndo = { undo?.let(::undoRead) },
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }

    if (filterSheet) {
        com.muyeon.app.ui.common.ListFilterSheet(
            filter, notiStatusOptions,
            onApply = { filter = it; filterSheet = false },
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
private fun NotificationRow(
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
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setEdgeContent {
            val api = remember {
                // 활동유형은 서버가 칩 구성을 정하는 기준이다(X-Active-Type).
                NotificationApi(TokenManager.getAccessToken(this), ActiveRole.current(this))
            }
            NotificationListScreen(api = api, onClose = { finish() }, onOpen = ::route)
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
            quoteId != null -> QuoteHubActivity.start(
                this, isPro = false, initialTab = 0, quoteId = quoteId,
                responseId = n.data["r"]?.toIntOrNull(),
            )
            // ★ 12-05 스타일 알림 — data.stylePostId(+ 댓글·답글·태그면 commentId) → 상세 + 댓글 시트(그 댓글로). 푸시 탭과 같은 주소(iOS 같음).
            (n.data["stylePostId"]?.toLongOrNull() ?: 0L) > 0L -> {
                val postId = n.data["stylePostId"]!!.toLong()
                val cid = n.data["commentId"]?.toLongOrNull()?.takeIf { n.type == "STYLE_COMMENT" || n.type == "STYLE_REPLY" || n.type == "STYLE_MENTION" }
                NativeWebRoute.openWebAndFinish(this, "/style/post/$postId" + (cid?.let { "?commentId=$it" } ?: ""))
            }
            !n.linkUrl.isNullOrEmpty() -> NativeWebRoute.openWebAndFinish(this, n.linkUrl)
        }
    }
}

/** ★ 2026-12-14 읽음 실행취소 재료 — 이번에 읽음이 된 id · 목록에서 뺀 행(원래 자리, 행). */
private data class NotiReadUndo(val changedIds: List<Int>, val removed: List<Pair<Int, AppNotification>>)
