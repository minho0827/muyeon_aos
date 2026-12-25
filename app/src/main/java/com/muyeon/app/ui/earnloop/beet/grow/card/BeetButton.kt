package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.flow.collectLatest

/** 버튼 색 한 벌. */
internal enum class BeetButtonLook(val fill: Color, val text: Color, val edge: Color?) {
    MAIN(AppColors.Primary, AppColors.TextHead, null),
    LINE(AppColors.Surface, MuyeonTone.OR700, MuyeonTone.OR300),
}

/** 비트 화면의 버튼 — 누르면 93% 로 눌리고 떼면 말랑하게 튕긴다. [fill] 을 주면 그 비트의 색으로. */
@Composable
internal fun BeetButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, look: BeetButtonLook = BeetButtonLook.MAIN, fill: Color? = null, enabled: Boolean = true, loading: Boolean = false, tag: String? = null,
) {
    val shape = RoundedCornerShape(14.dp); val touch = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().beetPress(touch).heightIn(min = 50.dp).clip(shape).background(if (enabled) fill ?: look.fill else BeetColors.Off)
            .then(if (enabled && look.edge != null) Modifier.border(1.5.dp, look.edge, shape) else Modifier)
            .clickable(touch, ripple(), enabled = enabled && !loading, role = Role.Button, onClick = onClick).then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = Dimensions.spacingS),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = look.text, strokeWidth = 2.dp)
        else Text(text, style = AppTypography.Section16, color = if (enabled) look.text else AppColors.TextSub, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** 줄 끝의 작은 테두리 버튼(구경하기 · 추가하기). */
@Composable
internal fun BeetSmallButton(text: String, onClick: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp); val touch = remember { MutableInteractionSource() }
    Box(
        modifier.beetPress(touch).heightIn(min = 44.dp).widthIn(min = 64.dp).clip(shape).background(AppColors.Surface).border(1.5.dp, MuyeonTone.OR300, shape)
            .clickable(touch, ripple(), role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = Dimensions.spacingM),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = AppTypography.Body14SemiBold, color = MuyeonTone.OR700, maxLines = 1) }
}

/** 테두리 없는 글 버튼(나중에 고르기 · 닫기). */
@Composable
internal fun BeetTextButton(text: String, onClick: () -> Unit, tag: String, enabled: Boolean = true) {
    Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag), contentAlignment = Alignment.Center) {
        Text(text, style = AppTypography.Body14.copy(fontWeight = FontWeight.Medium), color = AppColors.TextSub)
    }
}

/** 누르는 동안 눌린 채로, 떼면 1.05 → .985 → 1 로 튕긴다(0.38초). */
internal fun Modifier.beetPress(touch: InteractionSource): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val still = rememberReduceMotion()
    LaunchedEffect(touch, still) {
        if (still) return@LaunchedEffect
        touch.interactions.collectLatest { i ->
            when (i) {
                is PressInteraction.Press -> scale.animateTo(PRESSED, tween(90))
                is PressInteraction.Release -> { scale.snapTo(PRESSED); scale.animateTo(1f, keyframes { durationMillis = 380; 1.05f at 171; .985f at 285 }) }
                is PressInteraction.Cancel -> scale.animateTo(1f, tween(90))
            }
        }
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

private const val PRESSED = .93f
