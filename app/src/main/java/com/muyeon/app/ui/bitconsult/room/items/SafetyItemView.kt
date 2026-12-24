package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultText
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem

/** 먼저 확인할 점 — 연한 주황 카드. */
@Composable
fun SafetyItemView(item: ConsultItem.Safety) {
    ConsultCard(Modifier.border(1.dp, ConsultColors.safetyLine, RoundedCornerShape(20.dp)), background = ConsultColors.safetyBg) {
        KeepText(item.title, consultText(16f, 20f, weight = FontWeight.SemiBold), modifier = Modifier.padding(horizontal = 16.dp))
        ConsultText(item.body, consultText(13f, 17f, ConsultColors.sub), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
    }
}
