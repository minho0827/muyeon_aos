package com.muyeon.app.ui.earnloop.beet.grow.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetPet
import com.muyeon.app.ui.earnloop.beet.grow.BeetStill
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetColors
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetTextButton
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetPetState
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetSheet
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetChoice

/** 함께할 비트 고르기 — 고르면 아래에서 그 비트가 폴짝 뛴다. 더 자란 모습은 미리 보여 주지 않는다. */
@Composable
internal fun BeetPathSheet(choices: List<BeetChoice>, picked: BeetChoice, busy: Boolean, onPick: (String) -> Unit, onConfirm: (String) -> Unit, onClose: () -> Unit) {
    var hops by remember { mutableIntStateOf(0) }
    val look = remember(picked.form) { BeetLook.of(picked.form) }
    BeetSheetFrame("beet.path.sheet", onClose, locked = busy) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            BeetSheetTitle(stringResource(R.string.beet_grow_pick_title), "beet.path.title", stringResource(R.string.beet_grow_pick_lead))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                choices.forEach { c -> BeetPathTile(c, c.to == picked.to, !busy, Modifier.weight(1f)) { onPick(c.to); hops++ } }
            }
            BeetPathPreview(picked, look, hops, { hops++ }, Modifier.padding(vertical = Dimensions.spacingM))
        }
        BeetButton(stringResource(R.string.beet_grow_pick_confirm, picked.name), { onConfirm(picked.to) }, fill = BeetColors.tint(look.strong, .5f), loading = busy, tag = "beet.path.confirm")
        BeetTextButton(stringResource(R.string.beet_grow_pick_later), onClose, "beet.path.later", enabled = !busy)
    }
}

@Composable
private fun BeetPathTile(c: BeetChoice, on: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = remember(c.form) { BeetLook.of(c.form) }; val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(look.soft).border(2.dp, if (on) look.strong else Color.Transparent, shape).selectable(on, enabled = enabled, role = Role.RadioButton, onClick = onClick).testTag("beet.path.${c.form.path}")
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = Dimensions.spacingS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BeetStill(look, Modifier.fillMaxWidth())
        Text(c.name, style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = AppColors.TextHead, maxLines = 1)
    }
}

@Composable
private fun BeetPathPreview(c: BeetChoice, look: BeetLook, hops: Int, onHop: () -> Unit, modifier: Modifier) {
    val pet = rememberBeetPetState(); val ready = rememberBeetSheet(look) != null
    LaunchedEffect(hops, ready) { if (hops > 0 && ready) pet.stroke(look, BeetAct.JOY, 1) }
    Column(
        modifier.fillMaxWidth().background(look.soft, RoundedCornerShape(18.dp)).padding(Dimensions.spacingM), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.beet_grow_pick_name, c.name), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.testTag("beet.path.name"))
        c.description?.let { Text(it, style = AppTypography.Body14, color = AppColors.TextSub, textAlign = TextAlign.Center) }
        BeetPet(look, pet, Modifier.padding(top = Dimensions.spacingXS).width(150.dp).clickable(remember { MutableInteractionSource() }, null, onClick = onHop))
    }
}
