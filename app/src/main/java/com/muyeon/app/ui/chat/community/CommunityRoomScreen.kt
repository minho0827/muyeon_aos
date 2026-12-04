package com.muyeon.app.ui.chat.community

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-04 커뮤니티 방 화면 — iOS `CommunityRoomView.swift`. 1:1 ChatRoomScreen(견적·레슨·상대 1명 전제)과 나눠 둔 단체방 화면.
 *  위: 방 이름·인원·⋯(오른쪽 서랍) / 공지 줄 · 가운데: 말풍선(남의 글은 연속 묶음의 첫 줄만 얼굴·이름) · 아래: 입력.
 *  길게 누르기: 복사 · 공지로 올리기(방장) · 메시지 신고(남의 글) · 삭제(내 글).
 *  내보내짐·방 없어짐은 화면 전체를 막고 [목록으로] 하나만 둔다.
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

private sealed interface CommunityConfirm {
    data object Leave : CommunityConfirm
    data object Close : CommunityConfirm
    data class Kick(val member: CommunityMember, val onDone: () -> Unit) : CommunityConfirm
    data class Delete(val message: CommunityMessage) : CommunityConfirm
}

@Composable
fun CommunityRoomScreen(vm: CommunityRoomViewModel, events: CommunityRoomEvents, onBack: () -> Unit) {
    // AI 버튼 숨김 — 1:1 채팅방(ChatRoomScreen)과 같다. 보내기·캐릭터 고르기와 겹친다.
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms++
        onDispose { com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms = maxOf(0, com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms - 1) }
    }
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var showDrawer by rememberSaveable { mutableStateOf(false) }
    var editSession by rememberSaveable { mutableIntStateOf(0) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<CommunityReportTarget?>(null) }
    var confirm by remember { mutableStateOf<CommunityConfirm?>(null) }
    var failedTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var actionTarget by remember { mutableStateOf<CommunityMessage?>(null) }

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
    vm.toast?.let { t ->
        val text = t.serverMessage ?: stringResource(CommunityError.textRes(t.code))
        LaunchedEffect(t) { Toast.makeText(context, text, Toast.LENGTH_SHORT).show(); vm.consumeToast() }
    }

    Box(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            CommunityRoomHeader(vm, onBack = onBack, onMenu = { focus.clearFocus(); showDrawer = true })
            when (val s = vm.state) {
                CommunityUiState.Loading -> Box(Modifier.fillMaxSize().testTag("community.room.loading"), Alignment.Center) {
                    CircularProgressIndicator(color = MuyeonColors.primary)
                }
                is CommunityUiState.Error -> CommunityErrorView(s.error, onRetry = vm::retry)
                CommunityUiState.Empty, CommunityUiState.Content -> CommunityRoomContent(
                    vm = vm,
                    onLongPress = { actionTarget = it },
                    onFailedTap = { failedTarget = it },
                )
            }
        }

        CommunityDrawerOverlay(
            visible = showDrawer && vm.room != null,
            vm = vm,
            onClose = { showDrawer = false },
            onAction = { a ->
                when (a) {
                    CommunityDrawerAction.Report -> { showDrawer = false; report = CommunityReportTarget(null) }
                    CommunityDrawerAction.Edit -> { showDrawer = false; editSession++; showEdit = true }
                    CommunityDrawerAction.Close -> confirm = CommunityConfirm.Close
                    CommunityDrawerAction.Leave -> confirm = CommunityConfirm.Leave
                    is CommunityDrawerAction.Kick -> confirm = CommunityConfirm.Kick(a.member, a.onDone)
                }
            },
        )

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
            message = m, mine = vm.isMine(m), amOwner = vm.amOwner,
            onDismiss = { actionTarget = null },
            onSetNotice = { vm.setNotice(m) },
            onReport = { report = CommunityReportTarget(m) },
            onDelete = { confirm = CommunityConfirm.Delete(m) },
        )
    }
    report?.let { t -> CommunityReportSheet(vm.roomId, t.message, onDismiss = { report = null }) }

    CommunityConfirmDialog(confirm, vm, onDismiss = { confirm = null })
    failedTarget?.let { m ->
        MuyeonDialog(
            title = stringResource(R.string.community_failed_title),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.community_resend), MuyeonDialogKind.PRIMARY) { vm.resend(m) },
                MuyeonDialogAction(stringResource(R.string.community_delete), MuyeonDialogKind.DESTRUCTIVE) { vm.discard(m) },
                MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
            ),
            onDismiss = { failedTarget = null },
        )
    }
}

// ───────── 위 ─────────

@Composable
private fun CommunityRoomHeader(vm: CommunityRoomViewModel, onBack: () -> Unit, onMenu: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onBack).testTag("community.room.back"), Alignment.Center) { CommunityBackIcon() }
            Text(
                vm.room?.name ?: vm.title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            vm.room?.let {
                Text("${it.memberCount}", fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub, modifier = Modifier.padding(start = 4.dp))
            }
            if (vm.muted) {
                Icon(painterResource(R.drawable.ic_chat_bell_off), null, tint = MuyeonColors.textSub, modifier = Modifier.padding(start = 4.dp).size(13.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).clickable(enabled = vm.room != null, onClick = onMenu).testTag("community.room.menu"),
                Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_chat_more), stringResource(R.string.community_menu), tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = MuyeonList.ink200)
    }
}

// ───────── 가운데 ─────────

@Composable
private fun CommunityRoomContent(vm: CommunityRoomViewModel, onLongPress: (CommunityMessage) -> Unit, onFailedTap: (CommunityMessage) -> Unit) {
    val context = LocalContext.current
    val prefs = remember(vm.roomId) { context.getSharedPreferences("community_chat", Context.MODE_PRIVATE) }
    var hiddenNoticeId by remember(vm.roomId) { mutableIntStateOf(prefs.getInt("hiddenNotice.${vm.roomId}", 0)) }
    var noticeExpanded by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        vm.room?.notice?.takeIf { it.id != hiddenNoticeId }?.let { n ->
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
        CommunityMessageList(vm, Modifier.weight(1f), onLongPress, onFailedTap)
        CommunityInputBar(vm)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CommunityMessageList(
    vm: CommunityRoomViewModel,
    modifier: Modifier,
    onLongPress: (CommunityMessage) -> Unit,
    onFailedTap: (CommunityMessage) -> Unit,
) {
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // 아래에서 위로 쌓는다(reverseLayout) — 맨 아래 = 0번. 새 글·내 글이면 바닥으로.
    val reversed = vm.messages.asReversed()
    LaunchedEffect(vm.bottomTick) { if (reversed.isNotEmpty()) listState.animateScrollToItem(0) }
    // 맨 위(이전 글) 근처면 더 읽기.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 5
        }.distinctUntilChanged().collect { near -> if (near) vm.loadOlder() }
    }

    LazyColumn(
        modifier.fillMaxWidth().background(Color(0xFFF7F7F8))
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
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        itemsIndexed(reversed, key = { _, m -> m.id }) { i, m ->
            val prev = reversed.getOrNull(i + 1)
            CommunityMessageRow(
                message = m,
                mine = vm.isMine(m),
                showsHead = CommunityMessageMerge.showsHead(prev, m),
                failed = m.id in vm.failedIds,
                sending = m.isPending && m.id !in vm.failedIds,
                onLongPress = { onLongPress(m) },
                onFailedTap = { onFailedTap(m) },
            )
        }
        if (vm.hasOlder) item(key = "older") {
            Box(Modifier.fillMaxWidth().padding(10.dp), Alignment.Center) {
                CircularProgressIndicator(Modifier.size(20.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
            }
        }
    }
    // 키보드가 올라오면 바닥을 보이게(입력칸이 가리지 않게).
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) { if (imeVisible && reversed.isNotEmpty()) listState.scrollToItem(0) }
}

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
) {
    if (message.isSystem) {
        // 여러 줄일 수 있어 알약이 아니라 둥근 사각형.
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) {
            Text(
                message.content, fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 17.sp,
                color = MuyeonColors.textSub, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEDF0))
                    .padding(horizontal = 12.dp, vertical = 6.dp).testTag("community.system"),
            )
        }
        return
    }
    val canAct = !message.deleted && !message.blocked && !message.isPending
    val bubbleMod = Modifier.combinedClickable(onClick = {}, onLongClick = if (canAct) onLongPress else null)
    if (mine) {
        Row(
            Modifier.fillMaxWidth().padding(top = if (showsHead) 8.dp else 2.dp, start = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (failed) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(Color(0xFFFF3B30)).clickable(onClick = onFailedTap).testTag("community.failed"),
                    Alignment.Center,
                ) { Text("!", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White) }
            } else {
                CommunityMessageTime(message.createdAt)
            }
            Box(Modifier.weight(1f, fill = false)) {
                CommunityBubble(message, mine = true, modifier = bubbleMod, dim = sending)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = if (showsHead) 10.dp else 2.dp, end = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showsHead) CommunityAvatar(message.sender, 36.dp, stringResource(R.string.community_unknown_member)) else Spacer(Modifier.width(36.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showsHead) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            message.sender?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_unknown_member),
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = MuyeonColors.textSub,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        if (message.sender?.isOwner == true) CommunityTag(stringResource(R.string.community_owner), MuyeonColors.primary)
                    }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f, fill = false)) { CommunityBubble(message, mine = false, modifier = bubbleMod, dim = false) }
                    CommunityMessageTime(message.createdAt)
                }
            }
        }
    }
}

@Composable
private fun CommunityBubble(message: CommunityMessage, mine: Boolean, modifier: Modifier, dim: Boolean) {
    val quiet = message.deleted || message.blocked || message.hidden
    val body = when {
        message.deleted -> stringResource(R.string.community_msg_deleted)
        message.blocked -> stringResource(R.string.community_msg_blocked)
        message.type == "IMAGE" && !message.hidden -> stringResource(R.string.community_msg_image)
        else -> message.content
    }
    val shape = if (mine) RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp) else RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)
    val fg = when {
        quiet -> if (mine) Color.White.copy(alpha = 0.8f) else MuyeonColors.textSub
        mine -> Color.White
        else -> MuyeonColors.textHead
    }
    Column(
        Modifier.clip(shape).background(if (mine) MuyeonColors.primary.copy(alpha = if (dim) 0.6f else 1f) else Color.White)
            .then(modifier).padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(if (mine) "community.bubble.mine" else "community.bubble.other"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val rn = message.replyName
        val rc = message.replyContent
        if (rn != null && rc != null && !quiet) {
            Text(
                rn + "\n" + rc, fontFamily = customFontFamily, fontSize = 12.sp,
                color = if (mine) Color.White.copy(alpha = 0.8f) else MuyeonColors.textSub, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            body, fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp, color = fg,
            fontStyle = if (quiet) FontStyle.Italic else FontStyle.Normal,
        )
    }
}

@Composable
private fun CommunityMessageTime(iso: String?) {
    Text(communityClock(iso), fontFamily = customFontFamily, fontSize = 10.sp, color = MuyeonColors.textSub, maxLines = 1)
}

/** "오후 3:04" — 기기 언어 기준 오전/오후. */
fun communityClock(iso: String?): String {
    val t = QuoteUi.parseDate(iso) ?: return ""
    return java.text.SimpleDateFormat("a h:mm", java.util.Locale.getDefault()).format(java.util.Date(t))
}

// ───────── 아래 ─────────

@Composable
private fun CommunityInputBar(vm: CommunityRoomViewModel) {
    val enabled = vm.removedReason == null && vm.room != null
    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicTextField(
            value = vm.input,
            onValueChange = { vm.input = it },
            enabled = enabled,
            maxLines = 4,
            textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead),
            cursorBrush = SolidColor(MuyeonColors.primary),
            modifier = Modifier.weight(1f).testTag("community.input"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF2F2F7))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (vm.input.isEmpty()) Text(stringResource(R.string.community_input_hint), fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.hint)
                    inner()
                }
            },
        )
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (vm.canSend) MuyeonColors.primary else Color(0xFFF2F2F7))
                .clickable(enabled = vm.canSend, onClick = vm::send).testTag("community.send"),
            Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_paper_plane), stringResource(R.string.community_send),
                tint = if (vm.canSend) Color.White else MuyeonColors.hint, modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ───────── 공지 ─────────

/** 방 상단 공지 — 한 줄, 누르면 펼침(접어 두기 · 공지 내리기(방장)). */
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
            .clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 10.dp).testTag("community.notice"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.ic_menu_notice), null, tint = MuyeonColors.primary, modifier = Modifier.size(18.dp))
            Text(
                notice.content, fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textHead,
                maxLines = if (expanded) 8 else 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_web_arrow), null, tint = MuyeonColors.textSub,
                modifier = Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
            )
        }
        if (expanded) {
            notice.sender?.name?.takeIf { it.isNotBlank() }?.let {
                Text(stringResource(R.string.community_notice_by, it), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CommunityNoticeButton(stringResource(R.string.community_notice_hide), MuyeonColors.textHead, Modifier.weight(1f), onHide)
                if (canManage) CommunityNoticeButton(stringResource(R.string.community_notice_clear), MuyeonColors.primary, Modifier.weight(1f), onClear)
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

@Composable
private fun CommunityConfirmDialog(confirm: CommunityConfirm?, vm: CommunityRoomViewModel, onDismiss: () -> Unit) {
    val cancel = MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL)
    when (confirm) {
        null -> Unit
        CommunityConfirm.Leave -> MuyeonDialog(
            title = stringResource(R.string.community_leave_title),
            message = stringResource(if (vm.amOwner) R.string.community_leave_owner_desc else R.string.community_leave_desc),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.community_leave), MuyeonDialogKind.DESTRUCTIVE) { vm.leave() }, cancel),
            onDismiss = onDismiss,
        )
        CommunityConfirm.Close -> MuyeonDialog(
            title = stringResource(R.string.community_close_title),
            message = stringResource(R.string.community_close_desc),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.community_close_room), MuyeonDialogKind.DESTRUCTIVE) { vm.close() }, cancel),
            onDismiss = onDismiss,
        )
        is CommunityConfirm.Kick -> MuyeonDialog(
            title = stringResource(R.string.community_kick_title, confirm.member.name),
            message = stringResource(R.string.community_kick_desc),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.community_kick), MuyeonDialogKind.DESTRUCTIVE) { vm.kick(confirm.member, confirm.onDone) }, cancel),
            onDismiss = onDismiss,
        )
        is CommunityConfirm.Delete -> MuyeonDialog(
            title = stringResource(R.string.community_delete_title),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.community_delete), MuyeonDialogKind.DESTRUCTIVE) { vm.delete(confirm.message) }, cancel),
            onDismiss = onDismiss,
        )
    }
}

/** 길게 누르기 메뉴 — 복사 · 공지로 올리기(방장) · 메시지 신고(남의 글) · 삭제(내 글). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommunityMessageActionSheet(
    message: CommunityMessage,
    mine: Boolean,
    amOwner: Boolean,
    onDismiss: () -> Unit,
    onSetNotice: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close: (() -> Unit) -> Unit = { then -> scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss(); then() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MuyeonColors.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            if (!message.hidden) {
                CommunitySheetRow(stringResource(R.string.community_copy), MuyeonColors.textHead, "community.action.copy") {
                    close { clipboard.setText(AnnotatedString(message.content)) }
                }
            }
            if (amOwner && !message.hidden) {
                CommunitySheetRow(stringResource(R.string.community_set_notice), MuyeonColors.textHead, "community.action.notice") { close(onSetNotice) }
            }
            if (!mine) {
                CommunitySheetRow(stringResource(R.string.community_report_message), MuyeonColors.textHead, "community.action.report") { close(onReport) }
            } else {
                CommunitySheetRow(stringResource(R.string.community_delete), Color(0xFFFF3B30), "community.action.delete") { close(onDelete) }
            }
        }
    }
}

@Composable
private fun CommunitySheetRow(title: String, color: Color, tag: String, onClick: () -> Unit) {
    Text(
        title, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = color,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 15.dp).testTag(tag),
    )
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
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                    if (m.type == "IMAGE") stringResource(R.string.community_msg_image) else m.content,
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
        MuyeonDialog(
            title = stringResource(R.string.community_report_done),
            message = stringResource(R.string.community_report_done_desc),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.common_confirm), MuyeonDialogKind.PRIMARY)),
            onDismiss = { done = false; onDismiss() },
        )
    }
}
