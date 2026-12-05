package com.muyeon.app.ui.chat.community

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.common.MuyeonColors
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-04 방 정보 서랍 — iOS `CommunityDrawer.swift`.
 * ★ 2026-12-05 PACERA 서랍(ChatRoomInfoSheet)으로 바꿨다 — 오른쪽 일부 폭 min(화면 × 0.86, 420) · 뒤를 검정 35% 로 깔기 ·
 *  깔린 곳 누르면 닫힘 · 오른쪽으로 60 넘게 밀면 닫힘 · 0.28초 · 열면 키보드 내림 · 뒤로 가기는 서랍부터 닫는다.
 *  구성(카드는 [CommunityDrawerSections]): 위 아이콘 줄 · 방 머리 · 사진/링크/투표/공지 · 참여자 · 방 주소 복사/신고/없애기/나가기 · 만든 날.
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
    /** ★ 12-05 전체 참여자 수(서버 total — 없으면 null). */
    var total by mutableStateOf<Int?>(null)
        private set
    /** ★ 12-05 내보내는 중(연타 막기). */
    var kicking by mutableStateOf(false)
        private set
    var error by mutableStateOf<CommunityError?>(null)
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
                    total = page.total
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

    /** ★ 12-05 내보내기(방장, 전체 참여자 화면) — 끝나면 목록을 다시. */
    fun kick(member: CommunityMember) {
        if (kicking) return
        kicking = true
        error = null
        viewModelScope.launch {
            runCatching { api.kick(roomId, member.memberId) }
                .onSuccess { refresh() }
                .onFailure { error = it.asCommunityError() }
            kicking = false
        }
    }

    fun consumeError() { error = null }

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
    // ★ 12-05 PACERA 서랍 줄들.
    data object OpenMedia : CommunityDrawerAction
    data object OpenLinks : CommunityDrawerAction
    data object OpenPolls : CommunityDrawerAction
    data object OpenMembers : CommunityDrawerAction
    /** 서랍을 닫고 공지 바를 펼친다. */
    data object ShowNotice : CommunityDrawerAction
    data object CopyLink : CommunityDrawerAction
}

/** PACERA 서랍 폭·시간. */
private const val DRAWER_ANIM_MS = 280
private val DRAWER_MAX_WIDTH = 420.dp
private val DRAWER_CLOSE_DRAG = 60.dp

@Composable
fun CommunityDrawerOverlay(
    visible: Boolean,
    vm: CommunityRoomViewModel,
    onClose: () -> Unit,
    onAction: (CommunityDrawerAction) -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    // 열면 키보드를 내린다(서랍이 키보드 밑에 깔리지 않게).
    LaunchedEffect(visible) { if (visible) { focus.clearFocus(); keyboard?.hide() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = minOf(maxWidth * 0.86f, DRAWER_MAX_WIDTH)
        AnimatedVisibility(visible, enter = fadeIn(tween(DRAWER_ANIM_MS)), exit = fadeOut(tween(DRAWER_ANIM_MS))) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .testTag("community.drawer.dim"),
            )
        }
        AnimatedVisibility(
            visible,
            enter = slideInHorizontally(tween(DRAWER_ANIM_MS)) { it },
            exit = slideOutHorizontally(tween(DRAWER_ANIM_MS)) { it },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            val closePx = with(LocalDensity.current) { DRAWER_CLOSE_DRAG.toPx() }
            var dragged by remember { mutableFloatStateOf(0f) }
            CommunityDrawerPanel(
                vm, onAction, onClose,
                Modifier.width(width).fillMaxHeight()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = { if (dragged > closePx) onClose(); dragged = 0f },
                            onDragCancel = { dragged = 0f },
                        ) { _, dx -> dragged += dx }
                    },
            )
        }
    }
}

@Composable
private fun CommunityDrawerPanel(vm: CommunityRoomViewModel, onAction: (CommunityDrawerAction) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    val members: CommunityMembersViewModel = koinViewModel(key = "communityMembers-${vm.roomId}") { parametersOf(vm.roomId) }
    val media: CommunityMediaViewModel = koinViewModel(key = "communityMediaPreview-${vm.roomId}") { parametersOf(vm.roomId) }
    // 열 때 · 참여자가 바뀌면(들어옴·나감·내보냄) 목록을 다시. 사진 줄은 열 때마다 최근 것으로.
    LaunchedEffect(vm.room?.memberCount) { members.refresh() }
    LaunchedEffect(Unit) { media.refresh() }
    val guard = remember { CommunityTapGuard() }
    val act: (CommunityDrawerAction) -> Unit = { a -> if (guard.pass()) onAction(a) }

    Column(
        modifier.background(MuyeonColors.groupedBg)
            // 판 안의 누름이 바깥(닫기)으로 새지 않게.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .testTag("community.drawer"),
    ) {
        DrawerHeaderBar(
            muted = vm.muted, amOwner = vm.amOwner, enabled = !vm.busy,
            onClose = onClose, onMute = vm::toggleMute, onEdit = { act(CommunityDrawerAction.Edit) },
        )
        val room = vm.room ?: return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DrawerRoomHeader(room)
            DrawerContentCard(
                photos = media.recent,
                notice = room.notice,
                onPhotos = { act(CommunityDrawerAction.OpenMedia) },
                onLinks = { act(CommunityDrawerAction.OpenLinks) },
                onPolls = { act(CommunityDrawerAction.OpenPolls) },
                onNotice = { act(CommunityDrawerAction.ShowNotice) },
            )
            DrawerMembersCard(
                members = members,
                count = members.total ?: room.memberCount,
                amOwner = vm.amOwner,
                onAll = { act(CommunityDrawerAction.OpenMembers) },
                onKick = { m -> onAction(CommunityDrawerAction.Kick(m) { members.refresh() }) },
            )
            DrawerActionsCard(
                amOwner = vm.amOwner, enabled = !vm.busy,
                onCopy = { act(CommunityDrawerAction.CopyLink) },
                onReport = { act(CommunityDrawerAction.Report) },
                onCloseRoom = { act(CommunityDrawerAction.Close) },
                onLeave = { act(CommunityDrawerAction.Leave) },
            )
            DrawerFooter(room.createdAt)
        }
    }
}
