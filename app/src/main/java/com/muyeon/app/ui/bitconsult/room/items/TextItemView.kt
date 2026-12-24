package com.muyeon.app.ui.bitconsult.room.items

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.ConsultText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.Rating

/** 비트 말 — 왼쪽 회색, `**굵게**`. 평가할 수 있는 답이면 아래 엄지 둘. */
@Composable
fun TextItemView(item: ConsultItem.Text, onRate: (Rating) -> Unit) {
    Column {
        Box(Modifier.widthIn(max = 348.dp).clip(RoundedCornerShape(20.dp)).background(ConsultColors.bubble).padding(horizontal = 16.dp, vertical = 12.dp)) {
            ConsultText(item.text, consultText(16f, 20f))
        }
        if (item.rateable) RateButtons(item.rating, onRate)
    }
}

@Composable
private fun RateButtons(rating: Rating?, onRate: (Rating) -> Unit) {
    Row(Modifier.padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        RateButton(R.drawable.ic_bitc_up, stringResource(R.string.bitc_a11y_rate_up), rating == Rating.UP) { onRate(Rating.UP) }
        RateButton(R.drawable.ic_bitc_dn, stringResource(R.string.bitc_a11y_rate_down), rating == Rating.DOWN) { onRate(Rating.DOWN) }
    }
}

@Composable
private fun RateButton(@DrawableRes icon: Int, label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp, 32.dp).clip(RoundedCornerShape(10.dp)).selectable(selected = on, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ConsultIcon(icon, 16.dp, if (on) ConsultColors.rated else ConsultColors.faint, label) }
}
