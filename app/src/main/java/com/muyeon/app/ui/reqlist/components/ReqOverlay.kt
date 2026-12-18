package com.muyeon.app.ui.reqlist.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** 시안 시트 움직임 — cubic-bezier(.2,.8,.3,1). */
internal val ReqSheetEasing = CubicBezierEasing(.2f, .8f, .3f, 1f)

/**
 * ★ 2026-12-18 목록 화면 안의 시트 자리(필터 · 상세 · 숨기기) — 창을 새로 띄우지 않고 같은 화면 위에 그린다.
 *   그래서 시트 위에 시트가 쌓이지 않고(한 번에 하나), 닫히는 0.28초 동안에도 내용이 남는다.
 *   어둡게 깔린 곳을 누르거나 뒤로 가면 [onDismiss].
 */
@Composable
internal fun BoxScope.ReqOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    dim: Float = .45f,
    durationMs: Int = 300,
    content: @Composable BoxScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(tween(durationMs, easing = ReqSheetEasing)) { it },
        exit = slideOutVertically(tween(durationMs - 40, easing = ReqSheetEasing)) { it },
    ) {
        Box(Modifier, contentAlignment = Alignment.BottomCenter) { content() }
    }
}
