package com.muyeon.app.ui.jobposting.power

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.muyeon.domain.model.recruit.PowerIcon

/**
 * ★ 2026-12-18 파워 공고 아이콘 6 + 체크 — 무용연이 직접 그린 그림(기획 시뮬레이션 SVG 24×24 그대로). 시스템 아이콘 안 씀.
 *   색은 Icon(tint) 로 준다(채움 · 선 모두 같은 색).
 */
object PowerIcons {
    private fun vector(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.fill(d: String) =
        addPath(addPathNodes(d), fill = SolidColor(Color.Black))

    private fun ImageVector.Builder.line(d: String, width: Float, round: Boolean = true) =
        addPath(
            addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = if (round) StrokeCap.Round else StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,
        )

    val Mega: ImageVector by lazy {
        vector("power.mega") {
            fill("M3 10v4h3l6 4V6L6 10H3z")
            line("M15 9c1.2 1.6 1.2 4.4 0 6M17.5 7c2.4 2.8 2.4 7.2 0 10", 2f)
        }
    }
    val Bolt: ImageVector by lazy { vector("power.bolt") { fill("M13 2L4 14h7l-1 8 9-12h-7l1-8z") } }
    val Star: ImageVector by lazy { vector("power.star") { fill("M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3 6.1 20.6l1.3-6.6L2.5 9.4l6.6-.8z") } }
    val Heart: ImageVector by lazy {
        vector("power.heart") { fill("M12 21s-7.5-4.6-9.4-9.2C1.2 8.4 3.3 5 6.8 5c2 0 3.5 1.1 4.2 2.4h2C13.7 6.1 15.2 5 17.2 5c3.5 0 5.6 3.4 4.2 6.8C19.5 16.4 12 21 12 21z") }
    }
    val Note: ImageVector by lazy {
        vector("power.note") {
            line("M9 17.5V5l11-2.5v12.5", 2.2f, round = false)
            fill("M3.7 17.5a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z")
            fill("M14.7 15a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z")
        }
    }
    val Crown: ImageVector by lazy { vector("power.crown") { fill("M3 8l4.5 4L12 5l4.5 7L21 8l-2 11H5z") } }

    /** 체크 칸의 체크(흰 선 3). */
    val Check: ImageVector by lazy { vector("power.check") { line("M5 12.5l4.5 4.5L19 7.5", 3f) } }

    fun of(icon: PowerIcon): ImageVector = when (icon) {
        PowerIcon.MEGA -> Mega
        PowerIcon.BOLT -> Bolt
        PowerIcon.STAR -> Star
        PowerIcon.HEART -> Heart
        PowerIcon.NOTE -> Note
        PowerIcon.CROWN -> Crown
    }
}
