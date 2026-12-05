package com.muyeon.app.ui.chat.community.poll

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.community.CommunityChatApi
import com.muyeon.app.ui.chat.community.CommunityListStateHost
import com.muyeon.app.ui.chat.community.CommunityPageFooter
import com.muyeon.app.ui.chat.community.CommunityPagedViewModel
import com.muyeon.app.ui.chat.community.CommunitySubScreen
import com.muyeon.app.ui.chat.community.CommunityTapGuard
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * ★ 2026-12-05 방의 투표 목록(서랍 [투표]) — 최근 것부터 · 당겨서 새로고침 · 쪽 나눔. 줄을 누르면 투표 상세.
 */
class CommunityPollListViewModel(val roomId: Int, private val api: CommunityChatApi) : CommunityPagedViewModel<CommunityPoll, String>() {
    override suspend fun fetch(cursor: String?): Triple<List<CommunityPoll>, String?, Boolean> {
        val page = api.polls(roomId, cursor)
        return Triple(page.items, page.nextCursor, page.nextCursor != null)
    }

    override fun keyOf(item: CommunityPoll): Any = item.id
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityPollListScreen(vm: CommunityPollListViewModel, onBack: () -> Unit, onOpen: (CommunityPoll) -> Unit) {
    LaunchedEffect(Unit) { vm.start() }
    val guard = remember { CommunityTapGuard() }
    CommunitySubScreen(stringResource(R.string.community_drawer_polls), onBack, "community.polls") {
        CommunityListStateHost(vm.state, stringResource(R.string.community_poll_list_empty), vm::retry) { polls ->
            PullToRefreshBox(vm.refreshing, onRefresh = { vm.refresh(pull = true) }, modifier = Modifier.fillMaxSize()) {
                val list = rememberLazyListState()
                LaunchedEffect(list) {
                    snapshotFlow {
                        val info = list.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("community.polls.list"), state = list) {
                    itemsIndexed(polls, key = { _, p -> p.id }) { i, p ->
                        CommunityPollRow(p) { if (guard.pass()) onOpen(p) }
                        if (i < polls.lastIndex) HorizontalDivider(color = MuyeonList.ink200, modifier = Modifier.padding(start = 70.dp))
                    }
                    if (vm.loadingMore || vm.pageFailed) item(key = "footer") { CommunityPageFooter(vm.loadingMore, vm::loadMore) }
                }
            }
        }
    }
}

@Composable
private fun CommunityPollRow(p: CommunityPoll, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).testTag("community.polls.row.${p.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(MuyeonColors.groupedBg), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_chat_poll), null, tint = MuyeonColors.primary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.question, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MuyeonColors.textHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    stringResource(R.string.community_poll_participants, p.voterCount),
                    if (p.closed) stringResource(R.string.community_poll_closed_button) else pollRemainingText(p),
                ).joinToString(" · "),
                fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1,
            )
        }
    }
}

/** "2일 뒤 마감돼요." — 마감이 없거나 지났으면 null. */
@Composable
fun pollRemainingText(p: CommunityPoll, nowMs: Long = System.currentTimeMillis()): String? {
    val end = com.muyeon.app.ui.quote.QuoteUi.parseDate(p.endsAt) ?: return null
    val r = CommunityPollRules.remaining(end, nowMs) ?: return null
    val span = when (r) {
        is CommunityPollRules.Remaining.Days -> stringResource(R.string.community_poll_days, r.n)
        is CommunityPollRules.Remaining.Hours -> stringResource(R.string.community_poll_hours, r.n)
        is CommunityPollRules.Remaining.Minutes -> stringResource(R.string.community_poll_minutes, r.n)
    }
    return stringResource(R.string.community_poll_ends_in, span)
}
