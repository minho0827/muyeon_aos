package com.muyeon.app.ui.chat.community.poll

import com.muyeon.app.ui.common.fadeAlpha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.chat.socket.ChatEvent
import com.muyeon.app.chat.socket.ChatEventBus
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.community.CommunityAvatar
import com.muyeon.app.ui.chat.community.CommunityChatApi
import com.muyeon.app.ui.chat.community.CommunityConfirmDialog
import com.muyeon.app.ui.chat.community.CommunityError
import com.muyeon.app.ui.chat.community.CommunityErrorView
import com.muyeon.app.ui.chat.community.CommunityListStateHost
import com.muyeon.app.ui.chat.community.CommunityListUiState
import com.muyeon.app.ui.chat.community.CommunityMember
import com.muyeon.app.ui.chat.community.CommunityUiState
import com.muyeon.app.ui.chat.community.asCommunityError
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ★ 2026-12-05 투표 상세(PACERA PollDetailScreen) — ✕ / 투표 / ⋯(마감·공지로 올리기) · 마감 띠 · 머리(여러 개 고르기·제목·만든 사람·n명 참여) ·
 *  항목 목록(체크 원 22 · 사진 44 · 이름 16 Bold · 비율 막대 · "29% · 2명") · 항목 추가 · 아래 [투표하기 / 다시 투표하기 / 마감된 투표].
 *  투표 댓글은 이번에 넣지 않는다(계획 — 채팅으로 대신). 투표한 사람은 방 안 모습(memberView)으로만.
 */
class CommunityPollDetailViewModel(val roomId: Int, val pollId: Int, private val api: CommunityChatApi) : ViewModel() {
    var state by mutableStateOf<CommunityUiState>(CommunityUiState.Loading)
        private set
    var poll by mutableStateOf<CommunityPoll?>(null)
        private set
    var picked by mutableStateOf<Set<Int>>(emptySet())
        private set
    var editing by mutableStateOf(false)
        private set
    /** 보내는 중(투표·추가·마감·공지) — 연타 막기. */
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<CommunityError?>(null)
        private set
    var voters by mutableStateOf<CommunityListUiState<CommunityMember>>(CommunityListUiState.Loading)
        private set
    var votersOption by mutableStateOf<CommunityPollOption?>(null)
        private set

    init {
        viewModelScope.launch {
            ChatEventBus.events.collect { e ->
                if (e is ChatEvent.CommunityPollUpdated && e.roomId == roomId && e.poll.id == pollId) {
                    poll = CommunityPollRules.mergeBroadcast(poll, e.poll)
                }
            }
        }
    }

    fun load() {
        if (poll == null) state = CommunityUiState.Loading
        viewModelScope.launch {
            runCatching { api.poll(roomId, pollId) }
                .onSuccess { p -> poll = p; picked = p.myOptionIds.toSet(); state = CommunityUiState.Content }
                .onFailure { if (poll == null) state = CommunityUiState.Error(it.asCommunityError()) }
        }
    }

    fun retry() { state = CommunityUiState.Loading; load() }

    fun toggle(id: Int) {
        val p = poll ?: return
        if (!CommunityPollRules.canPick(p, editing)) return
        picked = CommunityPollRules.toggle(picked, id, p.multiple)
    }

    /** 아래 큰 버튼 — 다시 투표하기는 고치기로, 투표하기는 저장. 저장되면 [onVoted](내 표). */
    fun primary(onVoted: (CommunityPoll) -> Unit) {
        val p = poll ?: return
        when (CommunityPollRules.primary(p, editing)) {
            CommunityPollRules.Primary.REVOTE -> { editing = true; picked = p.myOptionIds.toSet() }
            CommunityPollRules.Primary.CLOSED -> Unit
            CommunityPollRules.Primary.VOTE -> run({ api.vote(roomId, pollId, picked) }) { fresh ->
                // 서버가 내 표를 안 실어 와도 고른 대로 둔다.
                val mine = fresh.myOptionIds.ifEmpty { picked.toList() }
                val next = fresh.copy(myOptionIds = mine)
                poll = next; picked = mine.toSet(); editing = false
                onVoted(next)
            }
        }
    }

    fun addText(text: String) {
        val t = text.trim().take(CommunityPollRules.OPTION_TEXT_MAX)
        if (t.isEmpty()) return
        run({ api.addPollOption(roomId, pollId, JSONObject().put("text", t)) }) { keepMine(it) }
    }

    fun addDate(key: String) = run({ api.addPollOption(roomId, pollId, JSONObject().put("date", key)) }) { keepMine(it) }

    fun close() = run({ api.closePoll(roomId, pollId) }) { keepMine(it) }

    fun setNotice(onDone: () -> Unit) {
        val mid = poll?.messageId ?: return
        run({ api.setNotice(roomId, mid); poll!! }) { onDone() }
    }

    fun openVoters(o: CommunityPollOption) {
        votersOption = o
        voters = CommunityListUiState.Loading
        viewModelScope.launch {
            runCatching { api.pollVoters(roomId, pollId, o.id) }
                .onSuccess { voters = if (it.isEmpty()) CommunityListUiState.Empty else CommunityListUiState.Content(it) }
                .onFailure { voters = CommunityListUiState.Error(it.asCommunityError()) }
        }
    }

    fun closeVoters() { votersOption = null }

    fun consumeError() { error = null }

    private fun keepMine(fresh: CommunityPoll) {
        poll = fresh.copy(myOptionIds = fresh.myOptionIds.ifEmpty { poll?.myOptionIds.orEmpty() })
    }

    private fun run(work: suspend () -> CommunityPoll, onOk: (CommunityPoll) -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            runCatching { work() }.onSuccess(onOk).onFailure { error = it.asCommunityError() }
            busy = false
        }
    }
}

@Composable
fun CommunityPollDetailScreen(
    vm: CommunityPollDetailViewModel,
    amOwner: Boolean,
    onClose: () -> Unit,
    onVoted: (CommunityPoll) -> Unit,
) {
    LaunchedEffect(Unit) { vm.load() }
    BackHandler(onBack = onClose)
    var confirmClose by remember { mutableStateOf(false) }
    val failText = vm.error?.let {
        // 서버 사유(마감됨·중복 항목·마감 권한 등)는 앱 문구로, 그 밖은 서버 문구 또는 "투표를 처리하지 못했어요".
        if (it.code in CommunityError.KNOWN) stringResource(CommunityError.textRes(it.code))
        else it.serverMessage ?: stringResource(R.string.community_poll_failed)
    }
    Column(Modifier.fillMaxSize().background(MuyeonColors.surface).imePadding().testTag("community.pollDetail")) {
        PollTopBar(vm.poll, amOwner, vm.busy, onClose, onClosePoll = { confirmClose = true }, onNotice = { vm.setNotice(onClose) })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val s = vm.state) {
                CommunityUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = MuyeonColors.primary, strokeWidth = 2.5.dp)
                }
                is CommunityUiState.Error -> CommunityErrorView(s.error, vm::retry)
                CommunityUiState.Empty -> Unit
                CommunityUiState.Content -> vm.poll?.let { p -> PollBody(p, vm) }
            }
        }
        failText?.let {
            Text(
                it, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.danger, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable(onClick = vm::consumeError).padding(8.dp).testTag("community.poll.error"),
            )
        }
        vm.poll?.let { p -> PollBottomBar(p, vm.editing, vm.picked.isNotEmpty(), vm.busy) { vm.primary(onVoted) } }
    }
    if (confirmClose) {
        CommunityConfirmDialog(
            title = stringResource(R.string.community_poll_close_title),
            message = stringResource(R.string.community_poll_close_desc),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
                MuyeonDialogAction(stringResource(R.string.community_poll_close), MuyeonDialogKind.DESTRUCTIVE) { vm.close() },
            ),
            onDismiss = { confirmClose = false },
        )
    }
    vm.votersOption?.let { o -> PollVotersSheet(o, vm.poll?.kind ?: CommunityPollKind.TEXT, vm.voters, onRetry = { vm.openVoters(o) }, onDismiss = vm::closeVoters) }
}

@Composable
private fun PollTopBar(poll: CommunityPoll?, amOwner: Boolean, busy: Boolean, onClose: () -> Unit, onClosePoll: () -> Unit, onNotice: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val canClose = poll != null && poll.canClose && !poll.closed
    val canNotice = poll != null && amOwner && poll.messageId != null
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clickable(onClick = onClose).testTag("community.pollDetail.close"), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
        }
        Text(
            stringResource(R.string.community_poll_title), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
            color = MuyeonColors.textHead, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
        )
        Box(Modifier.size(44.dp).fadeAlpha(if (canClose || canNotice) 1f else 0f)) {
            Box(
                Modifier.fillMaxSize().clickable(enabled = (canClose || canNotice) && !busy) { menu = true }.testTag("community.pollDetail.menu"),
                Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_chat_more), stringResource(R.string.community_poll_menu), tint = MuyeonColors.textHead, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = MuyeonColors.surface) {
                if (canNotice) DropdownMenuItem(
                    text = { Text(stringResource(R.string.community_poll_set_notice), fontFamily = customFontFamily, fontSize = 15.sp) },
                    onClick = { menu = false; onNotice() },
                )
                if (canClose) DropdownMenuItem(
                    text = { Text(stringResource(R.string.community_poll_close), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.danger) },
                    onClick = { menu = false; onClosePoll() },
                )
            }
        }
    }
}

@Composable
private fun PollBody(p: CommunityPoll, vm: CommunityPollDetailViewModel) {
    val total = CommunityPollRules.totalVotes(p)
    val showResult = CommunityPollRules.showsResult(p)
    val canPick = CommunityPollRules.canPick(p, vm.editing)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PollEndsBanner(p)
        PollHeader(p)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            p.options.forEach { o ->
                PollOptionRow(
                    option = o, kind = p.kind, selected = o.id in vm.picked,
                    percent = CommunityPollRules.percent(o.voteCount, total), showResult = showResult, enabled = canPick && !vm.busy,
                    onTap = { vm.toggle(o.id) }, onCount = { vm.openVoters(o) },
                )
            }
            if (CommunityPollRules.canAddOption(p) && p.kind != CommunityPollKind.IMAGE && p.options.size < CommunityPollRules.OPTIONS_MAX) {
                PollAddOptionRow(p.kind, vm.busy, onText = vm::addText, onDate = vm::addDate)
            }
        }
    }
}

@Composable
private fun PollEndsBanner(p: CommunityPoll) {
    val text = if (p.closed) stringResource(R.string.community_poll_closed_banner) else pollRemainingText(p) ?: return
    Text(
        text, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().background(MuyeonColors.groupedBg).padding(vertical = 10.dp).testTag("community.poll.banner"),
    )
}

@Composable
private fun PollHeader(p: CommunityPoll) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (p.multiple) Text(stringResource(R.string.community_poll_multiple), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub)
        Text(p.question, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = MuyeonColors.textHead, textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            p.creator?.let { CommunityAvatar(it, 20.dp, stringResource(R.string.community_unknown_member)) }
            Text(
                listOfNotNull(p.creator?.name?.ifBlank { null }, stringResource(R.string.community_poll_participants, p.voterCount)).joinToString(" · "),
                fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub,
            )
        }
    }
}

/** 항목 한 줄(PACERA PollOptionRow) — 높이 52 · 체크 원 22 · 모서리 14 · 고르면 진한 테두리 · 결과 막대(내 표 = 주색 옅게, 남의 표 = 회색). */
@Composable
private fun PollOptionRow(
    option: CommunityPollOption,
    kind: CommunityPollKind,
    selected: Boolean,
    percent: Int,
    showResult: Boolean,
    enabled: Boolean,
    onTap: () -> Unit,
    onCount: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) MuyeonColors.textHead else MuyeonColors.border, shape)
            .clickable(enabled = enabled, onClick = onTap).testTag("community.poll.option.${option.id}"),
    ) {
        if (showResult) {
            Box(
                Modifier.matchParentSize().padding(end = 0.dp),
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(percent.coerceIn(0, 100) / 100f)
                        .background(if (selected) MuyeonColors.primary.copy(alpha = 0.3f) else MuyeonColors.groupedBg),
                )
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PollCheckCircle(selected)
            if (kind == CommunityPollKind.IMAGE) {
                AsyncImage(
                    QuoteUi.imageUrl(option.imageUrl), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(MuyeonColors.groupedBg),
                )
            }
            Text(
                pollOptionLabel(option, kind), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                color = MuyeonColors.textHead, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            // 결과 글은 늘 자리를 잡고 투표 전엔 안 보이게만(이름 줄바꿈이 바뀌지 않게). 누르면 투표한 사람.
            Text(
                stringResource(R.string.community_poll_option_count, percent, option.voteCount),
                fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.textSub,
                modifier = Modifier.fadeAlpha(if (showResult) 1f else 0f).clickable(enabled = showResult && option.voteCount > 0, onClick = onCount)
                    .testTag("community.poll.count.${option.id}"),
            )
        }
    }
}

@Composable
private fun PollCheckCircle(on: Boolean) {
    Box(
        Modifier.size(22.dp).clip(CircleShape).background(if (on) MuyeonColors.primary else MuyeonColors.groupedBg)
            .border(1.5.dp, if (on) MuyeonColors.primary else MuyeonColors.hint, CircleShape),
        Alignment.Center,
    ) {
        Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.fadeAlpha(if (on) 1f else 0f))
    }
}

/** 항목 추가 — 글 투표는 입력칸 + [추가], 날짜 투표는 날짜 고르기. */
@Composable
private fun PollAddOptionRow(kind: CommunityPollKind, busy: Boolean, onText: (String) -> Unit, onDate: (String) -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).border(1.dp, MuyeonColors.border, shape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (kind == CommunityPollKind.DATE) {
            Text(
                "+ " + stringResource(R.string.community_poll_date_add), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textSub,
                modifier = Modifier.weight(1f).clickable(enabled = !busy) { showPollDatePicker(context, System.currentTimeMillis(), null) { onDate(it) } }
                    .padding(vertical = 14.dp).testTag("community.poll.addDate"),
            )
        } else {
            BasicTextField(
                value = text, onValueChange = { text = it.take(CommunityPollRules.OPTION_TEXT_MAX) }, singleLine = true,
                textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead),
                cursorBrush = SolidColor(MuyeonColors.primary),
                modifier = Modifier.weight(1f).padding(vertical = 14.dp).testTag("community.poll.addField"),
                decorationBox = { inner ->
                    Box { if (text.isEmpty()) Text(stringResource(R.string.community_poll_add_hint), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.hint); inner() }
                },
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.community_poll_add), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                color = if (text.isNotBlank() && !busy) MuyeonColors.primary else MuyeonColors.hint,
                modifier = Modifier.clickable(enabled = text.isNotBlank() && !busy) { onText(text); text = "" }.padding(8.dp).testTag("community.poll.addSubmit"),
            )
        }
    }
}

/** 아래 고정 — 주 버튼(투표하기 강조 / 다시 투표하기 회색 / 마감된 투표 꺼짐). 투표 댓글 칸은 이번에 없다. */
@Composable
private fun PollBottomBar(p: CommunityPoll, editing: Boolean, hasPick: Boolean, busy: Boolean, onPrimary: () -> Unit) {
    val action = CommunityPollRules.primary(p, editing)
    val enabled = when (action) {
        CommunityPollRules.Primary.VOTE -> hasPick && !busy
        CommunityPollRules.Primary.REVOTE -> !busy
        CommunityPollRules.Primary.CLOSED -> false
    }
    val bg = when (action) {
        CommunityPollRules.Primary.VOTE -> if (enabled || busy) MuyeonColors.primary else MuyeonColors.primary.copy(alpha = 0.4f)
        else -> MuyeonColors.groupedBg
    }
    val fg = when (action) {
        CommunityPollRules.Primary.VOTE -> Color.White
        CommunityPollRules.Primary.REVOTE -> MuyeonColors.textHead
        CommunityPollRules.Primary.CLOSED -> MuyeonColors.hint
    }
    Column(Modifier.fillMaxWidth().background(MuyeonColors.surface).navigationBarsPadding()) {
        HorizontalDivider(color = MuyeonColors.border)
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(46.dp).clip(RoundedCornerShape(8.dp)).background(bg)
                .clickable(enabled = enabled, onClick = onPrimary).testTag("community.poll.primary"),
            Alignment.Center,
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.dp)
            else Text(
                stringResource(
                    when (action) {
                        CommunityPollRules.Primary.VOTE -> R.string.community_poll_vote
                        CommunityPollRules.Primary.REVOTE -> R.string.community_poll_revote
                        CommunityPollRules.Primary.CLOSED -> R.string.community_poll_closed_button
                    },
                ),
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = fg,
            )
        }
    }
}

/** 투표한 사람(항목 하나) — 방 안 모습만(익명은 캐릭터 얼굴·익명 이름). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PollVotersSheet(
    option: CommunityPollOption,
    kind: CommunityPollKind,
    state: CommunityListUiState<CommunityMember>,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = MuyeonColors.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp).testTag("community.poll.voters")) {
            Text(
                stringResource(R.string.community_poll_voters_title) + " · " + pollOptionLabel(option, kind),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Box(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)) {
                CommunityListStateHost(state, stringResource(R.string.community_poll_voters_empty), onRetry) { members ->
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        members.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CommunityAvatar(m, 36.dp, stringResource(R.string.community_unknown_member))
                                Text(
                                    m.name.ifBlank { stringResource(R.string.community_unknown_member) }, fontFamily = customFontFamily,
                                    fontSize = 15.sp, color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 날짜 고르기(시스템 달력) — 오늘부터. [maxMs] 가 있으면 그날까지. 고른 날은 "YYYY-MM-DD". */
fun showPollDatePicker(context: android.content.Context, minMs: Long, maxMs: Long?, onPick: (String) -> Unit) {
    val c = java.util.Calendar.getInstance()
    android.app.DatePickerDialog(context, { _, y, m, d ->
        onPick(String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m + 1, d))
    }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).apply {
        datePicker.minDate = minMs - 1000
        maxMs?.let { datePicker.maxDate = it }
    }.show()
}
