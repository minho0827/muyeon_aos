package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.model.ConsultItem

/** 큰 비트 — 서버가 표정을 주지 않으면 기뻐하는 얼굴. */
@Composable
fun PoseItemView(item: ConsultItem.Pose) {
    BitCharacter(item.meta.mood ?: BitMood.JOY, 96.dp, Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp), playful = true)
}
