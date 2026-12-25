package com.muyeon.app.ui.earnloop.beet.grow.sheet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetTextButton
import com.muyeon.app.ui.earnloop.beet.grow.card.beetPress
import com.muyeon.app.ui.earnloop.beet.grow.store.BeetSnackArt
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetSnack

/** 간식 고르기 — 가진 간식이 두 가지 이상일 때만 뜬다. */
@Composable
internal fun BeetFeedSheet(snacks: List<BeetSnack>, onGive: (String) -> Unit, onClose: () -> Unit) = BeetSheetFrame("beet.feed.sheet", onClose) {
    BeetSheetTitle(stringResource(R.string.beet_grow_feed_title), "beet.feed.title", stringResource(R.string.beet_grow_feed_lead))
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        snacks.chunked(COLS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                row.forEach { BeetFeedTile(it, Modifier.weight(1f)) { onGive(it.code) } }
                repeat(COLS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    BeetTextButton(stringResource(R.string.beet_grow_close), onClose, "beet.feed.close")
}

@Composable
private fun BeetFeedTile(s: BeetSnack, modifier: Modifier, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Column(
        modifier.beetPress(touch).clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceMuted).clickable(touch, ripple(), role = Role.Button, onClick = onClick).testTag("beet.feed.${s.code}")
            .padding(vertical = Dimensions.spacingM, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(BeetSnackArt.of(s.code)), null, Modifier.size(54.dp))
        Text(s.name, style = AppTypography.Chip14Selected, color = AppColors.TextHead, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        Text(stringResource(R.string.beet_grow_feed_power, s.power), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700, maxLines = 1, modifier = Modifier.testTag("beet.feed.${s.code}.power"))
        Text(stringResource(R.string.beet_grow_snack_n, s.count), style = AppTypography.Sub13, color = AppColors.TextSub)
    }
}

private const val COLS = 3
