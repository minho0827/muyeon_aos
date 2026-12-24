package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.glass

/**
 * 떠 있는 입력칸 52 — 한 줄이면 단추가 오른쪽, 넘치면 글이 위 전체 폭 · 단추가 아래 오른쪽. 여덟 줄부터는 칸 안에서 스크롤.
 *   답을 기다리거나 그리는 동안에는 [멈춤]이 보내기 옆에 나온다. 그동안에도 글은 쓸 수 있다.
 */
@Composable
fun RoomInputBar(state: RoomUiState.Content, onDraft: (String) -> Unit, onSend: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    // 앱이 비웠을 때(draftSeq)만 다시 읽는다 — 상태를 왕복시키면 한글 조합이 끊긴다.
    var text by remember(state.draftSeq) { mutableStateOf(state.draft) }
    val style = consultText(16f, 20f)
    val canSend = !state.busy && state.canType && text.isNotBlank()
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val oneLinePx = with(LocalDensity.current) { (maxWidth - TEXT_START - BUTTONS).toPx() }
        val measurer = rememberTextMeasurer()
        val tall = text.contains('\n') || remember(text) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width } > oneLinePx
        Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).glass(RoundedCornerShape(26.dp))) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = text,
                    onValueChange = { v -> text = v.take(BitConsultRoomViewModel.MAX_TEXT); onDraft(text) },
                    enabled = state.canType,
                    textStyle = style,
                    cursorBrush = SolidColor(ConsultColors.orange),
                    maxLines = MAX_LINES,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier.weight(1f).padding(start = TEXT_START, end = if (tall) TEXT_START else 8.dp, top = 14.dp, bottom = if (tall) 4.dp else 14.dp)
                        .testTag(ConsultTags.INPUT),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) Text(state.placeholder, style = consultText(16f, 20f, ConsultColors.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            inner()
                        }
                    },
                )
                if (!tall) InputButtons(state.canStop, canSend, onStop, onSend)
            }
            if (tall) {
                Row(Modifier.fillMaxWidth().padding(bottom = 7.dp), horizontalArrangement = Arrangement.End) { InputButtons(state.canStop, canSend, onStop, onSend) }
            }
        }
    }
}

@Composable
private fun InputButtons(canStop: Boolean, canSend: Boolean, onStop: () -> Unit, onSend: () -> Unit) {
    Row(Modifier.padding(end = 7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (canStop) StopButton(onStop)
        SendButton(canSend, onSend)
    }
}

/** 멈춤 — 보이는 원 31, 누르는 자리 38. */
@Composable
private fun StopButton(onClick: () -> Unit) {
    val label = stringResource(R.string.bitc_a11y_stop)
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).testTag(ConsultTags.STOP).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(31.dp).background(ConsultColors.ink, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(10.dp).background(Color.White, RoundedCornerShape(2.5.dp)))
        }
    }
}

@Composable
private fun SendButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(if (enabled) ConsultColors.ink else ConsultColors.disabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(ConsultTags.SEND),
        contentAlignment = Alignment.Center,
    ) { ConsultIcon(R.drawable.ic_bitc_send, 18.dp, if (enabled) Color.White else ConsultColors.muted, stringResource(R.string.bit_a11y_send)) }
}

private val TEXT_START = 20.dp
/** 멈춤 + 보내기 자리 — 멈춤이 나타나도 줄 수가 바뀌지 않게 늘 비워 두고 잰다. */
private val BUTTONS = 95.dp
private const val MAX_LINES = 8
