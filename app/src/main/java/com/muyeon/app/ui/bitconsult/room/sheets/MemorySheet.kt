package com.muyeon.app.ui.bitconsult.room.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bit.components.BitSkeleton
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.ConsultSheet
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.NoteRows
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultMemory
import com.muyeon.app.ui.bitconsult.room.MemoryBody
import com.muyeon.app.ui.bitconsult.room.RoomSheet

/** 비트가 기억하는 내용 — 읽는 중 · 내용 · 실패를 따로 그린다. */
@Composable
fun MemorySheet(sheet: RoomSheet.Memory, enabled: Boolean, onClear: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    when (val body = sheet.body) {
        MemoryBody.Loading -> MemoryLoadingSheet(onDismiss)
        is MemoryBody.Error -> MemoryErrorSheet(body.message, onRetry, onDismiss)
        is MemoryBody.Content -> MemoryContentSheet(body.memory, enabled && !sheet.clearing, onClear, onDismiss)
    }
}

@Composable
private fun MemoryContentSheet(memory: ConsultMemory, canClear: Boolean, onClear: () -> Unit, onDismiss: () -> Unit) {
    ConsultSheet(
        title = memory.title,
        subtitle = memory.body,
        onDismiss = onDismiss,
        footer = {
            CapsuleButton(memory.okLabel, primary = true, onClick = onDismiss)
            memory.clearLabel?.takeIf { memory.rows.isNotEmpty() }?.let { CapsuleButton(it, primary = false, onClick = onClear, enabled = canClear) }
        },
    ) {
        BitCharacter(BitMood.IDLE, 96.dp, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp))
        if (memory.rows.isEmpty()) KeepText(memory.empty.orEmpty(), consultText(15f, 21f)) else NoteRows(memory.rows)
    }
}

@Composable
private fun MemoryLoadingSheet(onDismiss: () -> Unit) {
    ConsultSheet(stringResource(R.string.bit_name), null, onDismiss, footer = { CapsuleButton(stringResource(R.string.bitc_close), primary = false, onClick = onDismiss) }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { BitSkeleton(Modifier.fillMaxWidth().height(21.dp).clip(RoundedCornerShape(8.dp))) }
        }
    }
}

@Composable
private fun MemoryErrorSheet(message: String?, onRetry: () -> Unit, onDismiss: () -> Unit) {
    ConsultSheet(stringResource(R.string.bit_name), null, onDismiss, footer = { CapsuleButton(stringResource(R.string.bitc_retry), primary = true, onClick = onRetry) }) {
        KeepText(message ?: stringResource(R.string.bitc_load_failed), consultText(15f, 21f), modifier = Modifier.padding(vertical = 4.dp))
    }
}
