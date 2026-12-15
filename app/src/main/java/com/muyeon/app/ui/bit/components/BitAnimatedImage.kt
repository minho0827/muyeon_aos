package com.muyeon.app.ui.bit.components

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.muyeon.app.ui.bit.BitAnimatorRules
import com.muyeon.app.ui.bit.BitAvatarFrame
import com.muyeon.app.ui.bit.BitAvatarMode
import com.muyeon.app.ui.bit.BitMotion

/**
 * ★ 2026-12-15 움직이는 비트 그림 — 프레임 시계(withFrameNanos)로 [BitAvatarFrame.at] 을 불러 그리기만 한다.
 *   그림이 바뀌면 0.12초 교차 + 0.94 → 1(페이시와 같음). 시스템 '애니메이션 없애기'(배율 0)면 모두 멈춤.
 *   크기는 [modifier] 가 정한다(비율 맞춤).
 */
@Composable
fun BitAnimatedImage(@DrawableRes drawable: Int, mode: BitAvatarMode, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val clock = remember { mutableFloatStateOf(0f) }
    val moving = !reduceMotion && mode != BitAvatarMode.STATIC
    LaunchedEffect(mode, moving) {
        clock.floatValue = 0f
        if (!moving) return@LaunchedEffect
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { now -> clock.floatValue = (now - start) / 1_000_000_000f }
    }

    val pop = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(drawable) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (reduceMotion) return@LaunchedEffect
        pop.snapTo(BitAvatarFrame.POSE_POP_FROM)
        pop.animateTo(1f, tween(BitAvatarFrame.POSE_CHANGE_MS, easing = BitMotion.EaseOut))
    }

    val dp = LocalDensity.current.density
    Box(
        modifier.graphicsLayer {
            // 시계 값은 그리기 단계에서만 읽는다(매 프레임 다시 구성하지 않음).
            val f = BitAvatarFrame.at(mode, clock.floatValue.toDouble(), reduceMotion)
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = f.scale * pop.value
            scaleY = f.scale * pop.value
            translationY = f.offsetYDp * dp
            rotationZ = f.rotationDeg
        },
    ) {
        Crossfade(targetState = drawable, animationSpec = tween(if (reduceMotion) 0 else BitAvatarFrame.POSE_CHANGE_MS), label = "bitPose") { id ->
            Image(painterResource(id), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        BitAnimatorRules.reduceMotion(runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f))
    }
}
