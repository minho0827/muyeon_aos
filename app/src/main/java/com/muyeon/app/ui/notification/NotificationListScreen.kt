package com.muyeon.app.ui.notification

import com.muyeon.app.ui.common.setEdgeContent

import com.muyeon.app.ui.common.muyeonCardBorder
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

    // 10-27 목록 화면 틀(ui/common/MuyeonListKit) — ✕ + 왼쪽 굵은 제목, 캡슐 탭, 회색 바탕 위 흰 카드.
    Column(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        com.muyeon.app.ui.common.MuyeonListHeader("알림", onClose = onClose) {
            // 알림 설정으로 가는 톱니(iOS·PaceERA 와 같은 자리) — 알림이 시끄럽다고 느낀
            //  사람이 설정을 찾으려고 MY 까지 돌아가지 않게, 느낀 자리에서 바로 연다.
            com.muyeon.app.ui.common.MuyeonHeaderIcon(Icons.Outlined.Settings, "알림 설정") { NotificationSettingsActivity.start(ctx) }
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
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(items, key = { _, n -> n.id }) { idx, n ->
                        NotificationRow(n) {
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
private fun NotificationRow(n: AppNotification, onClick: () -> Unit) {
    Row(
        // 10-27 흰 카드 한 장씩 — 안 읽음은 카드 바탕을 연한 주황으로(행 배경 한 가지 규칙 그대로).
        Modifier.fillMaxWidth()
            .clip(com.muyeon.app.ui.common.MuyeonList.cardShape).muyeonCardBorder()
            .background(MuyeonColors.surface)
            .background(MuyeonColors.primary.copy(alpha = if (n.isRead) 0f else 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
