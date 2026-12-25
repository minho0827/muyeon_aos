package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BeetAnim
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.beet.grow.BeetCare
import com.muyeon.app.ui.earnloop.beet.grow.BeetGrowUi
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetSnackSlot
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetGrowth
import com.muyeon.domain.model.points.BenefitBeet

/** 카드에서 누르는 것(물 · 하트는 혜택 화면이 보낸다). */
class BeetCardActions(val onGrow: () -> Unit = {}, val onDex: () -> Unit = {}, val onSnack: () -> Unit = {}, val onFeel: (String) -> Unit = {}, val onStore: () -> Unit = {})

/** ★ 2026-12-25 비트 키우기 카드(기획안 grow/evo) — 비트 판 · 단계 또는 감정 · 하트 · 버튼. 서버가 growth 를 줄 때만. */
@Composable
internal fun BeetGrowthCard(
    beet: BenefitBeet, growth: BeetGrowth, caring: String?, ui: BeetGrowUi, anim: BeetAnim?, anchors: RewardAnchors,
    onAct: (String) -> Unit, on: BeetCardActions, onAnimDone: (Long) -> Unit, modifier: Modifier = Modifier,
) {
    val look = remember(growth.form, growth.waters, growth.waterNeed) { BeetLook.of(growth) }
    val popMs = when (anim?.kind) { BenefitsViewModel.BEET_WATER -> WET_MS; BenefitsViewModel.BEET_NUTRIENT -> BITE_MS; else -> 0 }
    BeetPanel(modifier.testTag("benefits.beet")) {
        BeetCardHead(growth, on.onDex)
        BeetStage(growth, look, anim, active = !ui.covered, popMs, onAnimDone)
        growth.emotions?.let { BeetFeelings(it, look.strong, on.onFeel) } ?: BeetSteps(growth.form.stage, look.strong)
        BeetHearts(beet.cells, beet.goal, BeetCare.heartNote(beet, growth), look.strong, popMs, anchors)
        BeetButtons(beet, growth, caring, ui.busy, onAct, on)
    }
}

@Composable
private fun BeetPanel(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).background(AppColors.Surface, shape).border(1.dp, MuyeonTone.OR200, shape).padding(Dimensions.spacingL),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

@Composable
private fun BeetCardHead(g: BeetGrowth, onDex: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
        g.petName?.let { stringResource(R.string.beet_grow_title_named, it) } ?: stringResource(R.string.beet_grow_title), style = AppTypography.Section16, color = AppColors.TextHead,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("beet.title"),
    )
    Box(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onDex).padding(start = Dimensions.spacingM).testTag("beet.dex.open"), contentAlignment = Alignment.CenterEnd) {
        Text(stringResource(R.string.beet_grow_dex, g.dexHave, g.dexTotal), style = AppTypography.Body14.copy(textDecoration = TextDecoration.Underline), color = AppColors.TextSub, maxLines = 1)
    }
}

/** 자라기(있을 때) · 하트로 받기 또는 물 주기와 간식. */
@Composable
private fun BeetButtons(b: BenefitBeet, g: BeetGrowth, caring: String?, growing: Boolean, onAct: (String) -> Unit, on: BeetCardActions) {
    val free = caring == null && !growing
    val grow = BeetCare.canGrow(g)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (grow) BeetButton(stringResource(BeetCare.growButton(g)), { if (free) on.onGrow() }, loading = growing, tag = "beet.grow")
        if (BeetCare.canHarvest(b, g)) BeetButton(
            stringResource(R.string.beet_grow_harvest, PointsFormat.number(b.harvestAmount)), { if (free) onAct(BenefitsViewModel.BEET_HARVEST) }, look = if (grow) BeetButtonLook.LINE else BeetButtonLook.MAIN,
            loading = caring == BenefitsViewModel.BEET_HARVEST, tag = "beet.harvest",
        ) else BeetCareButtons(b, g, caring, free, onAct, on.onSnack)
    }
}

@Composable
private fun BeetCareButtons(b: BenefitBeet, g: BeetGrowth, caring: String?, free: Boolean, onAct: (String) -> Unit, onSnack: () -> Unit) {
    val slot = remember(b, g) { BeetSnackSlot.of(b, g) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BeetButton(
            stringResource(if (b.wateredToday) R.string.earn_beet_water_done else R.string.earn_beet_water), { if (free) onAct(BenefitsViewModel.BEET_WATER) }, Modifier.weight(1f),
            enabled = BeetCare.canWater(b), loading = caring == BenefitsViewModel.BEET_WATER, tag = "beet.water",
        )
        BeetButton(slot.text.text(), { if (free) onSnack() }, Modifier.weight(1f), BeetButtonLook.LINE, enabled = slot.enabled, loading = caring == BenefitsViewModel.BEET_NUTRIENT, tag = "beet.snack")
    }
}

/** 혜택 화면의 비트 스토어 카드. */
@Composable
internal fun BeetStoreCard(onOpen: () -> Unit) = BeetPanel(Modifier.testTag("beet.store.card")) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.beet_store_title), style = AppTypography.Section16, color = AppColors.TextHead)
            Text(stringResource(R.string.beet_store_card_sub), style = AppTypography.Sub13, color = AppColors.TextSub)
        }
        BeetSmallButton(stringResource(R.string.beet_store_card_go), onOpen, "beet.store.open")
    }
}
