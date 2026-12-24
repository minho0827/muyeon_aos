package com.muyeon.app.ui.bitconsult.note

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.CtaButton
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.NoteRows
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultNote

/** '비트 상담 정리' 읽기 전용 — 요청자 · 강사가 같은 것을 본다. */
@Composable
fun ConsultNoteBlock(note: ConsultNote, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ConsultColors.noteBg).padding(16.dp).testTag(ConsultTags.NOTE),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BitCharacter(BitMood.IDLE, 38.dp)
            Column(Modifier.weight(1f)) {
                KeepText(note.title, consultText(16f, 20f, weight = FontWeight.Bold))
                note.sub?.let { KeepText(it, consultText(13f, 20f, ConsultColors.sub)) }
            }
        }
        NoteRows(note.rows)
    }
}

/** 요청자 — '선생님께 추가로 전한 내용' · [비트 상담 이어하기] · [견적서에서 빼기]. 정리가 없으면 버튼만 남는다. */
@Composable
fun RequesterNoteSection(note: ConsultNote?, removing: Boolean, onRemove: () -> Unit, modifier: Modifier = Modifier, entryButton: @Composable (Modifier) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        note?.let {
            Text(stringResource(R.string.bitc_note_section), style = consultText(17f, 22f, weight = FontWeight.Bold))
            ConsultNoteBlock(it)
        }
        entryButton(Modifier)
        if (note != null) {
            CtaButton(stringResource(R.string.bitc_note_remove), filled = false, onClick = onRemove, modifier = Modifier.testTag(ConsultTags.NOTE_REMOVE), enabled = !removing)
        }
    }
}
