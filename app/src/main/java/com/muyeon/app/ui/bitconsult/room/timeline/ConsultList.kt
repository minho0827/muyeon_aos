package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.room.ConsultRow
import com.muyeon.app.ui.bitconsult.room.ConsultTimeline
import com.muyeon.app.ui.bitconsult.room.LocalState
import com.muyeon.app.ui.bitconsult.room.RoomUiState
import com.muyeon.app.ui.bitconsult.room.RowGap
import com.muyeon.app.ui.bitconsult.room.TimelineEntry
import com.muyeon.app.ui.bitconsult.room.items.ChoiceItemView
import com.muyeon.app.ui.bitconsult.room.items.ClosedItemView
import com.muyeon.app.ui.bitconsult.room.items.FailedItemView
import com.muyeon.app.ui.bitconsult.room.items.PeopleItemView
import com.muyeon.app.ui.bitconsult.room.items.PoseItemView
import com.muyeon.app.ui.bitconsult.room.items.SafetyItemView
import com.muyeon.app.ui.bitconsult.room.items.SendingItemView
import com.muyeon.app.ui.bitconsult.room.items.SummaryItemView
import com.muyeon.app.ui.bitconsult.room.items.TextItemView
import com.muyeon.app.ui.bitconsult.room.items.UserItemView
import kotlinx.coroutines.launch

/** 대화 줄이 부르는 동작. */
class ConsultListActions(
    val onChip: (ConsultChip) -> Unit,
    val onChoose: (ConsultItem.Choice, ConsultChip) -> Unit,
    val onResend: (String) -> Unit,
    val onResume: () -> Unit,
    val onEdit: (ConsultItem.Summary) -> Unit,
    val onAdd: (ConsultItem.Summary) -> Unit,
    val onPerson: (ConsultPerson) -> Unit,
    val onRate: (ConsultItem.Text, Rating) -> Unit,
)

/**
 * 대화 목록 — 아래에서 위로 쌓는다(키보드가 올라와도 마지막 줄이 입력칸 위에 남는다). 짧으면 위에서부터.
 *   맨 아래에 있으면 새 줄을 따라가고, 손으로 올려 보는 중이면 따라가지 않고 [맨 아래로] · 새 글 알약을 띄운다. 내가 보내면 늘 맨 아래로.
 */
@Composable
fun ConsultList(state: RoomUiState.Content, actions: ConsultListActions, topPadding: Dp, bottomPadding: Dp, typing: Boolean) {
    val entries = remember(state) { ConsultTimeline.entries(state) }
    val reversed = remember(entries) { entries.asReversed() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val nearPx = with(LocalDensity.current) { NEAR_BOTTOM.toPx() }
    val atBottom by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= nearPx } }
    var dragging by remember { mutableStateOf(false) }
    var stick by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect {
            when (it) {
                is DragInteraction.Start -> dragging = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> dragging = false
            }
        }
    }
    LaunchedEffect(list) {
        snapshotFlow { atBottom to dragging }.collect { (bottom, drag) -> if (bottom) stick = true else if (drag) stick = false }
    }

    val lastRow = state.rows.lastOrNull()
    val sendingKey = (lastRow as? ConsultRow.Local)?.takeIf { it.state == LocalState.SENDING }?.key
    LaunchedEffect(sendingKey) { if (sendingKey != null) stick = true }
    // ★ 12-26 입력칸을 눌러 키보드가 올라오면 위를 보고 있었어도 맨 아래로 — 고를 칩이 입력칸 바로 위에 보인다.
    LaunchedEffect(typing) { if (typing) { stick = true; list.scrollToItem(0) } }
    LaunchedEffect(entries.last().key, entries.size, sendingKey) { if (stick) list.animateScrollToItem(0) }
    // 맨 아래에서 마지막으로 본 줄 — 그 뒤에 온 비트 글이 있으면 알약.
    var seenKey by rememberSaveable { mutableStateOf(lastRow?.key) }
    LaunchedEffect(stick, lastRow?.key) { if (stick) seenKey = lastRow?.key }
    val preview = remember(state.rows, seenKey, stick) {
        if (stick || lastRow?.key == seenKey) null else state.rows.takeLastWhile { it.key != seenKey }.asReversed().firstNotNullOfOrNull(ConsultTimeline::preview)
    }

    val appeared = remember { entries.mapTo(HashSet()) { it.key } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val userMax = minOf(USER_MAX, (maxWidth - SIDE * 2) * USER_FRACTION)
        LazyColumn(
            state = list, reverseLayout = true, verticalArrangement = Arrangement.Top,
            contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding, start = SIDE, end = SIDE),
            modifier = Modifier.fillMaxSize().testTag(ConsultTags.LIST),
        ) {
            items(reversed, key = { it.key }, contentType = { it::class }) { entry ->
                AppearOnce(entry.key, appeared) { EntryView(entry, state, userMax, actions) }
            }
        }
        val jump: () -> Unit = { stick = true; scope.launch { list.animateScrollToItem(0) } }
        val place = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding - 8.dp)
        if (preview != null) NewMessagePill(preview, jump, place) else if (!stick) JumpButton(jump, place)
    }
}

/** 목록 칸 하나 — 종류마다 만든 컴포넌트를 고르기만. */
@Composable
private fun EntryView(entry: TimelineEntry, state: RoomUiState.Content, userMax: Dp, actions: ConsultListActions) {
    when (entry) {
        is TimelineEntry.Date -> DateLine(entry.at)
        is TimelineEntry.Row -> Box(Modifier.fillMaxWidth().padding(top = entry.gap.dp())) { RowView(entry.row, state, userMax, actions) }
        is TimelineEntry.Typing -> Box(Modifier.padding(top = RowGap.SWITCH.dp())) { TypingView(entry.steps) }
        is TimelineEntry.Chips -> Box(Modifier.padding(top = CHIPS_GAP)) { ReplyChips(entry.chips, actions.onChip) }
        TimelineEntry.Resume -> Box(Modifier.padding(top = CHIPS_GAP)) { ResumeChip(actions.onResume) }
    }
}

@Composable
private fun RowView(row: ConsultRow, state: RoomUiState.Content, userMax: Dp, actions: ConsultListActions) {
    when (row) {
        is ConsultRow.Local -> when (row.state) {
            LocalState.SENDING -> SendingItemView(row.text, userMax)
            LocalState.FAILED -> FailedItemView(row.text, userMax, enabled = !state.busy) { actions.onResend(row.key) }
            LocalState.CLOSED -> ClosedItemView(row.text, row.notice, userMax)
        }
        is ConsultRow.Server -> ItemView(row, state, userMax, actions)
    }
}

/** 서버 칸 — type 마다 컴포넌트 하나. */
@Composable
private fun ItemView(row: ConsultRow.Server, state: RoomUiState.Content, userMax: Dp, actions: ConsultListActions) {
    when (val item = row.item) {
        is ConsultItem.User -> UserItemView(item, userMax, justRead = row.key == state.readKey)
        is ConsultItem.Text -> TextItemView(item) { actions.onRate(item, it) }
        is ConsultItem.Choice -> ChoiceItemView(item, enabled = !state.busy) { actions.onChoose(item, it) }
        is ConsultItem.Safety -> SafetyItemView(item)
        is ConsultItem.Summary -> SummaryItemView(item, enabled = !state.busy, onEdit = { actions.onEdit(item) }, onAdd = { actions.onAdd(item) })
        is ConsultItem.People -> PeopleItemView(item, actions.onPerson)
        is ConsultItem.Pose -> PoseItemView(item)
    }
}

/** 새로 온 줄만 0.15초 나타난다 — 처음 열 때 있던 줄 · 스크롤로 다시 그려지는 줄은 그대로. */
@Composable
private fun AppearOnce(key: String, appeared: MutableSet<String>, content: @Composable () -> Unit) {
    val alpha = remember(key) { Animatable(if (appeared.add(key)) 0f else 1f) }
    LaunchedEffect(key) { alpha.animateTo(1f, tween(APPEAR_MS)) }
    Box(Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha.value }) { content() }
}

private fun RowGap.dp(): Dp = when (this) { RowGap.NONE -> 0.dp; RowGap.SAME -> 6.dp; RowGap.SWITCH -> 14.dp }

private val SIDE = 16.dp
private val CHIPS_GAP = 16.dp
private val NEAR_BOTTOM = 60.dp
private val USER_MAX = 282.dp
private const val USER_FRACTION = .8f
private const val APPEAR_MS = 150
