package com.muyeon.app.ui.bitconsult.room.sheets

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultSheet
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.LabeledLine
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultPerson
import com.muyeon.app.ui.bitconsult.model.LabeledText

/** 강사 · 학원 상세 — 추천한 이유 · 경력 등은 서버 줄 그대로, 확인하지 못한 정보는 상자로. */
@Composable
fun PersonSheet(person: ConsultPerson, enabled: Boolean, onRequest: () -> Unit, onAsk: () -> Unit, onProfile: (String) -> Unit, onDismiss: () -> Unit) {
    ConsultSheet(
        title = person.title,
        subtitle = person.sub,
        onDismiss = onDismiss,
        footer = {
            CapsuleButton(person.requestLabel, primary = true, onClick = onRequest, enabled = enabled && !person.requested)
            CapsuleButton(person.askLabel, primary = false, onClick = onAsk, enabled = enabled)
        },
    ) {
        person.detail.forEach { LabeledLine(it) }
        person.missing?.let { MissingBox(it) }
        person.profilePath?.let { path -> ProfileLink { onProfile(path) } }
    }
}

@Composable
private fun MissingBox(missing: LabeledText) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, ConsultColors.glassLine, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        KeepText(missing.label, consultText(14f, 19f, weight = FontWeight.Bold))
        KeepText(missing.text, consultText(14f, 19f))
    }
}

@Composable
private fun ProfileLink(onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.bitc_profile), style = consultText(14f, 19f, weight = FontWeight.SemiBold))
        ConsultIcon(R.drawable.ic_bitc_chev, 12.dp)
    }
}
