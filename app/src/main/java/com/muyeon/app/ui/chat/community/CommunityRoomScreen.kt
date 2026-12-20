package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.common.fadeAlpha

import com.muyeon.app.ui.common.rememberMuyeonSheetState

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.chat.community.poll.CommunityPollCard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-04 커뮤니티 방 화면 — iOS `CommunityRoomView.swift`. 1:1 ChatRoomScreen(견적·레슨·상대 1명 전제)과 나눠 둔 단체방 화면.
 *  위: 방 이름·인원·⋯(오른쪽 방 정보 화면) · 가운데: 말풍선(남의 글은 연속 묶음의 첫 줄만 얼굴·이름) · 아래: 입력.
 *  길게 누르기: 복사 · 공지로 올리기(방장) · 메시지 신고(남의 글) · 삭제(내 글).
 *  내보내짐·방 없어짐은 화면 전체를 막고 [목록으로] 하나만 둔다.
 *
 * ★ 2026-12-04 고정 자리(카톡 오픈채팅 녹화 분석 — docs/community-chat-ux-spec 5절)
 *  - 헤더 52 · 읽는 중에도 같은 자리(흐리게 0.4 → 1) · 인원은 고정 폭 숫자 · 제목만 말줄임.
 *  - 공지·맨 아래로·새 메시지 알림·안내는 목록 위에 뜨는 판 — 목록을 밀지 않는다.
 *  - 목록은 처음부터 아래 정렬(이전 글이 위에 붙어도 마지막 말풍선 그대로).
 *  - 시각·다시 보내기·보내기 버튼은 자리를 늘 차지하고 투명도만 바꾼다.
 */

/** 방 화면 → 목록 결과(콜백만 — 지연·전역 이벤트 없음). */
data class CommunityRoomEvents(
    val onRead: (Int) -> Unit = {},
    /** 내가 나감(방 닫힘). */
    val onLeft: (Int) -> Unit = {},
    /** 내보내짐·방이 없어짐. */
    val onRemoved: (Int) -> Unit = {},
    val onInfo: (CommunityRoomState) -> Unit = {},
    val onMuted: (Int, Boolean) -> Unit = { _, _ -> },
)

/**
 * ★ 2026-12-05 방 → 하위 화면 이동(콜백만). 서랍의 사진·링크·투표·참여자, 투표 카드·첨부 [투표].
 */
data class CommunityRoomNav(
    val onMedia: () -> Unit = {},
    val onLinks: () -> Unit = {},
    val onPolls: (amOwner: Boolean) -> Unit = {},
    val onMembers: (amOwner: Boolean) -> Unit = {},
    val onPoll: (pollId: Int, amOwner: Boolean) -> Unit = { _, _ -> },
    val onPollCompose: () -> Unit = {},
)

private sealed interface CommunityConfirm {
    data object Leave : CommunityConfirm
    data object Close : CommunityConfirm
    data class Kick(val member: CommunityMember, val onDone: () -> Unit) : CommunityConfirm
    data class Delete(val message: CommunityMessage) : CommunityConfirm
}

/** 입력 바 높이(알약 45 + 위아래 6) — 안내 판을 그 위 8 에 띄운다. */
private val InputBarHeight = 57.dp

@Composable
fun CommunityRoomScreen(
    vm: CommunityRoomViewModel,
    events: CommunityRoomEvents,
    onBack: () -> Unit,
    nav: CommunityRoomNav = CommunityRoomNav(),
) {
    // AI 버튼 숨김 — 1:1 채팅방(ChatRoomScreen)과 같다. 보내기·캐릭터 고르기와 겹친다.
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms++
        onDispose { com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms = maxOf(0, com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms - 1) }
    }
    val focus = LocalFocusManager.current
    var showDrawer by rememberSaveable { mutableStateOf(false) }
    var editSession by rememberSaveable { mutableIntStateOf(0) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<CommunityReportTarget?>(null) }
    var confirm by remember { mutableStateOf<CommunityConfirm?>(null) }
    var failedTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var actionTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    // ★ 12-05 첨부 판(+) · 서랍 [공지] 누름 신호(공지 판을 다시 펼친다).
    var attachOpen by rememberSaveable { mutableStateOf(false) }
    var noticeTick by rememberSaveable { mutableIntStateOf(0) }
    val clipboard = LocalClipboardManager.current
    val linkCopied = stringResource(R.string.community_link_copied)
    val cameraDenied = stringResource(R.string.community_camera_denied)
    val replyMissing = stringResource(R.string.community_reply_missing)

    LaunchedEffect(Unit) { vm.start() }
    // 들어가며·나오며 읽음 — 목록의 그 줄만 0.
    LaunchedEffect(vm.state) { if (vm.state == CommunityUiState.Content) events.onRead(vm.roomId) }
    DisposableEffect(Unit) { onDispose { events.onRead(vm.roomId) } }
    LaunchedEffect(vm.removedReason) {
        val reason = vm.removedReason ?: return@LaunchedEffect
        if (reason == "LEFT") { events.onLeft(vm.roomId); onBack() } else events.onRemoved(vm.roomId)
    }
    var lastMuted by remember { mutableStateOf(vm.muted) }
    LaunchedEffect(vm.muted) { if (vm.muted != lastMuted) { lastMuted = vm.muted; events.onMuted(vm.roomId, vm.muted) } }

    // 안내 — 시스템 토스트 대신 입력 바 위 가운데 판(페이드 0.15초, 2초 뒤 사라짐). 방 정보 화면 위에서도 보이게 맨 위 층에 둔다.
    var toastText by remember { mutableStateOf<String?>(null) }
    var lastToast by remember { mutableStateOf("") }
    vm.toast?.let { t ->
        val text = t.serverMessage ?: stringResource(CommunityError.textRes(t.code))
        LaunchedEffect(t) { toastText = text; lastToast = text; vm.consumeToast() }
    }
    LaunchedEffect(toastText) { if (toastText != null) { kotlinx.coroutines.delay(2000); toastText = null } }

    // ★ 12-05 서랍은 PACERA 처럼 오른쪽 판 + 어두운 막(뒤 화면은 밀지 않는다).
    val drawerOpen = showDrawer && vm.room != null
    BackHandler(enabled = attachOpen && !drawerOpen) { attachOpen = false }

    Box(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            CommunityRoomHeader(vm, onBack = onBack, onMenu = { focus.clearFocus(); attachOpen = false; showDrawer = true })
            // 읽는 중·오류에도 헤더·입력 바 자리는 그대로 — 가운데만 바뀐다(스피너는 가운데 겹침, 스켈레톤 없음).
            Box(Modifier.weight(1f).fillMaxWidth().background(CommunityListBg)) {
                when (val s = vm.state) {
                    is CommunityUiState.Error -> CommunityErrorView(s.error, onRetry = vm::retry)
                    else -> CommunityRoomContent(
                        vm = vm,
                        noticeTick = noticeTick,
                        onLongPress = { actionTarget = it },
                        onFailedTap = { failedTarget = it },
                        onOpenPoll = { id -> nav.onPoll(id, vm.amOwner) },
                        onReplyMissing = { toastText = replyMissing; lastToast = replyMissing },
                    )
                }
                if (vm.state == CommunityUiState.Loading) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).size(30.dp).testTag("community.room.loading"),
                        color = MuyeonColors.primary, strokeWidth = 2.5.dp,
                    )
                }
            }
            CommunityInputBar(
                vm = vm,
                attachOpen = attachOpen,
                onToggleAttach = { open -> if (open) { focus.clearFocus() }; attachOpen = open },
                onPickImages = { uris -> attachOpen = false; vm.sendImages(uris) },
                onPoll = { attachOpen = false; nav.onPollCompose() },
                onCameraDenied = { toastText = cameraDenied; lastToast = cameraDenied },
            )
        }

        CommunityDrawerOverlay(
            visible = drawerOpen,
            vm = vm,
            onClose = { showDrawer = false },
            onAction = { a ->
                when (a) {
                    CommunityDrawerAction.Report -> { showDrawer = false; report = CommunityReportTarget(null) }
                    CommunityDrawerAction.Edit -> { showDrawer = false; editSession++; showEdit = true }
                    CommunityDrawerAction.Close -> confirm = CommunityConfirm.Close
                    CommunityDrawerAction.Leave -> confirm = CommunityConfirm.Leave
                    is CommunityDrawerAction.Kick -> confirm = CommunityConfirm.Kick(a.member, a.onDone)
                    // 하위 화면은 서랍을 연 채로 위에 쌓는다 — 돌아오면 서랍 그대로(PACERA push).
                    CommunityDrawerAction.OpenMedia -> nav.onMedia()
                    CommunityDrawerAction.OpenLinks -> nav.onLinks()
                    CommunityDrawerAction.OpenPolls -> nav.onPolls(vm.amOwner)
                    CommunityDrawerAction.OpenMembers -> nav.onMembers(vm.amOwner)
                    CommunityDrawerAction.ShowNotice -> { showDrawer = false; noticeTick++ }
                    CommunityDrawerAction.CopyLink -> {
                        clipboard.setText(AnnotatedString(CommunityRoomLink.of(vm.roomId)))
                        toastText = linkCopied; lastToast = linkCopied
                    }
                }
            },
        )

        AnimatedVisibility(
            toastText != null,
            enter = fadeIn(tween(150)), exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter).imePadding().padding(bottom = InputBarHeight + 8.dp),
        ) {
            Text(
                toastText ?: lastToast, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                lineHeight = 16.sp, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.8f))
                    .padding(horizontal = 16.dp, vertical = 10.dp).testTag("community.toast"),
            )
        }

        vm.removedReason?.takeIf { it != "LEFT" }?.let { CommunityRemovedCover(it, onBack) }

        if (showEdit) vm.room?.let { r ->
            val editVm: CommunityCreateViewModel = koinViewModel(key = "communityEdit-${vm.roomId}-$editSession") { parametersOf(r) }
            CommunityCreateScreen(
                vm = editVm,
                onClose = { showEdit = false },
                onDone = { s -> showEdit = false; vm.applyEdited(s); events.onInfo(s) },
            )
        }
    }

    actionTarget?.let { m ->
        CommunityMessageActionSheet(
            actions = CommunityMessageActions.of(m, vm.isMine(m), vm.amOwner),
            onDismiss = { actionTarget = null },
        ) { a ->
            when (a) {
                is CommunityMessageAction.React -> vm.toggleReaction(m, a.emoji)
                CommunityMessageAction.Reply -> vm.startReply(m)
                CommunityMessageAction.Copy -> clipboard.setText(AnnotatedString(m.content))
                CommunityMessageAction.SetNotice -> vm.setNotice(m)
                CommunityMessageAction.Delete -> confirm = CommunityConfirm.Delete(m)
                CommunityMessageAction.Report -> report = CommunityReportTarget(m)
            }
        }
    }
    report?.let { t -> CommunityReportSheet(vm.roomId, t.message, onDismiss = { report = null }) }

    CommunityConfirmFor(confirm, vm, onDismiss = { confirm = null })
    failedTarget?.let { m ->
        // 보내지 못한 글 — [삭제][다시 보내기] 가로 2버튼. 그대로 두기 = 바깥 누름·뒤로.
        CommunityConfirmDialog(
            title = stringResource(R.string.community_failed_title),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.community_delete), MuyeonDialogKind.DESTRUCTIVE) { vm.discard(m) },
                MuyeonDialogAction(stringResource(R.string.community_resend), MuyeonDialogKind.PRIMARY) { vm.resend(m) },
            ),
            onDismiss = { failedTarget = null },
        )
    }
}

/** 목록 바탕(1:1 채팅방과 같은 옅은 회색). */
private val CommunityListBg = Color(0xFFF7F7F8)

// ───────── 위 ─────────

@Composable
private fun CommunityRoomHeader(vm: CommunityRoomViewModel, onBack: () -> Unit, onMenu: () -> Unit) {
    // 방 정보를 받기 전에도 같은 자리에 그린다 — 흐리게(0.4)만 했다가 1 로.
    val ready = vm.room != null
    val alpha by animateFloatAsState(if (ready) 1f else 0.4f, tween(150), label = "headerAlpha")
    Column {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onBack).testTag("community.room.back"), Alignment.Center) { CommunityBackIcon() }
            Row(Modifier.weight(1f).fadeAlpha(alpha), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    vm.room?.name ?: vm.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                // 인원 — 고정 폭 숫자 칸(2 → 101 로 바뀌어도 제목·아이콘이 밀리지 않는다). 최대 100명이라 세 자리.
                Text(
                    vm.room?.memberCount?.toString().orEmpty(), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub,
                    style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp).width(30.dp).testTag("community.room.count"),
                )
                if (vm.muted) {
                    Icon(painterResource(R.drawable.ic_chat_bell_off), null, tint = MuyeonColors.textSub, modifier = Modifier.size(13.dp))
                }
            }
            Box(
                Modifier.size(44.dp).fadeAlpha(alpha).clickable(enabled = ready, onClick = onMenu).testTag("community.room.menu"),
                Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_chat_more), stringResource(R.string.community_menu), tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = MuyeonList.ink200)
    }
}

// ───────── 가운데 ─────────

/** 공지 판 높이(접힘 39) + 위 여백 6 + 아래 여백 6 — 공지가 있으면 목록 위에 이만큼 비워 둔다. */
private val NoticeReserve = 51.dp

@Composable
private fun CommunityRoomContent(
    vm: CommunityRoomViewModel,
    noticeTick: Int,
    onLongPress: (CommunityMessage) -> Unit,
    onFailedTap: (CommunityMessage) -> Unit,
    onOpenPoll: (Int) -> Unit,
    onReplyMissing: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(vm.roomId) { context.getSharedPreferences("community_chat", Context.MODE_PRIVATE) }
    var hiddenNoticeId by remember(vm.roomId) { mutableIntStateOf(prefs.getInt("hiddenNotice.${vm.roomId}", 0)) }
    var noticeExpanded by rememberSaveable { mutableStateOf(false) }
    // 서랍 [공지] — 접어 둔 공지도 다시 보이고 펼친다.
    LaunchedEffect(noticeTick) {
        if (noticeTick == 0) return@LaunchedEffect
        hiddenNoticeId = 0
        prefs.edit().remove("hiddenNotice.${vm.roomId}").apply()
        noticeExpanded = true
    }

    val notice = vm.room?.notice
    val noticeVisible = notice != null && notice.id != hiddenNoticeId
    // 공지 자리 예약은 첫 그리기(입장 응답) 때 정한다. 닫아도(✕) 이번에는 그대로 — 보고 있는 목록이 튀지 않게, 다음 입장부터 빠진다.
    var reserveDecided by remember(vm.roomId) { mutableStateOf<Boolean?>(null) }
    if (reserveDecided == null && vm.state == CommunityUiState.Content) reserveDecided = noticeVisible
    val reserveTop = reserveDecided == true || noticeVisible
    // 사라지는 동안에도 내용을 그리도록 마지막 공지를 붙잡아 둔다.
    var lastNotice by remember(vm.roomId) { mutableStateOf(notice) }
    if (notice != null && notice != lastNotice) lastNotice = notice

    Box(Modifier.fillMaxSize()) {
        CommunityMessageList(vm, reserveTop, onLongPress, onFailedTap, onOpenPoll, onReplyMissing)
        AnimatedVisibility(
            noticeVisible,
            enter = fadeIn(tween(150)), exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            lastNotice?.let { n ->
                CommunityNoticeBar(
                    notice = n, canManage = vm.amOwner, expanded = noticeExpanded,
                    onToggle = { noticeExpanded = !noticeExpanded },
                    onHide = {
                        hiddenNoticeId = n.id
                        prefs.edit().putInt("hiddenNotice.${vm.roomId}", n.id).apply()
                        noticeExpanded = false
                    },
                    onClear = { vm.setNotice(null) },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CommunityMessageList(
    vm: CommunityRoomViewModel,
    reserveTop: Boolean,
    onLongPress: (CommunityMessage) -> Unit,
    onFailedTap: (CommunityMessage) -> Unit,
    onOpenPoll: (Int) -> Unit,
    onReplyMissing: () -> Unit,
) {
    val listState = rememberLazyListState()
    // ★ 12-05 인용 누르면 원문으로 가서 1.2초 강조(지연 없이 애니메이션 하나).
    var highlightId by remember { mutableIntStateOf(0) }
    var highlightTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // 아래에서 위로 쌓는다(reverseLayout) — 맨 아래 = 0번. 처음부터 아래 정렬이라 이전 글이 위에 붙어도 마지막 말풍선이 그대로다.
    val reversed = vm.messages.asReversed()
    val keys = remember(reversed) { CommunityBubbleLayout.itemKeys(reversed) }

    // 바닥에서 한 화면 이상 올라가면 맨 아래로 버튼.
    val awayFromBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            CommunityScrollRules.showsJumpDown(
                listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset,
                info.visibleItemsInfo.map { it.size }, info.viewportEndOffset - info.viewportStartOffset,
            )
        }
    }
    // 위를 읽는 중에 온 남의 글 — 목록은 그대로 두고 같은 자리에 새 메시지 알림.
    var newPill by remember { mutableStateOf<CommunityMessage?>(null) }
    LaunchedEffect(vm.bottomTick) {
        val newest = vm.messages.lastOrNull() ?: return@LaunchedEffect
        if (CommunityScrollRules.followsNew(mine = vm.isMine(newest), awayFromBottom = awayFromBottom)) {
            newPill = null
            listState.animateScrollToItem(0)
        } else if (!newest.isSystem) {
            newPill = newest
        }
    }
    LaunchedEffect(awayFromBottom) { if (!awayFromBottom) newPill = null }
    // 맨 위(이전 글) 근처면 더 읽기.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 5
        }.distinctUntilChanged().collect { near -> if (near) vm.loadOlder() }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize()
                // 빈 곳을 누르면 키보드를 내린다 — 스크롤·말풍선 누름(자식이 소비)은 건드리지 않는다(ChatRoomScreen 과 같은 방식).
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            if (!change.pressed) {
                                if (!change.isConsumed) { focus.clearFocus(); keyboard?.hide() }
                                break
                            }
                        }
                    }
                }
                .testTag("community.messages"),
            state = listState,
            reverseLayout = true,
            // 공지가 있으면 그 판 높이만큼 위를 비워 둔다(맨 위 글이 공지 밑에 숨지 않게).
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = if (reserveTop) NoticeReserve else 8.dp, bottom = 10.dp),
        ) {
            itemsIndexed(reversed, key = { i, _ -> keys[i] }) { i, m ->
                val prev = reversed.getOrNull(i + 1)
                val next = reversed.getOrNull(i - 1)
                CommunityMessageRow(
                    message = m,
                    mine = vm.isMine(m),
                    showsHead = CommunityMessageMerge.showsHead(prev, m),
                    showsTime = CommunityBubbleLayout.showsTime(m, next),
                    gapAbove = CommunityBubbleLayout.gapAbove(prev, m).dp,
                    failed = m.id in vm.failedIds,
                    sending = m.isPending && m.id !in vm.failedIds,
                    onLongPress = { onLongPress(m) },
                    onFailedTap = { onFailedTap(m) },
                    unread = if (vm.isMine(m)) CommunityReadRules.unread(vm.reads, m) else 0,
                    progress = vm.uploadProgress[m.id],
                    highlightTick = if (m.id == highlightId) highlightTick else 0,
                    onQuoteTap = { id ->
                        val idx = CommunityReplyRules.indexOf(reversed, id)
                        if (idx < 0) onReplyMissing()
                        else {
                            highlightId = id
                            highlightTick++
                            scope.launch { listState.animateScrollToItem(idx) }
                        }
                    },
                    onReact = { emoji -> vm.toggleReaction(m, emoji) },
                    onOpenPoll = onOpenPoll,
                )
            }
            if (vm.hasOlder) item(key = "older") {
                Box(Modifier.fillMaxWidth().padding(10.dp), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
                }
            }
        }

        // 맨 아래로(36) — 늘 붙어 있고 투명도·크기만(0.15초). 새 메시지 알림이 뜨면 자리를 넘긴다(교차).
        val pill = newPill
        val showJump = awayFromBottom && pill == null
        val jumpAlpha by animateFloatAsState(if (showJump) 1f else 0f, tween(150), label = "jumpAlpha")
        val jumpScale by animateFloatAsState(if (showJump) 1f else 0.8f, tween(150), label = "jumpScale")
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 8.dp).size(36.dp)
                .graphicsLayer { alpha = jumpAlpha; scaleX = jumpScale; scaleY = jumpScale }
                .shadow(if (showJump) 3.dp else 0.dp, CircleShape).clip(CircleShape).background(MuyeonColors.surface)
                .clickable(enabled = showJump) { scope.launch { listState.animateScrollToItem(0) } }
                .then(if (showJump) Modifier.testTag("community.jumpDown") else Modifier.clearAndSetSemantics {}),
            Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_web_arrow), stringResource(R.string.community_jump_down), tint = MuyeonColors.textHead, modifier = Modifier.size(18.dp))
        }
        var lastPill by remember { mutableStateOf<CommunityMessage?>(null) }
        if (pill != null) lastPill = pill
        AnimatedVisibility(
            pill != null,
            enter = fadeIn(tween(150)), exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
        ) {
            lastPill?.let { p ->
                CommunityNewMessagePill(p) {
                    newPill = null
                    scope.launch { listState.animateScrollToItem(0) }
                }
            }
        }
    }
    // 키보드가 올라오면 바닥을 보이게(입력칸이 가리지 않게).
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) { if (imeVisible && reversed.isNotEmpty()) listState.scrollToItem(0) }
}

/** 새 메시지 알림 — 얼굴 + 이름 + 내용 한 줄. 누르면 맨 아래로. */
@Composable
private fun CommunityNewMessagePill(m: CommunityMessage, onClick: () -> Unit) {
    val unknown = stringResource(R.string.community_unknown_member)
    Row(
        Modifier.padding(horizontal = 56.dp).widthIn(max = 280.dp).shadow(3.dp, CircleShape).clip(CircleShape)
            .background(MuyeonColors.surface).clickable(onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp).testTag("community.newPill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CommunityAvatar(m.sender, 22.dp, unknown)
        Text(
            m.sender?.name?.takeIf { it.isNotBlank() } ?: unknown, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp, color = MuyeonColors.textHead, maxLines = 1,
        )
        Text(
            CommunityReplyRules.snippet(m.type, m.content, communityReplyLabels()),
            fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/**
 * 말풍선 한 줄 — 남의 글: 얼굴 33(묶음 첫 줄만, 이어지는 줄도 51 들여쓰기 유지) · 이름 11 · 말풍선 · 시각 칸.
 *  내 글: 시각 칸(안 읽은 수 · 시각, 보내는 중 = 비움, 실패 = 다시 보내기) · 말풍선. 시각 칸은 늘 자리를 차지하고 투명도만 바뀐다.
 *  ★ 12-05 PACERA 말풍선 — 시스템 줄 · 사진(한 장/격자) · 투표 카드 · 답장 인용 · 반응 칩 · 원문 강조.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CommunityMessageRow(
    message: CommunityMessage,
    mine: Boolean,
    showsHead: Boolean,
    failed: Boolean,
    sending: Boolean,
    onLongPress: () -> Unit,
    onFailedTap: () -> Unit,
    showsTime: Boolean = true,
    gapAbove: androidx.compose.ui.unit.Dp = if (showsHead) CommunityBubbleLayout.GAP_CHANGE_DP.dp else CommunityBubbleLayout.GAP_SAME_DP.dp,
    unread: Int = 0,
    progress: Float? = null,
    highlightTick: Int = 0,
    onQuoteTap: (Int) -> Unit = {},
    onReact: (String) -> Unit = {},
    onOpenPoll: (Int) -> Unit = {},
) {
    if (message.isSystem) {
        CommunitySystemRow(message.content)
        return
    }
    val canAct = !message.deleted && !message.blocked && !message.isPending
    val longPress: () -> Unit = { if (canAct) onLongPress() }
    val bubbleMod = Modifier.combinedClickable(onClick = {}, onLongClick = if (canAct) onLongPress else null)
    val visible = !message.deleted && !message.blocked && !message.hidden
    val body: @Composable () -> Unit = {
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            when {
                visible && message.isImage -> {
                    message.replyTo?.let { r -> CommunityReplyQuoteStandalone(r, onQuoteTap) }
                    CommunityImageBubble(message, sending = sending, failed = failed, progress = progress, onLongPress = longPress, onFailedTap = onFailedTap)
                }
                visible && message.isPoll -> CommunityPollCard(message.poll, onOpen = { message.poll?.id?.let(onOpenPoll) }, onLongPress = longPress)
                else -> CommunityBubble(message, mine = mine, modifier = bubbleMod, dim = sending, onQuoteTap = onQuoteTap)
            }
            CommunityReactionChips(message, onReact)
        }
    }
    val rowMod = Modifier.fillMaxWidth().padding(top = gapAbove).communityHighlight(highlightTick)
    if (mine) {
        Row(
            rowMod.padding(start = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(horizontalAlignment = Alignment.End) {
                if (!sending && !failed) CommunityUnreadCount(unread)
                CommunityTimeSlot(message.createdAt, showTime = showsTime && !sending && !failed, failed = failed, onFailedTap = onFailedTap)
            }
            Box(Modifier.weight(1f, fill = false).widthIn(max = 250.dp)) { body() }
        }
    } else {
        Row(rowMod, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showsHead) CommunityAvatar(message.sender, 33.dp, stringResource(R.string.community_unknown_member)) else Spacer(Modifier.width(33.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showsHead) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            message.sender?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_unknown_member),
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = MuyeonColors.textSub,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        if (message.sender?.isOwner == true) CommunityTag(stringResource(R.string.community_owner), MuyeonColors.primary)
                    }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.weight(1f, fill = false).widthIn(max = 260.dp)) { body() }
                    CommunityTimeSlot(message.createdAt, showTime = showsTime, failed = false, onFailedTap = {})
                }
            }
        }
    }
}

/** 사진 말풍선 위 인용 — 회색 바탕 상자(사진에는 말풍선 바탕이 없어서). */
@Composable
private fun CommunityReplyQuoteStandalone(reply: CommunityReplyRef, onClick: (Int) -> Unit) {
    val labels = communityReplyLabels()
    Box(Modifier.padding(bottom = 4.dp)) {
        com.muyeon.app.ui.chat.ReplyQuote(
            com.muyeon.app.ui.chat.ReplyQuoteModel(
                targetId = reply.id,
                senderName = reply.senderName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_unknown_member),
                snippet = CommunityReplyRules.snippet(reply.type, reply.content, labels),
                imageUrl = reply.firstImage.takeIf { reply.type == "IMAGE" },
            ),
            onMine = false, onClick = onClick, standalone = true,
        )
    }
}

@Composable
private fun CommunityBubble(message: CommunityMessage, mine: Boolean, modifier: Modifier, dim: Boolean, onQuoteTap: (Int) -> Unit) {
    val quiet = message.deleted || message.blocked || message.hidden
    val body = when {
        message.deleted -> stringResource(R.string.community_msg_deleted)
        message.blocked -> stringResource(R.string.community_msg_blocked)
        message.type == "IMAGE" && !message.hidden -> stringResource(R.string.community_msg_image)
        message.type == "POLL" && !message.hidden -> stringResource(R.string.community_msg_poll)
        else -> message.content
    }
    val reply = message.replyTo?.takeIf { !quiet }
    val hasReply = reply != null
    // 꼬리 없음 — 한 줄은 반경 16(알약에 가깝게), 여러 줄은 12.
    var multiLine by remember(body, hasReply) { mutableStateOf(hasReply) }
    val shape = RoundedCornerShape(if (multiLine) 12.dp else 16.dp)
    val fg = when {
        quiet -> if (mine) Color.White.copy(alpha = 0.8f) else MuyeonColors.textSub
        mine -> Color.White
        else -> MuyeonColors.textHead
    }
    // 보내는 중 = 최종 크기 그대로 불투명도 0.6 → 저장되면 1.
    val alpha by animateFloatAsState(if (dim) 0.6f else 1f, tween(100), label = "bubbleAlpha")
    Column(
        Modifier.graphicsLayer { this.alpha = alpha }.clip(shape).background(if (mine) MuyeonColors.primary else Color.White)
            .then(modifier).padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(if (mine) "community.bubble.mine" else "community.bubble.other"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        reply?.let { CommunityReplyQuote(it, onMine = mine, onClick = onQuoteTap) }
        Text(
            body, fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp, color = fg,
            fontStyle = if (quiet) FontStyle.Italic else FontStyle.Normal,
            onTextLayout = { r -> if (!hasReply) multiLine = r.lineCount > 1 },
        )
    }
}

/**
 * 말풍선 옆 시각 칸 — 시각·다시 보내기(!)를 겹쳐 두고 투명도만 바꾼다(칸 크기 고정 → 말풍선 폭·위치 그대로).
 *  보이지 않는 쪽은 누를 수 없고 접근성에서도 숨긴다.
 */
@Composable
private fun CommunityTimeSlot(iso: String?, showTime: Boolean, failed: Boolean, onFailedTap: () -> Unit) {
    val timeAlpha by animateFloatAsState(if (showTime) 1f else 0f, tween(100), label = "timeAlpha")
    Box(contentAlignment = Alignment.BottomCenter) {
        Text(
            communityClock(iso), fontFamily = customFontFamily, fontSize = 10.sp, color = MuyeonColors.textSub, maxLines = 1,
            modifier = Modifier.graphicsLayer { alpha = timeAlpha }.then(if (showTime) Modifier else Modifier.clearAndSetSemantics {}),
        )
        Box(
            Modifier.size(20.dp).fadeAlpha(if (failed) 1f else 0f).clip(CircleShape).background(Color(0xFFFF3B30))
                .clickable(enabled = failed, onClick = onFailedTap)
                .then(if (failed) Modifier.testTag("community.failed") else Modifier.clearAndSetSemantics {}),
            Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_chat_retry), stringResource(R.string.community_resend), tint = Color.White, modifier = Modifier.size(12.dp)) }
    }
}

/** "오후 3:04" — 기기 언어 기준 오전/오후. */
fun communityClock(iso: String?): String {
    val t = QuoteUi.parseDate(iso) ?: return ""
    return java.text.SimpleDateFormat("a h:mm", java.util.Locale.getDefault()).format(java.util.Date(t))
}

// ───────── 아래 ─────────

/**
 * 입력 바 — 높이 45 알약. 보내기 칸(30)은 늘 자리를 차지하고, 빈 입력이면 투명도 0(누를 수 없음),
 *  글자가 있으면 1 + 0.8→1 크기(0.15초). 입력칸 폭이 바뀌지 않는다.
 *  ★ 12-05 왼쪽 [+](첨부 판: 사진·카메라·투표) · 위 답장 바(PACERA).
 */
@Composable
private fun CommunityInputBar(
    vm: CommunityRoomViewModel,
    attachOpen: Boolean,
    onToggleAttach: (Boolean) -> Unit,
    onPickImages: (List<android.net.Uri>) -> Unit,
    onPoll: () -> Unit,
    onCameraDenied: () -> Unit,
) {
    val enabled = vm.removedReason == null && vm.room != null
    val canSend = vm.canSend
    val sendAlpha by animateFloatAsState(if (canSend) 1f else 0f, tween(150), label = "sendAlpha")
    val sendScale by animateFloatAsState(if (canSend) 1f else 0.8f, tween(150), label = "sendScale")
    Column(Modifier.fillMaxWidth().background(MuyeonColors.surface)) {
        vm.replyTarget?.let { t -> CommunityReplyBar(t, onCancel = vm::cancelReply) }
        if (attachOpen && enabled) CommunityAttachPanel(onPickImages = onPickImages, onPoll = onPoll, onCameraDenied = onCameraDenied)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.padding(bottom = 4.5.dp)) {
                CommunityAttachToggle(open = attachOpen, enabled = enabled) { onToggleAttach(!attachOpen) }
            }
            Row(
                Modifier.weight(1f).heightIn(min = 45.dp).clip(RoundedCornerShape(22.5.dp)).background(Color(0xFFF2F2F7))
                    .padding(start = 16.dp, end = 7.5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                BasicTextField(
                    value = vm.input,
                    onValueChange = { vm.input = it },
                    enabled = enabled,
                    maxLines = 4,
                    textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp, color = MuyeonColors.textHead),
                    cursorBrush = SolidColor(MuyeonColors.primary),
                    modifier = Modifier.weight(1f).padding(vertical = 12.5.dp)
                        .onFocusChanged { if (it.isFocused && attachOpen) onToggleAttach(false) }
                        .testTag("community.input"),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (vm.input.isEmpty()) Text(stringResource(R.string.community_input_hint), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.hint)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.padding(bottom = 7.5.dp).size(30.dp)
                        .graphicsLayer { alpha = sendAlpha; scaleX = sendScale; scaleY = sendScale }
                        .clip(CircleShape).background(MuyeonColors.primary)
                        .clickable(enabled = canSend, onClick = vm::send)
                        .then(if (canSend) Modifier.testTag("community.send") else Modifier.clearAndSetSemantics {}),
                    Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_paper_plane), stringResource(R.string.community_send), tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

// ───────── 공지 ─────────

/**
 * 방 상단 공지 — 목록 위에 뜨는 판(접힘 39: 아이콘 + 한 줄 + ✕). 누르면 그 자리에서 펼침(작성자 · 공지 내리기(방장)).
 *  ✕ = 이 기기에서 접어 두기(투명도로 사라짐).
 */
@Composable
private fun CommunityNoticeBar(
    notice: CommunityMessage,
    canManage: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onHide: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .shadow(6.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(MuyeonColors.surface)
            .clickable(onClick = onToggle).testTag("community.notice"),
    ) {
        Row(Modifier.fillMaxWidth().height(39.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_menu_notice), null, tint = MuyeonColors.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                notice.content, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onHide).testTag("community.notice.hide"), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.community_notice_hide), tint = MuyeonColors.textSub, modifier = Modifier.size(14.dp))
            }
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(notice.content, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead, maxLines = 8, overflow = TextOverflow.Ellipsis)
                notice.sender?.name?.takeIf { it.isNotBlank() }?.let {
                    Text(stringResource(R.string.community_notice_by, it), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub)
                }
                if (canManage) CommunityNoticeButton(stringResource(R.string.community_notice_clear), MuyeonColors.primary, Modifier.fillMaxWidth(), onClear)
            }
        }
    }
}

@Composable
private fun CommunityNoticeButton(title: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Text(
        title, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = color, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(MuyeonList.ink100).clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}

// ───────── 덮개·팝업 ─────────

/** 내보내짐·방 없어짐 — 화면 전체를 막고 [목록으로]. 뒤로 가기도 목록으로. */
@Composable
private fun CommunityRemovedCover(reason: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(MuyeonColors.surface)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .padding(24.dp).testTag("community.removed"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(CommunityError.textRes(if (reason == "NOT_MEMBER") CommunityError.NOT_MEMBER else reason)),
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.community_back_to_list), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White,
            modifier = Modifier.clip(CircleShape).background(MuyeonColors.primary).clickable(onClick = onBack)
                .padding(horizontal = 24.dp, vertical = 13.dp).testTag("community.removed.back"),
        )
    }
}

/** 확인 팝업 — 같은 폭 가로 2버튼 [취소=주황 채움][위험=회색 바탕 빨간 글씨](커뮤니티 전용 변형). */
@Composable
private fun CommunityConfirmFor(confirm: CommunityConfirm?, vm: CommunityRoomViewModel, onDismiss: () -> Unit) {
    val cancel = MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL)
    when (confirm) {
        null -> Unit
        CommunityConfirm.Leave -> CommunityConfirmDialog(
            title = stringResource(R.string.community_leave_title),
            message = stringResource(if (vm.amOwner) R.string.community_leave_owner_desc else R.string.community_leave_desc),
            actions = listOf(cancel, MuyeonDialogAction(stringResource(R.string.community_leave), MuyeonDialogKind.DESTRUCTIVE) { vm.leave() }),
            onDismiss = onDismiss,
        )
        CommunityConfirm.Close -> CommunityConfirmDialog(
            title = stringResource(R.string.community_close_title),
            message = stringResource(R.string.community_close_desc),
            actions = listOf(cancel, MuyeonDialogAction(stringResource(R.string.community_close_room), MuyeonDialogKind.DESTRUCTIVE) { vm.close() }),
            onDismiss = onDismiss,
        )
        is CommunityConfirm.Kick -> CommunityConfirmDialog(
            title = stringResource(R.string.community_kick_title, confirm.member.name),
            message = stringResource(R.string.community_kick_desc),
            actions = listOf(cancel, MuyeonDialogAction(stringResource(R.string.community_kick), MuyeonDialogKind.DESTRUCTIVE) { vm.kick(confirm.member, confirm.onDone) }),
            onDismiss = onDismiss,
        )
        is CommunityConfirm.Delete -> CommunityConfirmDialog(
            title = stringResource(R.string.community_delete_title),
            actions = listOf(cancel, MuyeonDialogAction(stringResource(R.string.community_delete), MuyeonDialogKind.DESTRUCTIVE) { vm.delete(confirm.message) }),
            onDismiss = onDismiss,
        )
    }
}

// ───────── 신고 ─────────

data class CommunityReportTarget(val message: CommunityMessage?)

private val COMMUNITY_REPORT_REASONS = listOf(
    "INAPPROPRIATE" to R.string.community_report_inappropriate,
    "SPAM" to R.string.community_report_spam,
    "FAKE_POSTING" to R.string.community_report_fake_posting,
    "ETC" to R.string.community_report_etc,
)

/** 방·메시지 신고 — 기존 신고 API(POST /reports, CHATROOM | CHAT_MESSAGE). 기타는 상세 필수. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityReportSheet(roomId: Int, message: CommunityMessage?, onDismiss: () -> Unit, api: CommunityChatApi = koinInject()) {
    var reason by rememberSaveable { mutableStateOf("INAPPROPRIATE") }
    var detail by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<CommunityError?>(null) }
    val scope = rememberCoroutineScope()
    val canSubmit = !sending && (reason != "ETC" || detail.isNotBlank())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = MuyeonColors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(if (message == null) R.string.community_report_room else R.string.community_report_message),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MuyeonColors.textHead,
            )
            message?.let { m ->
                Text(
                    CommunityReplyRules.snippet(m.type, m.content, communityReplyLabels()),
                    fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2F2F7)).padding(10.dp),
                )
            }
            Text(stringResource(R.string.community_report_reason), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead)
            COMMUNITY_REPORT_REASONS.forEach { (code, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { reason = code }.padding(vertical = 8.dp).testTag("community.report.$code"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(label), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(18.dp).clip(CircleShape)
                            .background(if (reason == code) MuyeonColors.primary else MuyeonList.ink200),
                        Alignment.Center,
                    ) { if (reason == code) Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White)) }
                }
            }
            Text(stringResource(R.string.community_report_detail), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead)
            BasicTextField(
                value = detail, onValueChange = { detail = it.take(500) },
                textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead),
                cursorBrush = SolidColor(MuyeonColors.primary), minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(12.dp))
                            .background(MuyeonList.ink100).padding(12.dp),
                    ) {
                        if (detail.isEmpty()) Text(stringResource(R.string.community_report_detail_hint), fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.hint)
                        inner()
                    }
                },
            )
            error?.let { Text(it.serverMessage ?: stringResource(CommunityError.textRes(it.code)), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.danger) }
            CommunityPrimaryButton(stringResource(R.string.community_report_submit), enabled = canSubmit, busy = sending, tag = "community.report.submit") {
                sending = true
                error = null
                scope.launch {
                    runCatching {
                        api.report(if (message == null) "CHATROOM" else "CHAT_MESSAGE", message?.id ?: roomId, reason, detail.trim())
                    }.onSuccess { done = true }.onFailure { error = it.asCommunityError() }
                    sending = false
                }
            }
        }
    }
    if (done) {
        // 알림형 — 전체 폭 버튼 하나.
        CommunityConfirmDialog(
            title = stringResource(R.string.community_report_done),
            message = stringResource(R.string.community_report_done_desc),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.common_confirm), MuyeonDialogKind.PRIMARY)),
            onDismiss = { done = false; onDismiss() },
        )
    }
}
