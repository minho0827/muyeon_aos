package com.muyeon.app.ui.bitconsult.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.EntryButton

/** [비트와 상담하기] · [비트 상담 이어하기] — 글은 서버가 준다. */
@Composable
fun BitConsultEntryButton(button: EntryButton, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(ConsultColors.bg).border(1.dp, ConsultColors.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(ConsultTags.ENTRY_BUTTON).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BitCharacter(BitMood.IDLE, 44.dp)
        Column(Modifier.weight(1f)) {
            KeepText(button.title, consultText(16f, 20f, weight = FontWeight.SemiBold))
            button.sub?.let { KeepText(it, consultText(13f, 20f, ConsultColors.sub)) }
        }
        ConsultIcon(R.drawable.ic_bitc_chev, 14.dp)
    }
}
