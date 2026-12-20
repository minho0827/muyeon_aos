package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.chatListTime
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.common.MuyeonPillTab
import com.muyeon.app.ui.common.MuyeonPillTabs
import com.muyeon.app.ui.components.EmptyView
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-04 채팅 목록 '커뮤니티' 칩 화면 — iOS `CommunityChatSection.swift`.
 *  [내 방] · [둘러보기] 두 화면을 눌러서·옆으로 밀어서(HorizontalPager) 오간다. 고른 화면은 rememberPagerState(저장됨).
 *  방 열기·만들기 화면은 부르는 쪽(ChatActivity NavHost)이 연다 — 결과는 콜백으로만 받는다(지연·전역 이벤트 없음).
 *  커버 시트(참여 전 방 보기)는 여기서 띄운다.
 */
@Composable
fun CommunityChatSection(
    mine: CommunityMineViewModel,
    browse: CommunityBrowseViewModel,
    /** 방 열기(연타·중복 이동은 부르는 쪽도 막는다). */
    onOpenRoom: (roomId: Int, title: String, muted: Boolean) -> Unit,
    onCreate: () -> Unit,
    /** ★ 12-05 링크(/chat/community/{id})로 연 방 — 참여 중이면 방, 아니면 소개 시트. 처리하면 [onLinkConsumed]. */
    linkRoomId: Int? = null,
    onLinkConsumed: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { 2 }
    // 방에 다녀와도 목록 위치가 그대로 — 목록 상태를 페이지 밖(이 화면)에 둔다(rememberSaveable 이라 뒤로 쌓인 화면도 기억).
    val mineList = rememberLazyListState()
    val browseList = rememberLazyListState()
    val guard = remember { CommunityTapGuard() }
    var coverRoomId by rememberSaveable { mutableStateOf<Int?>(null) }
    // 링크로 연 소개 시트 — 읽어 보니 이미 참여 중이면 시트 대신 방으로.
    var coverFromLink by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(linkRoomId) {
        val rid = linkRoomId ?: return@LaunchedEffect
        onLinkConsumed()
        val joined = mine.rooms.firstOrNull { it.roomId == rid }
        if (joined != null) onOpenRoom(joined.roomId, joined.name, joined.muted)
        else { coverFromLink = true; coverRoomId = rid }
    }

    LaunchedEffect(Unit) {
        mine.start()
        browse.start()
    }

    Column(Modifier.fillMaxSize()) {
        CommunitySubTabs(
            page = pager.currentPage,
            mineCount = mine.rooms.size,
            onSelect = { scope.launch { pager.animateScrollToPage(it) } },
            onCreate = { if (guard.pass()) onCreate() },
        )
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            when (page) {
                0 -> CommunityMineList(
                    vm = mine, listState = mineList,
                    onOpen = { if (guard.pass()) onOpenRoom(it.roomId, it.name, it.muted) },
                    onBrowse = { scope.launch { pager.animateScrollToPage(1) } },
                )
                else -> CommunityBrowseList(
                    vm = browse, listState = browseList,
                    onOpen = { card ->
                        if (!guard.pass()) return@CommunityBrowseList
                        // 이미 들어간 방은 바로 열고, 아니면 커버.
                        if (card.joined) onOpenRoom(card.roomId, card.name, mine.mutedOf(card.roomId)) else coverRoomId = card.roomId
                    },
                )
            }
        }
    }

    coverRoomId?.let { rid ->
        val preview = browse.rooms.firstOrNull { it.roomId == rid } ?: CommunityRoomCard(roomId = rid, name = "")
        CommunityCoverSheet(
            preview = preview,
            onDismiss = { coverRoomId = null; coverFromLink = false },
            onAlreadyJoined = if (coverFromLink) ({ card ->
                coverRoomId = null
                coverFromLink = false
                onOpenRoom(card.roomId, card.name, mine.mutedOf(card.roomId))
            }) else null,
            onJoined = { s ->
                coverRoomId = null
                coverFromLink = false
                mine.upsert(s)
                browse.markJoined(s)
                onOpenRoom(s.roomId, s.name, false)
            },
        )
    }
}

/** [내 방 N] [둘러보기] + [＋ 만들기]. 탭은 가로 고정(페이저 밀기와 겹치지 않게). */
@Composable
private fun CommunitySubTabs(page: Int, mineCount: Int, onSelect: (Int) -> Unit, onCreate: () -> Unit) {
    MuyeonPillTabs(
        tabs = listOf(
            MuyeonPillTab(0, stringResource(R.string.community_tab_mine), count = mineCount.takeIf { it > 0 }),
            MuyeonPillTab(1, stringResource(R.string.community_tab_browse)),
        ),
        selected = page, onSelect = onSelect, tagPrefix = "community.tab", compact = true, scrollable = false,
    ) {
        Row(
            Modifier.padding(end = 16.dp).height(34.dp).clip(CircleShape)
                .background(MuyeonColors.primary.copy(alpha = 0.1f))
                .clickable(onClick = onCreate).padding(horizontal = 12.dp).testTag("community.create"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), null, tint = MuyeonColors.primary, modifier = Modifier.size(16.dp))
            Text(
                stringResource(R.string.community_create), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, color = MuyeonColors.primary,
            )
        }
    }
}

// ───────── [내 방] ─────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityMineList(
    vm: CommunityMineViewModel,
    listState: LazyListState,
    onOpen: (CommunityRoomCard) -> Unit,
    onBrowse: () -> Unit,
) {
    when (val s = vm.state) {
        CommunityUiState.Loading -> CommunityListSkeleton()
        is CommunityUiState.Error -> CommunityErrorView(s.error, onRetry = vm::retry)
        CommunityUiState.Empty, CommunityUiState.Content -> PullToRefreshBox(
            isRefreshing = vm.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(Modifier.fillMaxSize().testTag("community.mine"), state = listState) {
                if (s == CommunityUiState.Empty) item(key = "empty") {
                    EmptyView(
                        stringResource(R.string.community_mine_empty), content = stringResource(R.string.community_mine_empty_desc),
                        buttonText = stringResource(R.string.community_go_browse), onButton = onBrowse,
                    )
                }
                items(vm.rooms, key = { it.roomId }) { room ->
                    // 나가서 줄이 빠지면 아래 줄이 0.25초 미끄러져 올라온다.
                    Column(Modifier.animateItem(fadeInSpec = null, placementSpec = tween(250), fadeOutSpec = null)) {
                        CommunityMineRow(room) { onOpen(room) }
                        HorizontalDivider(Modifier.padding(start = 78.dp), color = MuyeonColors.border)
                    }
                }
            }
        }
    }
}

@Composable
fun CommunityMineRow(room: CommunityRoomCard, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp).testTag("community.mine.${room.roomId}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CommunityRoomCover(room.name, room.topic, room.coverUrl, 50.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    room.name, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                    color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text("${room.memberCount}", fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
                // 알림 끔 아이콘 자리는 늘 차지한다(켜고 꺼도 옆이 밀리지 않게 — 투명도만).
                Icon(
                    painterResource(R.drawable.ic_chat_bell_off), null, tint = MuyeonColors.textSub,
                    modifier = Modifier.size(12.dp).fadeAlpha(if (room.muted) 1f else 0f),
                )
                Spacer(Modifier.weight(1f))
                Text(chatListTime(room.lastMessageAt), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.lastMessage?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.community_no_message),
                    fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textSub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                // 안 읽음 배지 자리는 늘 차지한다(0 이면 투명) — 소켓으로 숫자가 붙고 빠져도 미리보기 글 폭이 그대로.
                val unread = room.unreadCount > 0
                Text(
                    if (room.unreadCount > 999) "999+" else "${room.unreadCount}",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(start = 6.dp).fadeAlpha(if (unread) 1f else 0f).defaultMinSize(minWidth = 20.dp).clip(CircleShape)
                        .background(if (room.muted) MuyeonList.ink300 else MuyeonColors.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .then(if (unread) Modifier else Modifier.clearAndSetSemantics {}),
                )
            }
        }
    }
}

// ───────── [둘러보기] ─────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityBrowseList(vm: CommunityBrowseViewModel, listState: LazyListState, onOpen: (CommunityRoomCard) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        CommunityTopicBar(vm.topic, vm::select)
        when (val s = vm.state) {
            CommunityUiState.Loading -> CommunityListSkeleton()
            is CommunityUiState.Error -> CommunityErrorView(s.error, onRetry = vm::retry)
            CommunityUiState.Empty, CommunityUiState.Content -> PullToRefreshBox(
                isRefreshing = vm.refreshing, onRefresh = { vm.refresh() }, modifier = Modifier.fillMaxSize(),
            ) {
                // 끝에서 3줄 안쪽이 보이면 다음 쪽(같은 커서 중복 요청은 VM 이 막는다).
                LaunchedEffect(listState) {
                    snapshotFlow {
                        val info = listState.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("community.browse"), state = listState) {
                    if (s == CommunityUiState.Empty) item(key = "empty") {
                        EmptyView(stringResource(R.string.community_browse_empty), content = stringResource(R.string.community_browse_empty_desc))
                    }
                    items(vm.rooms, key = { it.roomId }) { room ->
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = tween(250), fadeOutSpec = null)) {
                            CommunityBrowseRow(room) { onOpen(room) }
                            HorizontalDivider(Modifier.padding(start = 84.dp), color = MuyeonColors.border)
                        }
                    }
                    if (vm.loadingMore || vm.pageFailed) item(key = "footer") {
                        CommunityPageFooter(vm.loadingMore, vm::loadMore)
                    }
                }
            }
        }
    }
}

/** 주제 고르기 — 페이지 넘기기와 겹치지 않게 가로 스크롤 대신 메뉴 하나. */
@Composable
private fun CommunityTopicBar(topic: CommunityTopic?, onSelect: (CommunityTopic?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.height(32.dp).clip(CircleShape).border(1.dp, MuyeonList.ink300, CircleShape)
                .clickable { open = true }.padding(horizontal = 12.dp).testTag("community.topic"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(topic?.title ?: R.string.community_topic_all), fontFamily = customFontFamily,
                fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead,
            )
            Icon(painterResource(R.drawable.ic_web_arrow), null, tint = MuyeonColors.textHead, modifier = Modifier.size(14.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = MuyeonColors.surface) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.community_topic_all), fontFamily = customFontFamily) },
                onClick = { open = false; onSelect(null) },
            )
            CommunityTopic.entries.forEach { t ->
                DropdownMenuItem(
                    text = { Text(stringResource(t.title), fontFamily = customFontFamily) },
                    onClick = { open = false; onSelect(t) },
                )
            }
        }
    }
}

@Composable
fun CommunityBrowseRow(room: CommunityRoomCard, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp).testTag("community.browse.${room.roomId}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CommunityRoomCover(room.name, room.topic, room.coverUrl, 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                room.name, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            room.intro?.takeIf { it.isNotEmpty() }?.let {
                Text(it, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CommunityTag(stringResource(room.topic.title), communityTopicColor(room.topic))
                Text(
                    stringResource(R.string.community_members_fmt, room.memberCount, room.maxMembers),
                    fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub,
                )
                when {
                    room.joined -> CommunityTag(stringResource(R.string.community_joined), MuyeonColors.primary)
                    room.isFull -> CommunityTag(stringResource(R.string.community_full), CommunityTagGray)
                }
            }
        }
    }
}

/** 다음 쪽 읽는 중(돌림) · 실패(다시 시도). */
@Composable
fun CommunityPageFooter(loading: Boolean, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
        else TextButton(onClick = onRetry) {
            Text(stringResource(R.string.common_retry), fontFamily = customFontFamily, color = MuyeonColors.primary)
        }
    }
}

/** 오류 — 공용 빈 화면 + 다시 시도. 5xx·연결 끊김은 앱 문구(연결 실패), 4xx 는 서버 문구. */
@Composable
fun CommunityErrorView(error: CommunityError, onRetry: () -> Unit) {
    EmptyView(
        error.serverMessage ?: stringResource(CommunityError.textRes(error.code)),
        buttonText = stringResource(R.string.common_retry), onButton = onRetry,
    )
}

/** 첫 로딩 자리 — 표지 + 두 줄. */
@Composable
fun CommunityListSkeleton() {
    Column(Modifier.fillMaxSize().testTag("community.loading")) {
        repeat(7) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFFE5E5EA)))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(140.dp).height(13.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFE5E5EA)))
                    Box(Modifier.width(210.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF2F2F7)))
                }
            }
        }
    }
}

/** 아래 화살표(ic_web_arrow)를 왼쪽 '뒤로'로 — 기존 앱 아이콘을 돌려 쓴다(Material 아이콘 금지). */
@Composable
fun CommunityBackIcon(tint: Color = MuyeonColors.textHead) {
    Icon(painterResource(R.drawable.ic_web_arrow), null, tint = tint, modifier = Modifier.size(22.dp).rotate(90f))
}
