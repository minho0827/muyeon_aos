package com.muyeon.app.ui.reqlist

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.muyeon.app.ui.jobposting.power.PowerMotion
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.tan

/**
 * ★ 2026-12-18 [견적 보내기] 반짝임 — 파워 공고 A 와 같은 빛 띠(폭 45% · 기울기 -18도)가 3.2초마다 왼쪽 → 오른쪽 한 번(55~85% 구간).
 *   [enabled] false(이미 보냄) · 기기 '애니메이션 끔'이면 그리지 않는다. 버튼 모양으로 잘린 뒤(clip 다음)에 붙인다.
 */
@Composable
fun Modifier.reqShine(enabled: Boolean): Modifier {
    if (!enabled || rememberReduceMotion()) return this
    val t = rememberInfiniteTransition(label = "reqShine")
    val p = t.animateFloat(0f, 1f, infiniteRepeatable(tween(PowerMotion.A_MS, easing = LinearEasing), RepeatMode.Restart), label = "reqShineP")
    return drawWithContent {
        drawContent()
        val s = PowerMotion.shine(p.value)
        if (s <= 0f || s >= 1f) return@drawWithContent
        val bandW = size.width * .45f
        val left = PowerMotion.shineLeft(p.value) * size.width
        val canvas = drawContext.canvas
        canvas.save()
        canvas.translate(left, size.height / 2)
        canvas.skew(tan(-18 * PI / 180).toFloat(), 0f)
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .6f), Color.Transparent), startX = 0f, endX = bandW),
            topLeft = Offset(0f, -size.height * .7f), size = Size(bandW, size.height * 1.4f),
        )
        canvas.restore()
    }
}
