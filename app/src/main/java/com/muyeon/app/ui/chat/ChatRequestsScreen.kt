package com.muyeon.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.shopdm.ChatRequestPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 요청함 화면 상태 4가지 — 받는 중(뼈대) · 있음 · 없음 · 오류. */
sealed interface ChatRequestsUi {
    data object Loading : ChatRequestsUi
    data class Content(
        val items: List<ChatRoomSummary>,
        val nextCursor: String?,
        val loadingMore: Boolean = false,
        val moreFailed: Boolean = false,
    ) : ChatRequestsUi
    data object Empty : ChatRequestsUi
    data object Error : ChatRequestsUi
}

data class ChatRequestsState(val ui: ChatRequestsUi = ChatRequestsUi.Loading, val refreshing: Boolean = false)

/** 상태 바꾸기 규칙 — 순수 함수(단위 시험 ChatRequestsModelTest). */
object ChatRequestsRules {
    /** 첫 쪽 결과. 실패: 이미 내용이 있으면 그대로 · 없으면 오류. */
    fun first(prev: ChatRequestsUi, r: Result<ChatRequestPage>): ChatRequestsUi = r.fold(
        onSuccess = { p -> if (p.items.isEmpty()) ChatRequestsUi.Empty else ChatRequestsUi.Content(p.items.distinctBy { it.roomId }, p.nextCursor) },
        onFailure = { if (prev is ChatRequestsUi.Content) prev else ChatRequestsUi.Error },
    )

    /** 다음 쪽 결과 — 이어 붙이고(같은 방은 한 번만), 실패면 [다시 시도] 줄. */
    fun more(prev: ChatRequestsUi.Content, r: Result<ChatRequestPage>): ChatRequestsUi.Content = r.fold(
        onSuccess = { p ->
            // 같은 커서가 다시 오면 끝으로 본다(무한 반복 막기).
            val next = p.nextCursor?.takeIf { it != prev.nextCursor }
            prev.copy(items = (prev.items + p.items).distinctBy { it.roomId }, nextCursor = next, loadingMore = false, moreFailed = false)
        },
        onFailure = { prev.copy(loadingMore = false, moreFailed = true) },
    )

    /** 수락·삭제·차단한 방은 목록에서 바로 뺀다. */
    fun remove(prev: ChatRequestsUi, roomId: Int): ChatRequestsUi = when (prev) {
        is ChatRequestsUi.Content -> prev.items.filter { it.roomId != roomId }.let { if (it.isEmpty() && prev.nextCursor == null) ChatRequestsUi.Empty else prev.copy(items = it) }
        else -> prev
    }
}

/**
 * ★ 2026-12-05 메시지 요청함 — GET /chat/requests?cursor=. 첫 쪽 · 당겨 새로고침 · 다음 쪽.
 *   늦게 온 이전 응답은 [generation] 으로 버린다.
 */
class ChatRequestsModel(private val fetch: suspend (String?) -> Result<ChatRequestPage>, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(ChatRequestsState())
    val state: StateFlow<ChatRequestsState> = _state.asStateFlow()
    private var generation = 0

    fun load(pull: Boolean = false): Job {
        val gen = ++generation
        _state.update { s -> s.copy(ui = if (s.ui is ChatRequestsUi.Content || s.ui is ChatRequestsUi.Empty) s.ui else ChatRequestsUi.Loading, refreshing = pull) }
        return scope.launch {
            val r = fetch(null)
            if (gen != generation) return@launch
            _state.update { s -> s.copy(ui = ChatRequestsRules.first(s.ui, r), refreshing = false) }
        }
    }

    fun loadMore(): Job? {
        val c = _state.value.ui as? ChatRequestsUi.Content ?: return null
        val cursor = c.nextCursor ?: return null
        if (c.loadingMore) return null
        val gen = generation
        _state.update { it.copy(ui = c.copy(loadingMore = true, moreFailed = false)) }
        return scope.launch {
            val r = fetch(cursor)
            if (gen != generation) return@launch
            _state.update { s -> (s.ui as? ChatRequestsUi.Content)?.let { s.copy(ui = ChatRequestsRules.more(it, r)) } ?: s }
        }
    }

    fun remove(roomId: Int) = _state.update { it.copy(ui = ChatRequestsRules.remove(it.ui, roomId)) }
}

/** 대화 목록 맨 위 "메시지 요청 N" 줄 — 누르면 요청함. 0 이면 그리지 않는다. */
@Composable
fun ChatRequestsRow(count: Int, onClick: () -> Unit) {
    if (count <= 0) return
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).testTag("chat.requestsRow"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(MuyeonColors.groupedBg), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.MarkEmailUnread, null, tint = MuyeonColors.textHead, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.shopdm_requests_row), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f))
            Text(
                count.toString(), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MuyeonColors.primary).padding(horizontal = 7.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MuyeonColors.chevron)
        }
        HorizontalDivider(color = MuyeonColors.border)
    }
}

/** 요청함 화면 — 4상태 · 당겨 새로고침 · 끝에 닿으면 다음 쪽. 방을 누르면 그 방(요청 받은 방은 [수락]·[삭제]·[차단]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRequestsScreen(model: ChatRequestsModel, onBack: () -> Unit, onOpenRoom: (Int, String) -> Unit) {
    val s by model.state.collectAsState()
    Column(Modifier.fillMaxSize().background(MuyeonColors.surface).testTag("chatRequestsScreen")) {
        com.muyeon.app.ui.common.MuyeonListHeader(stringResource(R.string.shopdm_requests_title), onBack = onBack)
        PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = { model.load(pull = true) }, modifier = Modifier.fillMaxSize()) {
            when (val ui = s.ui) {
                ChatRequestsUi.Loading -> ChatListSkeleton()
                ChatRequestsUi.Error -> LoadFailed { model.load() }
                ChatRequestsUi.Empty -> LazyColumn(Modifier.fillMaxSize()) {
                    item { EmptyView(stringResource(R.string.shopdm_requests_empty), content = stringResource(R.string.shopdm_requests_empty_desc)) }
                }
                is ChatRequestsUi.Content -> {
                    val list = rememberLazyListState()
                    val nearEnd by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 3 } }
                    LaunchedEffect(list) { snapshotFlow { nearEnd }.collect { if (it) model.loadMore() } }
                    LazyColumn(Modifier.fillMaxSize(), state = list) {
                        items(ui.items, key = { it.roomId }) { room ->
                            ChatRoomRow(room) { onOpenRoom(room.roomId, room.displayTitle) }
                            HorizontalDivider(Modifier.padding(start = 76.dp), color = MuyeonColors.border)
                        }
                        if (ui.nextCursor != null || ui.moreFailed) item(key = "more") {
                            Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                                if (ui.loadingMore) CircularProgressIndicator(Modifier.size(20.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
                                else TextButton(onClick = { model.loadMore() }) {
                                    Text(stringResource(if (ui.moreFailed) R.string.shopdm_requests_more_failed else R.string.shopdm_requests_more), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
