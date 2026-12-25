package com.muyeon.app.ui.bitconsult.room.sheets

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultSheet
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.room.BitConsultRoomViewModel

/** 상담 정리 고치기 — 줄마다 한 칸 + 선생님께 전할 말. 비우면 서버가 그 줄을 뺀다. */
@Composable
fun EditSummarySheet(item: ConsultItem.Summary, saving: Boolean, onSave: (List<NoteRow>, String) -> Unit, onDismiss: () -> Unit) {
    var values by rememberSaveable(item.id) { mutableStateOf(item.rows.map { it.value }) }
    var memo by rememberSaveable(item.id) { mutableStateOf("") }
    val save = { onSave(item.rows.mapIndexed { i, r -> r.copy(value = values[i]) }, memo) }
    ConsultSheet(
        title = stringResource(R.string.bitc_edit_title),
        subtitle = stringResource(R.string.bitc_edit_sub),
        onDismiss = onDismiss,
        footer = { CapsuleButton(stringResource(R.string.bitc_save), primary = true, onClick = save, enabled = !saving) },
    ) {
        item.rows.forEachIndexed { i, row ->
            NoteField(row.label, values[i], hint = null, last = false) { v -> values = values.toMutableList().also { it[i] = v } }
        }
        NoteField(stringResource(R.string.bitc_edit_memo), memo, stringResource(R.string.bitc_edit_memo_hint), last = true) { memo = it }
    }
}

/** 한 칸 — 이름 13 · 칸 44. 길면 줄이 늘어난다(300자까지). */
@Composable
private fun NoteField(label: String, value: String, hint: String?, last: Boolean, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label, style = consultText(13f, 20f, ConsultColors.sub))
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.replace('\n', ' ').take(BitConsultRoomViewModel.MAX_NOTE)) },
            textStyle = consultText(16f, 20f),
            cursorBrush = SolidColor(ConsultColors.orange),
            keyboardOptions = KeyboardOptions(imeAction = if (last) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics { contentDescription = label }.testTag("bitc.edit.$label"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).border(1.dp, FieldLine, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && hint != null) Text(hint, style = consultText(16f, 20f, ConsultColors.muted))
                    inner()
                }
            },
        )
    }
}

private val FieldLine = Color(0xFFDADCE0)
