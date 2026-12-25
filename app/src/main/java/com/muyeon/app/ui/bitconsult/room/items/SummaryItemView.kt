package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.NoteRows
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.SummaryState

/** 상담 정리 — 열려 있을 때만 [수정하기] [견적서에 추가] 가 눌린다. */
@Composable
fun SummaryItemView(item: ConsultItem.Summary, enabled: Boolean, onEdit: () -> Unit, onAdd: () -> Unit) {
    val open = item.state == SummaryState.OPEN
    ConsultCard {
        KeepText(item.title, consultText(16f, 20f, weight = FontWeight.SemiBold), modifier = Modifier.padding(horizontal = 16.dp))
        NoteRows(item.rows, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp))
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryButton(item.editLabel, 1f, open, enabled, Color.White, ConsultColors.ink, onEdit)
            SummaryButton(item.addLabel, 1.6f, open, enabled, ConsultColors.ink, Color.White, onAdd)
        }
    }
}

/** [open] 이 아니면 회색. [enabled] 는 다른 답을 그리는 동안의 짧은 잠금이라 색은 그대로 둔다. */
@Composable
private fun RowScope.SummaryButton(text: String, weight: Float, open: Boolean, enabled: Boolean, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier.weight(weight).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (open) bg else ConsultColors.disabled)
            .clickable(enabled = open && enabled, role = Role.Button, onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { KeepText(text, consultText(15f, 18f, if (open) fg else ConsultColors.onDisabled, FontWeight.SemiBold), textAlign = TextAlign.Center) }
}
