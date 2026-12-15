package com.muyeon.app.ui.bit.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitColors
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitMotion
import com.muyeon.app.ui.bit.BitRow
import com.muyeon.app.ui.bit.BitType

/**
 * ★ 2026-12-15 비트 질문 카드 — PACERA ChoiceCard(번호 선택 카드 §3-5) 이식.
 *   폭 312 · 반경 20 · 질문 16 · 행 들여쓰기 8 · 행 반경 14 사이 4 · 번호 배지 24.
 *   고르면 누른 행 진하게 즉시 · 나머지 행 0.2초 흐림. 답한 턴(open=false)은 잠긴다.
 *   ✓ 아이콘은 페이서 전용(ic_conc_check)이라 옮기지 않고 행 바탕·굵기로만 표시(시스템 아이콘 금지).
 */
@Composable
fun BitChoiceCard(row: BitRow.Choice, maxWidth: Dp, enabled: Boolean, onChoose: (String) -> Unit) {
    Column(
        Modifier
            .widthIn(max = maxWidth)
            .clip(RoundedCornerShape(BitDimens.cardRadius))
            .background(BitColors.surface1),
    ) {
        Text(
            row.title,
            style = BitType.body,
            color = BitColors.textPrimary,
            modifier = Modifier.padding(start = BitDimens.cardPad, end = BitDimens.cardPad, top = BitDimens.cardPad),
        )
        Column(
            Modifier.padding(start = BitDimens.rowInset, end = BitDimens.rowInset, top = BitDimens.cardPad, bottom = BitDimens.rowInset),
            verticalArrangement = Arrangement.spacedBy(BitDimens.rowGap),
        ) {
            row.options.forEachIndexed { i, option ->
                val state = when {
                    row.selectedIds.isEmpty() -> RowState.OPEN
                    option.id in row.selectedIds -> RowState.SELECTED
                    else -> RowState.DIMMED
                }
                ChoiceRow(i + 1, option.label, state, clickable = enabled && row.open) { onChoose(option.id) }
            }
        }
    }
}

private enum class RowState { OPEN, SELECTED, DIMMED }

@Composable
private fun ChoiceRow(number: Int, label: String, state: RowState, clickable: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg = if (state == RowState.SELECTED || (pressed && clickable)) BitColors.surface3 else BitColors.surface2
    val textColor by animateColorAsState(
        if (state == RowState.DIMMED) BitColors.textTertiary else BitColors.textPrimary,
        tween(BitMotion.DIM_MS, easing = BitMotion.EaseOut), label = "rowText",
    )
    val badgeText by animateColorAsState(
        if (state == RowState.DIMMED) BitColors.textTertiary else BitColors.textSecondary,
        tween(BitMotion.DIM_MS, easing = BitMotion.EaseOut), label = "badgeText",
    )
    val selectedDesc = stringResource(R.string.bit_a11y_selected)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BitDimens.rowRadius))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, enabled = clickable, role = Role.Button, onClick = onClick)
            .semantics {
                selected = state == RowState.SELECTED
                if (state == RowState.SELECTED) stateDescription = selectedDesc
            }
            .testTag(BitTags.CHOICE_ROW)
            .padding(start = BitDimens.rowInset, top = BitDimens.rowPadV, bottom = BitDimens.rowPadV, end = BitDimens.rowPadEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberBadge(number, badgeText)
        Text(
            label,
            style = if (state == RowState.SELECTED) BitType.callout.copy(fontWeight = FontWeight.SemiBold) else BitType.callout,
            color = textColor,
            modifier = Modifier.weight(1f).padding(start = BitDimens.badgeToText),
        )
    }
}

@Composable
private fun NumberBadge(number: Int, textColor: Color) {
    Box(
        Modifier
            .heightIn(min = BitDimens.badge)
            .widthIn(min = BitDimens.badge)
            .clip(RoundedCornerShape(BitDimens.badgeRadius))
            .background(BitColors.badge),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", style = BitType.callout, color = textColor, textAlign = TextAlign.Center)
    }
}
