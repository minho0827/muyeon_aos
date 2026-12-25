package com.muyeon.app.ui.bitconsult.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.model.LabeledText
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.room.BoldText

@Composable
fun ConsultIcon(@DrawableRes id: Int, size: Dp, tint: Color = ConsultColors.ink, label: String? = null) {
    Icon(painterResource(id), label, tint = tint, modifier = Modifier.size(size))
}

/** 동그란 단추 44(닫기 · 뒤로). */
@Composable
fun GlassCircleButton(@DrawableRes icon: Int, iconSize: Dp, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ConsultIcon(icon, iconSize, label = label) }
}

/** 이보다 긴 값은 이름을 위에 두고 카드 폭을 모두 쓴다 — 옆에 두면 이름 아래가 길게 빈다. */
internal const val WIDE_VALUE_FROM = 30

/** 정리 표 — 짧은 값은 이름 옆, 긴 값은 이름 아래. */
@Composable
fun NoteRows(rows: List<NoteRow>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { r -> if (r.value.length > WIDE_VALUE_FROM) WideNoteRow(r) else SideNoteRow(r) }
    }
}

/** 이름 칸 92, 값 굵게. */
@Composable
private fun SideNoteRow(row: NoteRow) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KeepText(row.label, consultText(15f, 21f, ConsultColors.sub), modifier = Modifier.width(92.dp))
        KeepText(row.value, consultText(15f, 21f, weight = FontWeight.Medium), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun WideNoteRow(row: NoteRow) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        KeepText(row.label, consultText(15f, 21f, ConsultColors.sub))
        KeepText(row.value, consultText(15f, 21f, weight = FontWeight.Medium), modifier = Modifier.fillMaxWidth())
    }
}

/** 창 안의 작은 이름 + 글(동의 창 · 강사 상세). */
@Composable
fun LabeledLine(line: LabeledText) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        KeepText(line.label, consultText(12f, 16f, ConsultColors.muted))
        KeepText(line.text, consultText(14f, 19f))
    }
}

/** 창 아래 알약 단추 50 — 진한 것(주)·글자만(보조). */
@Composable
fun CapsuleButton(text: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = RoundedCornerShape(25.dp)
    val bg = when {
        !primary -> Color.Transparent
        enabled -> ConsultColors.ink
        else -> ConsultColors.disabled
    }
    val fg = when {
        !enabled -> ConsultColors.onDisabled
        primary -> Color.White
        else -> ConsultColors.ink
    }
    Box(
        modifier.fillMaxWidth().heightIn(min = 50.dp).clip(shape).background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { KeepText(text, consultText(16f, 20f, fg, FontWeight.SemiBold), textAlign = TextAlign.Center) }
}

/** 화면 단추 52 — 주황(주) · 흰 바탕 테두리(보조). */
@Composable
fun CtaButton(text: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape)
            .background(if (filled) ConsultColors.orange else Color.White)
            .then(if (filled) Modifier else Modifier.border(1.dp, ConsultColors.line, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { KeepText(text, consultText(16f, 20f, if (enabled) ConsultColors.ink else ConsultColors.faint, FontWeight.Bold), textAlign = TextAlign.Center) }
}
