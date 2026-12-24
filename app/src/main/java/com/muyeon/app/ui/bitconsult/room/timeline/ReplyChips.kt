package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultChip

/** 답 아래 칩 — 한 줄에 셋, 하나면 가운데 2/3, 둘이면 반반, 모자라는 줄은 가운데. */
@Composable
fun ReplyChips(chips: List<ConsultChip>, onTap: (ConsultChip) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.chunked(PER_LINE).forEach { line ->
            // 여섯 칸 가운데 한 칩이 차지하는 칸 수.
            val span = when (chips.size) { 1 -> 4f; 2 -> 3f; else -> 2f }
            val side = (COLUMNS - span * line.size) / 2f
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (side > 0f) Spacer(Modifier.weight(side))
                line.forEach { ChipBox(it.label, Modifier.weight(span).fillMaxHeight()) { onTap(it) } }
                if (side > 0f) Spacer(Modifier.weight(side))
            }
        }
    }
}

/** 멈춘 뒤 — 남은 답을 이어서 그린다. */
@Composable
fun ResumeChip(onTap: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        ChipBox(stringResource(R.string.bitc_resume), Modifier.fillMaxWidth(4f / COLUMNS), onTap)
    }
}

@Composable
private fun ChipBox(label: String, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.heightIn(min = 52.dp).clip(shape).background(ConsultColors.bg).border(1.dp, ConsultColors.chipLine, shape)
            .clickable(role = Role.Button, onClick = onTap).padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { KeepText(label, consultText(15f, 18f), textAlign = TextAlign.Center) }
}

private const val PER_LINE = 3
private const val COLUMNS = 6f
