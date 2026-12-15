package com.muyeon.app.ui.bit.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitColors
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitMotion
import com.muyeon.app.ui.bit.BitType

/**
 * ★ 2026-12-15 기타(직접 입력) 입력창 — PACERA ConciergeInputBar 이식(떠 있는 캡슐 52, 좌우 16).
 *   글이 한 줄을 넘으면 두 단(글 위 전체 폭 · 보내기 아래 오른쪽), 6줄 넘으면 칸 안에서 스크롤 — 10줄 이상·긴 단어도 잘리지 않는다.
 *   보내기 38: 글 있음 = 진한 원 / 비었음·보내는 중 = 회색(눌림 막기). 아이콘은 프로젝트 ic_web_arrow(위로 돌림).
 */
@Composable
fun BitInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = BitDimens.inputSide)) {
        val style = BitType.body
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val narrowPx = with(density) { (maxWidth - BitDimens.inputPadStart - BitDimens.sendButton - BitDimens.inputPadEnd - 8.dp).toPx() }
        val singleLinePx = remember(text, style) {
            if (text.isEmpty()) 0 else measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
        }
        val multi = text.contains('\n') || singleLinePx > narrowPx
        val canSend = text.isNotBlank() && enabled
        val shape = if (multi) RoundedCornerShape(BitDimens.inputMinHeight / 2) else CircleShape
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = BitDimens.inputMinHeight)
                .clip(shape)
                .background(BitColors.glass)
                .border(BitDimens.inputBorder, BitColors.glassBorder, shape)
                .animateContentSize(tween(BitMotion.INPUT_GROW_MS, easing = BitMotion.EaseOut)),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = BitDimens.inputMinHeight), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    enabled = enabled,
                    textStyle = style.copy(color = BitColors.textPrimary),
                    cursorBrush = SolidColor(BitColors.accent),
                    maxLines = BitDimens.INPUT_MAX_LINES,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = BitDimens.inputPadStart, end = if (multi) BitDimens.screenH else 8.dp, top = 14.dp, bottom = if (multi) 4.dp else 14.dp)
                        .testTag(BitTags.INPUT),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) Text(stringResource(R.string.bit_other_placeholder), style = style, color = BitColors.placeholder, maxLines = 1)
                            inner()
                        }
                    },
                )
                if (!multi) {
                    SendButton(canSend, onSend)
                    Spacer(Modifier.width(BitDimens.inputPadEnd))
                }
            }
            if (multi) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(end = BitDimens.inputPadEnd, bottom = 3.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) { SendButton(canSend, onSend) }
            }
        }
    }
}

@Composable
private fun SendButton(canSend: Boolean, onSend: () -> Unit) {
    val bg by animateColorAsState(if (canSend) BitColors.sendActive else BitColors.sendDisabled, tween(BitMotion.STATUS_FADE_MS), label = "sendBg")
    val tint by animateColorAsState(if (canSend) BitColors.onSendActive else BitColors.onSendDisabled, tween(BitMotion.STATUS_FADE_MS), label = "sendTint")
    Box(
        Modifier
            .size(BitDimens.sendButton)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = canSend, role = Role.Button, onClick = onSend)
            .testTag(BitTags.SEND),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_web_arrow), stringResource(R.string.bit_a11y_send), tint = tint, modifier = Modifier.size(BitDimens.sendIcon).rotate(180f))
    }
}
