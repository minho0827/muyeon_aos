package com.muyeon.app.ui.earnloop.beet.grow

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BeetAnim
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetGrowth
import com.muyeon.domain.model.points.BenefitBeet
import kotlin.math.roundToInt

/** ★ 2026-12-25 비트 키우기 2안 카드(시안 grow/evo) — 비트 판 · 다섯 단계 · 열매 · 버튼. 서버가 growth 를 줄 때만. */
@Composable
fun BeetGrowthCard(
    beet: BenefitBeet, growth: BeetGrowth, busy: String?, growBusy: Boolean, anim: BeetAnim?, anchors: RewardAnchors,
    onAct: (String) -> Unit, onGrow: () -> Unit, onDex: () -> Unit, onAnimDone: (Long) -> Unit, modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).background(AppColors.Surface, shape).border(1.dp, MuyeonTone.OR200, shape)
            .padding(Dimensions.spacingL).testTag("benefits.beet"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.earn_beet_title), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.weight(1f))
            Text(
                if (growth.dexTotal > 0) stringResource(R.string.beet_grow_dex, growth.dexHave, growth.dexTotal) else stringResource(R.string.beet_grow_dex_open), style = AppTypography.Body14.copy(textDecoration = TextDecoration.Underline), color = AppColors.TextSub,
                modifier = Modifier.clickable(role = Role.Button, onClick = onDex).padding(start = Dimensions.spacingM, top = Dimensions.spacingS, bottom = Dimensions.spacingS).testTag("beet.dex.open"),
            )
        }
        BeetStage(growth, anim, anchors, onAnimDone)
        BeetSteps(growth)
        BeetFruit(beet)
        BeetGrowButtons(beet, growth, busy, growBusy, onAct, onGrow)
    }
}

/** 비트 판 — 누르면 비트가 반응한다. */
@Composable
private fun BeetStage(growth: BeetGrowth, anim: BeetAnim?, anchors: RewardAnchors, onAnimDone: (Long) -> Unit) {
    val art = remember(growth.form) { BeetGrowRules.art(growth.form) }
    val soft by animateColorAsState(art.soft, tween(TINT_MS), label = "beet.soft")
    val pet = rememberBeetPetState()
    val float = remember { Animatable(0f) }
    val done by rememberUpdatedState(onAnimDone)
    LaunchedEffect(anim?.id) {
        val a = anim ?: return@LaunchedEffect
        val harvest = a.kind == BenefitsViewModel.BEET_HARVEST
        pet.play(art.stage, if (harvest) BeetPlay.TAP else BeetPlay.FEED)
        if (harvest) { float.snapTo(0f); float.animateTo(1f, tween(FLOAT_MS, easing = FastOutSlowInEasing)) }
        done(a.id)
    }
    val stroke = stringResource(R.string.beet_grow_pet)
    Column(
        Modifier.fillMaxWidth().background(soft, RoundedCornerShape(18.dp))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stroke) { pet.play(art.stage, BeetPlay.TAP) }
            .padding(vertical = Dimensions.spacingL, horizontal = Dimensions.spacingM).testTag("beet.pet"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.width(PET_W).rewardAnchor(anchors, RewardAnchor.BEET), contentAlignment = Alignment.Center) {
            BeetPet(growth.form, pet, Modifier.fillMaxWidth())
            if (anim?.kind == BenefitsViewModel.BEET_HARVEST && float.value in 0.001f..0.999f) Text(
                stringResource(R.string.earn_beet_float, PointsFormat.number(anim.amount)), style = AppTypography.Title18, color = MuyeonTone.OR700,
                modifier = Modifier.offset { IntOffset(0, -(float.value * 80.dp.toPx()).roundToInt()) }.fadeAlpha(1f - float.value).testTag("beet.float"),
            )
        }
        Text(growth.form.name, style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.testTag("beet.name"))
        Text(growSub(growth), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXXS).testTag("beet.sub"))
        if (growth.waterNeed > 0) Row(
            Modifier.padding(top = Dimensions.spacingS).testTag("beet.waters").semantics { contentDescription = "${growth.waters}/${growth.waterNeed}" },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) { repeat(growth.waterNeed) { i -> Box(Modifier.width(24.dp).height(8.dp).background(if (i < growth.waters) art.strong else AppColors.Surface, RoundedCornerShape(4.dp))) } }
    }
}

@Composable
private fun growSub(g: BeetGrowth): String {
    val left = (g.waterNeed - g.waters).coerceAtLeast(0)
    return when {
        g.canGraduate -> stringResource(R.string.beet_grow_full)
        g.canEvolve -> stringResource(READY_SUB[g.form.stage] ?: R.string.beet_grow_ready)
        else -> stringResource(LEFT_SUB[g.form.stage] ?: R.string.beet_grow_sub_grow, left)
    }
}

/** 알 · 방울 · 비트 · 정령 · 수호신. */
@Composable
private fun BeetSteps(g: BeetGrowth) {
    val strong = remember(g.form) { BeetGrowRules.art(g.form).strong }
    val now = g.form.stage
    Row(Modifier.fillMaxWidth().testTag("beet.steps").semantics { contentDescription = "$now/5" }) {
        stringArrayResource(R.array.beet_grow_steps).forEachIndexed { i, name ->
            val n = i + 1
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    StepLine(if (n == 1) Color.Transparent else if (n <= now) strong else AppColors.Divider)
                    Box(Modifier.size(18.dp).background(if (n == now) strong.copy(alpha = .28f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(10.dp).background(if (n <= now) strong else StepIdle, CircleShape))
                    }
                    StepLine(if (n == 5) Color.Transparent else if (n < now) strong else AppColors.Divider)
                }
                Text(
                    name, style = AppTypography.Sub13.copy(fontWeight = if (n == now) FontWeight.Bold else FontWeight.Normal),
                    color = if (n == now) AppColors.TextHead else AppColors.TextSub, maxLines = 1, modifier = Modifier.padding(top = Dimensions.spacingXXS),
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StepLine(color: Color) = Box(Modifier.weight(1f).height(2.dp).background(color))

/** 열매 — 물 · 간식마다 한 칸, 다 차면 수확. */
@Composable
private fun BeetFruit(b: BenefitBeet) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        Text(stringResource(R.string.beet_grow_fruit), style = AppTypography.Body14, color = AppColors.TextHead)
        Row(Modifier.weight(1f).testTag("beet.cells").semantics { contentDescription = "${b.cells}/${b.goal}" }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(b.goal) { i -> Box(Modifier.size(16.dp).background(if (i < b.cells) MuyeonTone.OR500 else MuyeonTone.OR100, CircleShape)) }
        }
        val left = (b.goal - b.cells).coerceAtLeast(0)
        Text(
            when { b.canHarvest -> stringResource(R.string.beet_grow_fruit_ready); left == 0 -> stringResource(R.string.earn_beet_week_cap); else -> stringResource(R.string.beet_grow_fruit_left, left) },
            style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700, maxLines = 1, modifier = Modifier.testTag("beet.fruit"),
        )
    }
}

@Composable
private fun BeetGrowButtons(b: BenefitBeet, g: BeetGrowth, busy: String?, growBusy: Boolean, onAct: (String) -> Unit, onGrow: () -> Unit) {
    val free = busy == null && !growBusy
    Column(Modifier.heightIn(min = Dimensions.buttonMdHeight), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        val grow = g.canEvolve || g.canGraduate
        if (grow) MdButton(stringResource(GROW_BUTTON[g.form.stage] ?: R.string.beet_grow_btn_new), onGrow, enabled = free, loading = growBusy, tag = "beet.grow")
        if (b.canHarvest) MdButton(
            stringResource(R.string.beet_grow_harvest, PointsFormat.number(b.harvestAmount)), { onAct(BenefitsViewModel.BEET_HARVEST) },
            filled = !grow, enabled = free, loading = busy == BenefitsViewModel.BEET_HARVEST, tag = "beet.harvest",
        )
        else BeetCareButtons(b, busy, free, onAct)
    }
}

@Composable
private fun BeetCareButtons(b: BenefitBeet, busy: String?, free: Boolean, onAct: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        MdButton(
            stringResource(if (b.wateredToday) R.string.earn_beet_water_done else R.string.earn_beet_water), { onAct(BenefitsViewModel.BEET_WATER) }, modifier = Modifier.weight(1f),
            enabled = free && !b.wateredToday, loading = busy == BenefitsViewModel.BEET_WATER, tag = "beet.water",
        )
        val snack = when { b.nutrientToday -> R.string.beet_grow_snack_done; b.nutrientAvailable -> R.string.beet_grow_snack; else -> R.string.beet_grow_snack_wait }
        MdButton(
            stringResource(snack), { onAct(BenefitsViewModel.BEET_NUTRIENT) }, modifier = Modifier.weight(1f), filled = false,
            enabled = free && b.nutrientAvailable && !b.nutrientToday, loading = busy == BenefitsViewModel.BEET_NUTRIENT, tag = "beet.snack",
        )
    }
}

private val READY_SUB = mapOf(1 to R.string.beet_grow_ready_egg, 2 to R.string.beet_grow_ready_drop)
private val LEFT_SUB = mapOf(1 to R.string.beet_grow_sub_egg, 2 to R.string.beet_grow_sub_drop)
private val GROW_BUTTON = mapOf(1 to R.string.beet_grow_btn_egg, 2 to R.string.beet_grow_btn_drop, 3 to R.string.beet_grow_btn_spirit, 4 to R.string.beet_grow_btn_guardian, 5 to R.string.beet_grow_btn_new)
private val PET_W = 186.dp
private val StepIdle = Color(0xFFDAD6DC)
private const val TINT_MS = 500
private const val FLOAT_MS = 1100
