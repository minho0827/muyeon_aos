package com.muyeon.app.ui.bit.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitColors
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitMotion
import com.muyeon.app.ui.bit.BitRow
import com.muyeon.app.ui.bit.BitWidths
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-15 비트 대화 목록 — PACERA ConciergeChatBody 이식: 아래에서 위로 쌓는 목록(reverseLayout).
 *   - 맨 아래에 붙어 있으면 새 줄(질문·•••·정리 글)이 올 때 맨 아래로 따라간다. 손으로 위로 올려 보는 중이면 따라가지 않는다.
 *   - 맨 아래가 아니면 오른쪽 아래에 [맨 아래로] 원 44.
 *   - 키보드가 올라오면(adjustResize + safeDrawing) 목록 높이가 줄고, reverseLayout 이라 맨 아래 줄이 입력창 바로 위에 남는다.
 *   [footer] 는 목록 맨 아래(가장 최근 줄 밑)에 붙는 상태별 칸(정리 끝 [이 글로 채우기] · 오류 [다시 시도]).
 */
@Composable
fun BitChatBody(
    rows: List<BitRow>,
    choiceEnabled: Boolean,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
    footer: (LazyListScope.() -> Unit)? = null,
    footerKey: String? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val widths = remember(maxWidth) { BitWidths.forScreen(maxWidth) }
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val nearPx = with(LocalDensity.current) { 24.dp.toPx() }
        val played = rememberSaveable(saver = PlayedSaver) { mutableSetOf<String>() }
        val reversed = remember(rows) { rows.asReversed() }
        val atBottom by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= nearPx } }

        var dragging by remember { mutableStateOf(false) }
        var stick by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect {
                when (it) {
                    is DragInteraction.Start -> dragging = true
                    is DragInteraction.Stop, is DragInteraction.Cancel -> dragging = false
                }
            }
        }
        LaunchedEffect(listState) {
            snapshotFlow { atBottom to dragging }.collect { (bottom, drag) ->
                if (bottom) stick = true else if (drag) stick = false
            }
        }
        // 새 줄이 오면(마지막 줄 키·꼬리 칸이 바뀌면) 맨 아래로.
        val bottomKey = (footerKey ?: "") + "|" + (rows.lastOrNull()?.key ?: "") + "|" + rows.size
        LaunchedEffect(bottomKey) {
            if (stick) listState.scrollToItem(0)
        }

        LazyColumn(
            state = listState,
            reverseLayout = true,
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(BitDimens.otherSenderGap / 2),
            modifier = Modifier.fillMaxSize().testTag(BitTags.MESSAGE_LIST),
        ) {
            footer?.invoke(this)
            items(reversed, key = { it.key }, contentType = { it::class }) { row ->
                RowView(row, widths, played, choiceEnabled, onChoose)
            }
        }
        AnimatedVisibility(
            visible = !atBottom,
            enter = scaleIn(tween(BitMotion.SCROLL_BUTTON_MS), initialScale = 0.8f) + fadeIn(tween(BitMotion.SCROLL_BUTTON_MS)),
            exit = scaleOut(tween(BitMotion.SCROLL_BUTTON_MS), targetScale = 0.8f) + fadeOut(tween(BitMotion.SCROLL_BUTTON_MS)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = BitDimens.scrollButtonEnd, bottom = 12.dp),
        ) {
            ScrollToBottomButton {
                stick = true
                scope.launch { listState.animateScrollToItem(0) }
            }
        }
    }
}

@Composable
private fun RowView(row: BitRow, widths: BitWidths, played: MutableSet<String>, choiceEnabled: Boolean, onChoose: (String) -> Unit) {
    val side = Modifier.fillMaxWidth().padding(horizontal = BitDimens.screenH)
    when (row) {
        is BitRow.User -> Column(side, horizontalAlignment = Alignment.End) {
            BitEntranceBox(row.key, BitEntrance.TYPED, played) { UserBubble(row.text, widths.user) }
        }
        is BitRow.Bit -> BitEntranceBox(row.key, BitEntrance.AGENT, played, side) { AgentRow { BitBubble(row.text, widths.agent - BitDimens.agentAvatar - BitDimens.avatarGap) } }
        is BitRow.Choice -> BitEntranceBox(row.key, BitEntrance.AGENT, played, side) {
            // 열린(답 기다리는) 질문 옆 얼굴만 갸우뚱.
            AgentRow(if (row.open) com.muyeon.app.ui.bit.BitAvatarMode.TILT else com.muyeon.app.ui.bit.BitAvatarMode.STATIC) {
                BitChoiceCard(row, widths.choiceCard, choiceEnabled, onChoose)
            }
        }
        is BitRow.Typing -> Box(side) { AgentRow { BitTypingIndicator() } }
        is BitRow.Pose -> BitEntranceBox(row.key, BitEntrance.AGENT, played, side) { BitPoseImage(row.pose, Modifier.padding(start = BitDimens.agentAvatar + BitDimens.avatarGap)) }
    }
}

/** 비트 쪽 줄 — 왼쪽 위 작은 얼굴 + 내용. */
@Composable
private fun AgentRow(mode: com.muyeon.app.ui.bit.BitAvatarMode = com.muyeon.app.ui.bit.BitAvatarMode.STATIC, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(BitDimens.avatarGap)) {
        BitAvatar(BitDimens.agentAvatar, mode = mode)
        content()
    }
}

@Composable
private fun ScrollToBottomButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(BitDimens.scrollButton)
            .clip(CircleShape)
            .background(BitColors.glass)
            .border(BitDimens.inputBorder, BitColors.glassBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(BitTags.SCROLL_BOTTOM),
        contentAlignment = Alignment.Center,
    ) {
        // 프로젝트 아이콘(ic_web_arrow — 아래 화살표) 재사용.
        Icon(painterResource(R.drawable.ic_web_arrow), stringResource(R.string.bit_a11y_scroll_bottom), tint = BitColors.textPrimary, modifier = Modifier.size(16.dp))
    }
}

/** 한 번 움직인 줄 키 — 회전·복원 뒤 다시 움직이지 않게 저장. */
private val PlayedSaver = Saver<MutableSet<String>, ArrayList<String>>(
    save = { ArrayList(it.toList().takeLast(200)) },
    restore = { it.toMutableSet() },
)
