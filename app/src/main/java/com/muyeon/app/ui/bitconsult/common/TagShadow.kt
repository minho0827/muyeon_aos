package com.muyeon.app.ui.bitconsult.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ln

/** 이름표 그림자 두 겹 — y1 흐림2 7% + y6 흐림16 12%. 기기 그림자(elevation)는 색 · 방향이 기종마다 달라 직접 그린다. */
fun Modifier.tagShadow(radius: Dp) = drawBehind {
    softShadow(radius, y = 1.dp, blur = 2.dp, alpha = .07f, steps = 4)
    softShadow(radius, y = 6.dp, blur = 16.dp, alpha = .12f, steps = 28)
}

/** 겹의 간격을 종 모양(정규분포, 폭 = 흐림의 절반)으로 벌린다 — 고르게 벌리면 실기기에서 바깥 끝이 층져 보인다. */
private fun DrawScope.softShadow(radius: Dp, y: Dp, blur: Dp, alpha: Float, steps: Int) {
    val spread = blur.toPx() / 2 * LOGISTIC
    repeat(steps) { i ->
        val p = (i + .5f) / steps
        val grow = spread * ln((1f - p) / p)
        val size = Size(size.width + grow * 2, size.height + grow * 2)
        drawRoundRect(ShadowTint.copy(alpha = alpha / steps), Offset(-grow, y.toPx() - grow), size, CornerRadius((radius.toPx() + grow).coerceAtLeast(0f)))
    }
}

/** 정규분포를 로지스틱으로 바꿀 때 폭의 비(√3/π). */
private const val LOGISTIC = .5513f
private val ShadowTint = Color(0xFF2A1C30)
