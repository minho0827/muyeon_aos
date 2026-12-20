package com.muyeon.app.ui.earnloop.beet

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BeetAnim
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitBeet
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-17 비트 키우기 카드(시안 earn-loop ①) — 비트 · "새싹 n단계 · 수확까지 n칸" · 칸 줄 · 이번 주 월~일 · 버튼.
 *   버튼: [물 주기] [영양제] 같은 크기 한 줄 / 칸이 다 차면 [수확 300P] 한 개. 본인 인증 전(note)이면 모두 막고 안내 한 줄.
 *   움직임: 물·영양제 → 새로 찬 칸이 커지며 채워지고 비트가 튄다 · 수확 → 비트가 커지고 "+300P" 가 떠오른다.
 */
@Composable
fun BeetCard(
    beet: BenefitBeet,
    busy: String?,
    anim: BeetAnim?,
    anchors: RewardAnchors,
    onAct: (String) -> Unit,
    onAnimDone: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val done by rememberUpdatedState(onAnimDone)
    val bounce = remember { Animatable(1f) }
    val cellPop = remember { Animatable(1f) }
    val float = remember { Animatable(0f) }
    LaunchedEffect(anim?.id) {
        val a = anim ?: return@LaunchedEffect
        if (a.kind == BenefitsViewModel.BEET_HARVEST) {
            float.snapTo(0f)
            bounce.snapTo(0.7f)
            kotlinx.coroutines.coroutineScope {
                launch { bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
                launch { float.animateTo(1f, tween(FLOAT_MS, easing = FastOutSlowInEasing)) }
            }
        } else {
            cellPop.snapTo(0.2f)
            kotlinx.coroutines.coroutineScope {
                launch { cellPop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                launch { bounce.animateTo(1.15f, tween(BOUNCE_MS)); bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
            }
        }
        done(a.id)
    }
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter)
            .background(AppColors.Surface, shape).border(1.dp, MuyeonTone.OR200, shape)
            .padding(Dimensions.spacingL).testTag("benefits.beet"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            Box(Modifier.size(BEET_BOX).rewardAnchor(anchors, RewardAnchor.BEET), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.size(BEET_BOX).background(MuyeonTone.OR50, CircleShape))
                // 단계마다 조금씩 커진다(최대 5단계 모습).
                val grow = 0.78f + 0.05f * beet.stage.coerceAtMost(4)
                Image(
                    painterResource(beetImage(beet)), contentDescription = null,
                    modifier = Modifier.size(BEET_BOX).scale(grow * bounce.value).testTag("beet.image"),
                )
                if (anim?.kind == BenefitsViewModel.BEET_HARVEST && float.value in 0.001f..0.999f) {
                    Text(
                        stringResource(R.string.earn_beet_float, PointsFormat.number(anim.amount)), style = AppTypography.Section16, color = MuyeonTone.OR700,
                        modifier = Modifier.offset { IntOffset(0, -(float.value * 60.dp.toPx()).roundToInt()) }.fadeAlpha(1f - float.value).testTag("beet.float"),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(stringResource(R.string.earn_beet_title), style = AppTypography.Section16, color = AppColors.TextHead)
                val left = (beet.goal - beet.cells).coerceAtLeast(0)
                Text(
                    if (beet.canHarvest) stringResource(R.string.earn_beet_stage_ready, beet.stage + 1) else stringResource(R.string.earn_beet_stage, beet.stage + 1, left),
                    style = AppTypography.Sub13, color = MuyeonTone.OR800, maxLines = 1, modifier = Modifier.testTag("beet.stage"),
                )
                if (beet.weekMax > 0) Text(stringResource(R.string.earn_beet_week_count, beet.weekHarvests, beet.weekMax), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
            }
        }
        BeetCells(beet.cells, beet.goal, popIndex = if (anim != null && anim.kind != BenefitsViewModel.BEET_HARVEST) beet.cells - 1 else -1, pop = cellPop.value)
        BeetWeek(beet)
        BeetButtons(beet, busy, onAct)
    }
}

private fun beetImage(b: BenefitBeet): Int = when {
    b.canHarvest -> R.drawable.bit_pose_celebrate
    b.stage <= 0 -> R.drawable.bit_face
    else -> R.drawable.bit_pose_hello
}

/** 칸 줄 — 찬 칸 OR500 · 빈 칸 OR100. 막 찬 칸은 작게 시작해 커진다. */
@Composable
private fun BeetCells(cells: Int, goal: Int, popIndex: Int, pop: Float) {
    Row(
        Modifier.fillMaxWidth().testTag("beet.cells").semantics { contentDescription = "$cells/$goal" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(goal) { i ->
            val filled = i < cells
            Box(
                Modifier.weight(1f).height(CELL_H)
                    .background(MuyeonTone.OR100, RoundedCornerShape(4.dp)),
            ) {
                if (filled) Box(Modifier.fillMaxWidth().height(CELL_H).scale(if (i == popIndex) pop else 1f).background(MuyeonTone.OR500, RoundedCornerShape(4.dp)))
            }
        }
    }
}

/** 이번 주 월~일 — 요일 글자 + 점(수확 = 진한 주황 · 물/영양제 = 주황 · 없음 = 따뜻한 회색). */
@Composable
private fun BeetWeek(beet: BenefitBeet) {
    val labels = listOf(R.string.earn_day_mon, R.string.earn_day_tue, R.string.earn_day_wed, R.string.earn_day_thu, R.string.earn_day_fri, R.string.earn_day_sat, R.string.earn_day_sun)
    Row(Modifier.fillMaxWidth().testTag("beet.week"), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEachIndexed { i, res ->
            val d = beet.week.getOrNull(i)
            val color = when {
                d == null -> MuyeonTone.WARM100
                d.harvested -> MuyeonTone.OR700
                d.watered && d.nutrient -> MuyeonTone.OR500
                d.watered || d.nutrient -> MuyeonTone.OR300
                else -> MuyeonTone.WARM100
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(stringResource(res), style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 1)
                Box(Modifier.size(DOT).background(color, CircleShape))
            }
        }
    }
}

@Composable
private fun BeetButtons(beet: BenefitBeet, busy: String?, onAct: (String) -> Unit) {
    val locked = beet.note != null
    if (beet.canHarvest && !locked) {
        MdButton(
            stringResource(R.string.earn_beet_harvest, PointsFormat.number(beet.harvestAmount)), { onAct(BenefitsViewModel.BEET_HARVEST) },
            enabled = busy == null, loading = busy == BenefitsViewModel.BEET_HARVEST, tag = "beet.harvest",
        )
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        val water = when {
            beet.wateredToday -> stringResource(R.string.earn_beet_water_done)
            else -> stringResource(R.string.earn_beet_water)
        }
        MdButton(
            water, { onAct(BenefitsViewModel.BEET_WATER) }, modifier = Modifier.weight(1f),
            enabled = !locked && busy == null && !beet.wateredToday && !beet.canHarvest, loading = busy == BenefitsViewModel.BEET_WATER, tag = "beet.water",
        )
        val nutrient = when {
            beet.nutrientToday -> stringResource(R.string.earn_beet_nutrient_done)
            else -> stringResource(R.string.earn_beet_nutrient)
        }
        MdButton(
            nutrient, { onAct(BenefitsViewModel.BEET_NUTRIENT) }, modifier = Modifier.weight(1f), filled = false,
            enabled = !locked && busy == null && beet.nutrientAvailable && !beet.nutrientToday, loading = busy == BenefitsViewModel.BEET_NUTRIENT, tag = "beet.nutrient",
        )
    }
    Text(
        stringResource(if (locked) R.string.earn_beet_identity else R.string.earn_beet_hint),
        style = AppTypography.Caption12.copy(fontWeight = if (locked) FontWeight.SemiBold else FontWeight.Normal),
        color = if (locked) MuyeonTone.OR800 else AppColors.TextHint, modifier = Modifier.testTag("beet.caption"),
    )
}

private val BEET_BOX = 72.dp
private val CELL_H = 10.dp
private val DOT = 8.dp
private const val FLOAT_MS = 1100
private const val BOUNCE_MS = 140
