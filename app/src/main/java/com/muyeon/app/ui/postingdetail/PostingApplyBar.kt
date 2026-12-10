package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.components.HeartButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 보는 사람 하단 바 — [찜] [지원하기 · 상태 문구]. */
@Composable
internal fun PostingApplyBar(button: BarButton, liked: Boolean, busy: Boolean, onToggleLike: () -> Unit, onAction: (BarAction) -> Unit) {
    Column(Modifier.fillMaxWidth().background(AppColors.Surface).navigationBarsPadding()) {
        HorizontalDivider(color = AppColors.Divider)
        Row(Modifier.padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingS, bottom = Dimensions.spacingM),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            Box(Modifier.size(BAR_HEIGHT).border(1.dp, AppColors.ButtonOutline, SHAPE), Alignment.Center) {
                HeartButton(liked, onToggleLike, size = Dimensions.iconL, emptyColor = AppColors.TextHint, modifier = Modifier.testTag("posting.heart"))
            }
            ActionButton(button, busy, onAction, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActionButton(button: BarButton, busy: Boolean, onAction: (BarAction) -> Unit, modifier: Modifier) {
    val look = look(button.action)
    Box(
        modifier.heightIn(min = BAR_HEIGHT).clip(SHAPE).background(look.bg).border(1.dp, look.border, SHAPE)
            .clickable(enabled = button.action != null && !busy, role = Role.Button) { button.action?.let(onAction) }
            .padding(horizontal = Dimensions.spacingM, vertical = Dimensions.spacingS).testTag("posting.action"),
        Alignment.Center,
    ) {
        Text(stringResource(button.label, *listOfNotNull(button.arg).toTypedArray()), color = look.fg, textAlign = TextAlign.Center,
            style = AppTypography.CardTitle16.copy(fontWeight = FontWeight.Bold))
    }
}

private data class Look(val bg: Color, val fg: Color, val border: Color)

private fun look(action: BarAction?) = when (action) {
    BarAction.APPLY, BarAction.OPEN_LINK -> Look(AppColors.Primary, AppColors.TextOnPrimary, AppColors.Primary)
    BarAction.CANCEL_CONFIRMED, BarAction.WITHDRAW -> Look(AppColors.Surface, AppColors.TextHead, AppColors.ButtonOutline)
    null -> Look(AppColors.SurfaceMuted, AppColors.TextBody, AppColors.ChipBorder)
}

private val BAR_HEIGHT = 52.dp
private val SHAPE = RoundedCornerShape(Dimensions.buttonRadius)
