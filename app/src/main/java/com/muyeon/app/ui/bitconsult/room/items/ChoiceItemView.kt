package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultText
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.dashedBorder
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem

/** 질문 하나와 고를 답 — 고르면 고른 줄만 진하게, 나머지는 흐리게. 잠기면 눌리지 않는다. */
@Composable
fun ChoiceItemView(item: ConsultItem.Choice, enabled: Boolean, onChoose: (ConsultChip) -> Unit) {
    Column(
        Modifier.widthIn(max = 312.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ConsultColors.bubble)
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConsultText(item.question, consultText(16f, 20f), modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp))
        item.options.forEach { option ->
            val look = when (item.selectedId) {
                null -> OptionLook.PLAIN
                option.id -> OptionLook.SELECTED
                else -> OptionLook.DIMMED
            }
            OptionRow(option.label, look, enabled && item.open) { onChoose(option) }
        }
    }
}

private enum class OptionLook { PLAIN, SELECTED, DIMMED }

@Composable
private fun OptionRow(label: String, look: OptionLook, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val selected = look == OptionLook.SELECTED
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clip(shape)
            .background(if (pressed && enabled) ConsultColors.pressed else Color.Transparent)
            .then(if (selected) Modifier.border(1.3.dp, ConsultColors.ink, shape) else Modifier.dashedBorder(ConsultColors.dash, 6.dp))
            .selectable(selected, press, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeepText(label, consultText(15f, 18f, if (look == OptionLook.DIMMED) DimInk else ConsultColors.ink), modifier = Modifier.weight(1f))
        if (selected) CheckDot()
    }
}

@Composable
private fun CheckDot() {
    Box(Modifier.size(21.dp).background(ConsultColors.ink, CircleShape), contentAlignment = Alignment.Center) {
        ConsultIcon(R.drawable.ic_bitc_check, 13.dp, Color.White)
    }
}

private val DimInk = Color(0x73111214)
