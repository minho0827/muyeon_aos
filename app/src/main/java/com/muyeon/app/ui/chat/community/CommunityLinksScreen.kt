package com.muyeon.app.ui.chat.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * ★ 2026-12-05 링크 모아보기(PACERA ChatRoomLinksView) — 최근 것부터 30개씩 · 당겨서 새로고침.
 *  줄 = 링크 아이콘 + 주소(두 줄) + 보낸 사람(방 안 이름)·날짜. 누르면 앱 안 링크 처리(무용연 주소) 또는 브라우저.
 */
class CommunityLinksViewModel(val roomId: Int, private val api: CommunityChatApi) : CommunityPagedViewModel<CommunityLinkItem, Int>() {
    override suspend fun fetch(cursor: Int?): Triple<List<CommunityLinkItem>, Int?, Boolean> {
        val page = api.links(roomId, cursor)
        return Triple(page.items, page.nextBeforeSeq ?: page.items.mapNotNull { it.seq }.minOrNull(), page.hasMore)
    }

    override fun keyOf(item: CommunityLinkItem): Any = "${item.messageId}|${item.url}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityLinksScreen(vm: CommunityLinksViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.start() }
    val context = LocalContext.current
    val guard = remember { CommunityTapGuard() }
    CommunitySubScreen(stringResource(R.string.community_drawer_links), onBack, "community.links") {
        CommunityListStateHost(vm.state, stringResource(R.string.community_links_empty), vm::retry) { links ->
            PullToRefreshBox(vm.refreshing, onRefresh = { vm.refresh(pull = true) }, modifier = Modifier.fillMaxSize()) {
                val list = rememberLazyListState()
                LaunchedEffect(list) {
                    snapshotFlow {
                        val info = list.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("community.links.list"), state = list) {
                    itemsIndexed(links, key = { _, l -> "${l.messageId}|${l.url}" }) { i, l ->
                        CommunityLinkRow(l) { if (guard.pass()) openCommunityLink(context, l.url) }
                        if (i < links.lastIndex) HorizontalDivider(color = MuyeonList.ink200, modifier = Modifier.padding(start = 70.dp))
                    }
                    if (vm.loadingMore || vm.pageFailed) item(key = "footer") { CommunityPageFooter(vm.loadingMore, vm::loadMore) }
                }
            }
        }
    }
}

@Composable
private fun CommunityLinkRow(item: CommunityLinkItem, onClick: () -> Unit) {
    val unknown = stringResource(R.string.community_unknown_member)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(MuyeonColors.groupedBg), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_chat_link), null, tint = MuyeonColors.info, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                item.url, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MuyeonColors.textHead,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(item.sender?.name?.ifBlank { null } ?: unknown, communityDay(item.createdAt).ifBlank { null }).joinToString(" · "),
                fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1,
            )
        }
    }
}

/** 링크 열기 — 무용연 주소는 앱 안 링크 처리(1:1 채팅과 같다), 그 밖은 브라우저. */
fun openCommunityLink(context: android.content.Context, url: String) {
    val target = if (url.startsWith("www.", ignoreCase = true)) "https://$url" else url
    if (com.muyeon.app.ui.chat.isMuyeonLink(target)) {
        CommunityRoomLink.roomIdOf(runCatching { java.net.URI(target).path }.getOrNull())?.let { rid ->
            com.muyeon.app.ui.chat.ChatActivity.startCommunity(context, rid)
            return
        }
    }
    runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(target)))
    }
}

/** "2026.12.04" — 서랍 맨 아래·링크 줄. */
fun communityDay(iso: String?): String {
    val t = com.muyeon.app.ui.quote.QuoteUi.parseDate(iso) ?: return ""
    return java.text.SimpleDateFormat("yyyy.MM.dd", java.util.Locale.getDefault()).format(java.util.Date(t))
}
