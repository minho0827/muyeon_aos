package com.muyeon.app.ui.chat.community

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-04 방 정보 화면(오른쪽에서 전체 폭) — iOS `CommunityDrawer.swift`.
 *  방 정보 · 참여자(커서 페이징, 방장 먼저, 방장·나 꼬리표, 방장은 사람마다 [내보내기]) · 알림 끄기/켜기 · 방 신고 ·
 *  (방장) 방 정보 수정·방 없애기 · 나가기.
 */
class CommunityMembersViewModel(val roomId: Int, private val api: CommunityChatApi) : ViewModel() {
    var state by mutableStateOf<CommunityUiState>(CommunityUiState.Loading)
        private set
    var members by mutableStateOf<List<CommunityMember>>(emptyList())
        private set
    var refreshing by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var pageFailed by mutableStateOf(false)
        private set

    private val pager = CommunityCursorPager()
    private var generation = 0

    /** 1쪽부터 다시(서랍 열 때·인원이 바뀔 때·당겨서 새로고침). */
    fun refresh(pull: Boolean = false) {
        val gen = ++generation
        if (pull) refreshing = true
        if (members.isEmpty()) state = CommunityUiState.Loading
        viewModelScope.launch {
            runCatching { api.members(roomId, null) }
                .onSuccess { page ->
                    if (gen != generation) return@onSuccess
                    members = page.items.distinctBy { it.memberId }
                    pager.reset(page.nextCursor, page.hasMore)
                    sync()
                    state = if (members.isEmpty()) CommunityUiState.Empty else CommunityUiState.Content
                }
                .onFailure { if (gen == generation && members.isEmpty()) state = CommunityUiState.Error(it.asCommunityError()) }
            if (gen == generation) refreshing = false
        }
    }

    fun retry() {
        state = CommunityUiState.Loading
        refresh()
    }

    /** 다음 쪽 — 같은 커서는 한 번만, 마지막 쪽에서 멈춤. */
    fun loadMore() {
        val c = pager.begin() ?: return
        val gen = generation
        sync()
        viewModelScope.launch {
            runCatching { api.members(roomId, c) }
                .onSuccess { page ->
                    if (gen != generation) return@onSuccess
                    val have = members.mapTo(HashSet()) { it.memberId }
                    members = members + page.items.filter { have.add(it.memberId) }
                    pager.succeed(page.nextCursor, page.hasMore)
                }
                .onFailure { if (gen == generation) pager.fail(c) }
            if (gen == generation) sync()
        }
    }

    private fun sync() {
        loadingMore = pager.loading
        pageFailed = pager.failed
    }
}

sealed interface CommunityDrawerAction {
    data object Report : CommunityDrawerAction
    data object Edit : CommunityDrawerAction
    data object Close : CommunityDrawerAction
    data object Leave : CommunityDrawerAction
    /** onDone — 내보낸 뒤 참여자 목록을 다시 읽는다. */
    data class Kick(val member: CommunityMember, val onDone: () -> Unit) : CommunityDrawerAction
}

/**
 * ★ 2026-12-04 방 정보 화면 — 화면 일부 서랍 대신 전체 폭 화면이 오른쪽에서 0.3초에 밀려 들어온다(어둡게 깔지 않음).
 *  뒤 화면의 30% 따라 밀림은 방 화면(CommunityRoomScreen)이 같은 0.3초로 맞춘다.
 */
@Composable
fun CommunityDrawerOverlay(
    visible: Boolean,
    vm: CommunityRoomViewModel,
    onClose: () -> Unit,
    onAction: (CommunityDrawerAction) -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(
        visible,
        enter = slideInHorizontally(tween(300)) { it },
        exit = slideOutHorizontally(tween(300)) { it },
        modifier = Modifier.fillMaxSize(),
    ) {
        CommunityDrawerPanel(vm, onAction, onClose, Modifier.fillMaxSize())
    }
}

@Composable
private fun CommunityDrawerPanel(vm: CommunityRoomViewModel, onAction: (CommunityDrawerAction) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    val members: CommunityMembersViewModel = koinViewModel(key = "communityMembers-${vm.roomId}") { parametersOf(vm.roomId) }
    // 열 때 · 참여자가 바뀌면(들어옴·나감·내보냄) 목록을 다시.
    LaunchedEffect(vm.room?.memberCount) { members.refresh() }

    Column(
        modifier.background(MuyeonColors.surface)
            // 판 안의 누름이 바깥(닫기)으로 새지 않게.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .testTag("community.drawer"),
    ) {
        // 위 줄(52) — 처음부터 같은 자리에 그린다.
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onClose).testTag("community.drawer.back"), Alignment.Center) { CommunityBackIcon() }
            Text(
                stringResource(R.string.community_menu), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                color = MuyeonColors.textHead, maxLines = 1,
            )
        }
        vm.room?.let { r ->
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CommunityRoomCover(r.name, r.topic, r.coverUrl, 44.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(r.name, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(r.topic.title) + " · " + stringResource(r.entryMode.title),
                            fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub,
                        )
                    }
                }
                r.intro?.takeIf { it.isNotEmpty() }?.let {
                    Text(it, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = MuyeonList.ink200)
            Text(
                stringResource(R.string.community_members_title, r.memberCount, r.maxMembers),
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
        }
        CommunityMemberList(members, amOwner = vm.amOwner, modifier = Modifier.weight(1f)) { m ->
            onAction(CommunityDrawerAction.Kick(m) { members.refresh() })
        }
        HorizontalDivider(color = MuyeonList.ink200)
        Column(Modifier.padding(bottom = 24.dp)) {
            val enabled = !vm.busy
            CommunityDrawerRow(
                if (vm.muted) R.drawable.ic_chat_bell else R.drawable.ic_chat_bell_off,
                stringResource(if (vm.muted) R.string.community_unmute else R.string.community_mute),
                MuyeonColors.textHead, enabled, "community.drawer.mute", vm::toggleMute,
            )
            CommunityDrawerRow(R.drawable.ic_chat_report, stringResource(R.string.community_report_room), MuyeonColors.textHead, enabled, "community.drawer.report") {
                onAction(CommunityDrawerAction.Report)
            }
            if (vm.amOwner) {
                CommunityDrawerRow(R.drawable.ic_edit, stringResource(R.string.community_edit_title), MuyeonColors.textHead, enabled, "community.drawer.edit") {
                    onAction(CommunityDrawerAction.Edit)
                }
                CommunityDrawerRow(R.drawable.ic_web_close, stringResource(R.string.community_close_room), MuyeonColors.danger, enabled, "community.drawer.close") {
                    onAction(CommunityDrawerAction.Close)
                }
            }
            CommunityDrawerRow(R.drawable.ic_chat_leave, stringResource(R.string.community_leave), MuyeonColors.danger, enabled, "community.drawer.leave") {
                onAction(CommunityDrawerAction.Leave)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommunityMemberList(vm: CommunityMembersViewModel, amOwner: Boolean, modifier: Modifier, onKick: (CommunityMember) -> Unit) {
    Box(modifier.fillMaxWidth()) {
        when (val s = vm.state) {
            CommunityUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
            }
            is CommunityUiState.Error -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(s.error.serverMessage ?: stringResource(CommunityError.textRes(s.error.code)), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
                TextButton(onClick = vm::retry) { Text(stringResource(R.string.common_retry), fontFamily = customFontFamily, color = MuyeonColors.primary) }
            }
            CommunityUiState.Empty, CommunityUiState.Content -> PullToRefreshBox(
                isRefreshing = vm.refreshing, onRefresh = { vm.refresh(pull = true) }, modifier = Modifier.fillMaxSize(),
            ) {
                val list = rememberLazyListState()
                LaunchedEffect(list) {
                    snapshotFlow {
                        val info = list.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("community.members"), state = list) {
                    items(vm.members, key = { it.memberId }) { m ->
                        // 내보내서 줄이 빠지면 아래 줄이 0.25초 미끄러져 올라온다.
                        Box(Modifier.animateItem(fadeInSpec = null, placementSpec = tween(250), fadeOutSpec = null)) {
                            CommunityMemberRow(m, canKick = amOwner && !m.isOwner && !m.isMe) { onKick(m) }
                        }
                    }
                    if (vm.loadingMore || vm.pageFailed) item(key = "footer") { CommunityPageFooter(vm.loadingMore, vm::loadMore) }
                }
            }
        }
    }
}

@Composable
fun CommunityMemberRow(member: CommunityMember, canKick: Boolean, onKick: () -> Unit) {
    Row(
        // 참여자 줄 46 고정 · 얼굴 34.
        Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CommunityAvatar(member, 34.dp, stringResource(R.string.community_unknown_member))
        Text(
            member.name.ifBlank { stringResource(R.string.community_unknown_member) }, fontFamily = customFontFamily,
            fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (member.isOwner) CommunityTag(stringResource(R.string.community_owner), MuyeonColors.primary)
        if (member.isMe) CommunityTag(stringResource(R.string.community_me), CommunityTagGray)
        Spacer(Modifier.weight(1f))
        if (canKick) {
            Text(
                stringResource(R.string.community_kick), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                color = MuyeonColors.danger,
                modifier = Modifier.border(1.dp, MuyeonColors.danger.copy(alpha = 0.4f), CircleShape)
                    .clickable(onClick = onKick).padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("community.kick.${member.memberId}"),
            )
        }
    }
}

@Composable
private fun CommunityDrawerRow(@DrawableRes icon: Int, title: String, tint: Color, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(20.dp))
        Text(title, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = tint)
    }
}
