package com.muyeon.app.ui.bitconsult.room.sheets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.ConsultSheet
import com.muyeon.app.ui.bitconsult.common.NoteRows
import com.muyeon.app.ui.bitconsult.model.ConsultItem

/** ★ 2026-12-26 강사에게 요청하기 전 — 아직 견적서에 넣지 않은 상담 정리를 함께 보낼지 묻는다. */
@Composable
fun RequestNoteSheet(summary: ConsultItem.Summary, enabled: Boolean, onAnswer: (together: Boolean) -> Unit, onDismiss: () -> Unit) {
    ConsultSheet(
        title = stringResource(R.string.bitc_request_note_title),
        subtitle = stringResource(R.string.bitc_request_note_sub),
        onDismiss = onDismiss,
        footer = {
            CapsuleButton(stringResource(R.string.bitc_request_note_with), primary = true, onClick = { onAnswer(true) }, enabled = enabled)
            CapsuleButton(stringResource(R.string.bitc_request_note_without), primary = false, onClick = { onAnswer(false) }, enabled = enabled)
        },
    ) { NoteRows(summary.rows) }
}
