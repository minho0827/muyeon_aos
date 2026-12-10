package com.muyeon.app.ui.style.write

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.delay

/**
 * ★ 2026-12-10 격자 위에 떠 있는 비율 캡슐 — 불투명 흰 바탕 · 고른 비율은 검정 바탕 흰 굵은 글자.
 *   [ready](첫 사진이 격자에 보임) 뒤 0.4초에 한 번 커졌다 돌아온다(1 → 1.25 → 1). 해도 되는지는 [claimPop] 이 정한다(한 번만 true).
 *   기기의 애니메이션 배율이 0 이면 하지 않는다.
 */
@Composable
fun StyleRatioCapsule(current: StyleRatio, ready: Boolean, claimPop: () -> Boolean, onPick: (StyleRatio) -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        delay(POP_DELAY_MS)
        if (!claimPop() || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        scale.animateTo(POP_SCALE, tween(POP_UP_MS, easing = FastOutSlowInEasing))
        scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .shadow(8.dp, shape).clip(shape).background(AppColors.Surface).border(1.dp, AppColors.Divider, shape)
            .padding(StyleRatioCapsuleDefaults.Inset).testTag("style.pick.ratio.capsule"),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        StyleRatio.entries.forEach { r -> StyleRatioChip(r, r == current) { onPick(r) } }
    }
}

@Composable
private fun StyleRatioChip(ratio: StyleRatio, on: Boolean, onClick: () -> Unit) {
    val a11y = stringResource(R.string.style_pick_ratio, ratio.label)
    Box(
        Modifier.widthIn(min = 56.dp).heightIn(min = StyleRatioCapsuleDefaults.ChipHeight).clip(RoundedCornerShape(50))
            .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
            .clickable(onClick = onClick).padding(horizontal = Dimensions.spacingM)
            .testTag("style.pick.ratio.${ratio.name}").semantics { selected = on; contentDescription = a11y },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            ratio.label, style = if (on) AppTypography.Chip14Selected else AppTypography.Chip14,
            color = if (on) AppColors.TextOnPrimary else AppColors.TextHead, maxLines = 1, softWrap = false,
        )
    }
}

object StyleRatioCapsuleDefaults {
    val ChipHeight = 44.dp
    val Inset = Dimensions.spacingXS
    val BottomMargin = Dimensions.spacingL
    /** 격자 끝 여백 — 마지막 줄이 캡슐 위로 다 올라오게(글자를 가장 크게 해도 캡슐 높이는 [ChipHeight] 그대로). */
    val GridClearance = BottomMargin + ChipHeight + Inset * 2 + Dimensions.spacingL
}

private const val POP_DELAY_MS = 400L
private const val POP_UP_MS = 220
private const val POP_SCALE = 1.25f

/** 캡슐 강조를 이 화면에서 한 번만 — 상태는 밖(SavedStateHandle)에 둔다. */
class StyleRatioPopGate(private val read: () -> Boolean, private val write: (Boolean) -> Unit) {
    /** 아직이면 true 를 한 번만. */
    fun claim(): Boolean = !read().also { write(true) }

    /** 비율을 이미 눌렀거나 태그 단계에 다녀왔다 — 하지 않는다. */
    fun cancel() = write(true)
}
