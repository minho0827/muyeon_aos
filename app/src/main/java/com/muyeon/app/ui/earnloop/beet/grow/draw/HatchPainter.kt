package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.graphics.Canvas
import android.graphics.Path
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetHatch
import com.muyeon.app.ui.earnloop.beet.grow.motion.TAU
import com.muyeon.app.ui.earnloop.beet.grow.motion.clamp01
import com.muyeon.app.ui.earnloop.beet.grow.motion.ease
import com.muyeon.app.ui.earnloop.beet.grow.motion.hash
import com.muyeon.app.ui.earnloop.beet.grow.motion.lerp
import com.muyeon.app.ui.earnloop.beet.grow.motion.rad
import com.muyeon.app.ui.earnloop.beet.grow.motion.step
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** 알 깨우기의 빛 — 이음새 틈 · 새어 나오는 빛 · 갈라진 껍데기 · 작은 반짝이. 갈색 금 선은 쓰지 않는다. */
internal class HatchPainter(private val b: Brushes) {
    private val warm = Glow(floatArrayOf(0f, .5f, 1f), 0xBFFFE8BA, 0x57FFC4D6, 0x00FFC4D6)
    private val halo = Glow(floatArrayOf(.12f, .56f, 1f), 0xF2FFF8E2, 0x80FFD8D6, 0x00FFD8E2)
    private val beamPink = Glow(floatArrayOf(.18f, 1f), 0x99FFCEDC, 0x00FFE6D2)
    private val beamGold = Glow(floatArrayOf(.18f, 1f), 0x99FFE2B0, 0x00FFE6D2)
    private val spark = Glow(null, 0xB3FFAAC8, 0x00FFAAC8)
    private val path = Path()
    private val star = Path().apply { for (k in 0 until 8) { val a = TAU * k / 8; val q = if (k % 2 == 1) .42 else 1.7; val x = (q * cos(a)).toFloat(); val y = (q * sin(a)).toFloat(); if (k == 0) moveTo(x, y) else lineTo(x, y) }; close() }
    private val lidClip = half(-90f)
    private val cupClip = half(470f)

    private fun half(edge: Float) = Path().apply {
        SEAM.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat()) }
        lineTo(460f, edge); lineTo(-70f, edge); close()
    }

    /** 벌어진 틈과 그 사이의 빛 — 몸 그림 위에만 얹는다([atop] 한 겹 안). */
    fun cracks(c: Canvas, crack: Double, leak: Double) {
        val reach = 26 + 118 * crack; val wide = 2 + 7 * crack + 7 * leak; val soft = .35 + .65 * leak
        b.glow(c, warm, MID, 185.0, 60 + 110 * leak, 60 + 110 * leak, leak)
        path.rewind()
        fun half(x: Double) = wide * max(.0, 1 - ((x - MID) / reach) * ((x - MID) / reach))
        var first = true
        for (i in 0..40) { val x = MID + reach * (i / 20.0 - 1); if (x <= 22 || x >= 338) continue; val y = (seam(x) - half(x)).toFloat(); if (first) { path.moveTo(x.toFloat(), y); first = false } else path.lineTo(x.toFloat(), y) }
        for (i in 40 downTo 0) { val x = MID + reach * (i / 20.0 - 1); if (x > 22 && x < 338) path.lineTo(x.toFloat(), (seam(x) + half(x)).toFloat()) }
        path.close(); shine(c, soft)
        SPLITS.forEach { s ->
            val u = ease(clamp01((crack - s[3]) / .2)); if (u <= 0) return@forEach
            val x = s[0]; val y = seam(x); val w = 1.6 + 2.6 * leak; val tx = lerp(x, s[1], u); val ty = lerp(y, s[2], u); val mx = lerp(x, s[1], u * .5) + (if (s[1] > x) -5 else 5) * u; val my = lerp(y, s[2], u * .5)
            path.rewind(); path.moveTo((x - w).toFloat(), y.toFloat()); path.quadTo((mx - w * .7).toFloat(), my.toFloat(), tx.toFloat(), ty.toFloat()); path.quadTo((mx + w * .7).toFloat(), my.toFloat(), (x + w).toFloat(), y.toFloat()); path.close()
            shine(c, soft * .8)
        }
    }

    /** 번지는 빛 — 넓고 옅은 선부터 좁고 진한 선까지 겹친다. */
    private fun shine(c: Canvas, soft: Double) {
        RINGS.forEach { (w, color, o) -> b.line.shader = null; b.line.color = color; b.line.alpha = Brushes.byte(o * soft); b.line.strokeWidth = w; c.drawPath(path, b.line) }
        c.drawPath(path, b.plain(CORE, .96))
    }

    /** 알 둘레로 퍼지는 부드러운 빛과 빛줄기. */
    fun leak(c: Canvas, leak: Double, beams: Double = leak) {
        val r = 150 + 95 * leak
        b.glow(c, halo, MID, 190.0, r, r, leak)
        BEAMS.forEachIndexed { i, d ->
            val a = rad(d); val len = (165 + 24 * (i % 3)) * (.6 + .4 * beams); val w = rad(5.0 + i % 3 * 2)
            path.rewind(); path.moveTo(0f, 0f); path.lineTo(cos(a - w).toFloat(), sin(a - w).toFloat()); path.lineTo(cos(a + w).toFloat(), sin(a + w).toFloat()); path.close()
            if (beams <= .003) return@forEachIndexed
            c.save(); c.translate(MID.toFloat(), 185f); c.scale(len.toFloat(), len.toFloat()); c.drawPath(path, b.light((if (i % 2 == 1) beamGold else beamPink).shader, beams)); c.restore()
        }
    }

    /** 갈라진 껍데기 반쪽 — 뚜껑은 들리고, 아래쪽은 남았다가 제자리에서 투명해진다. [egg] 는 갈라지기 직전의 알을 그린다. */
    fun shell(c: Canvas, s: Double, lid: Boolean, scale: Double, egg: (Canvas, Double) -> Unit) {
        val e = if (lid) 1 - (1 - clamp01(s / BeetHatch.LID_SEC)).pow(1.8) else .0
        val v = if (lid) .0 else step(BeetHatch.SHELL_FROM, BeetHatch.SHELL_TO, s)
        val o = if (lid) 1 - step(.35, 1.0, s / BeetHatch.LID_SEC) else 1 - v
        if (o <= .003) return
        val k = (scale * (1 + .12 * v)).toFloat()
        c.save(); c.scale(k, k, 175f, 368f)
        c.translate((MID + 14 * e).toFloat(), (185 - 78 * e).toFloat()); c.rotate((13 * e).toFloat()); c.translate(-MID.toFloat(), -185f)
        c.clipPath(if (lid) lidClip else cupClip); egg(c, o); c.restore()
    }

    /** 틈에서 사르르 퍼지는 물방울 다섯과 아주 작은 반짝이. [s] 는 뚜껑이 열린 뒤 초. */
    fun motes(c: Canvas, s: Double) = MOTES.forEach { m ->
        val u = (s - m.at) / (BeetHatch.MOTE_SEC - .4); if (u <= 0 || u >= 1) return@forEach
        val d = (1 - (1 - u).pow(2.2)) * 1.05; val x = m.x + m.vx * d + 4 * sin(TAU * (u + m.ph)); val y = m.y + m.vy * d; val o = clamp01(u / .12) * (1 - step(.55, 1.0, u))
        if (m.big) return@forEach b.bubble(c, x, y, m.r * (.6 + .4 * ease(clamp01(u / .3))), o, BubbleTint.PEARL)
        val r = m.r * (.6 + .4 * sin(TAU * (u * 3 + m.ph))) * 1.6; if (r <= .05) return@forEach
        b.glow(c, spark, x, y, r * 2 + 4, r * 2 + 4, o)
        c.save(); c.translate(x.toFloat(), y.toFloat()); c.scale(r.toFloat(), r.toFloat()); c.drawPath(star, b.plain(Brushes.WHITE, o)); c.restore()
    }

    private class Mote(val big: Boolean, val at: Double, val x: Double, val y: Double, val vx: Double, val vy: Double, val r: Double, val ph: Double)

    private companion object {
        const val MID = 178.0
        const val CORE = 0xFFFFFBF0.toInt()
        val SEAM = listOf(20 to 180, 50 to 184, 70 to 192, 92 to 183, 112 to 187, 136 to 174, 158 to 181, 180 to 194, 205 to 185, 222 to 189, 248 to 175, 270 to 181, 292 to 190, 340 to 183)
        /** 이음새에서 뻗은 짧은 틈 [x, 끝 x, 끝 y, 나타나는 때]. */
        val SPLITS = listOf(doubleArrayOf(137.0, 124.0, 134.0, .34), doubleArrayOf(181.0, 172.0, 232.0, .5), doubleArrayOf(248.0, 262.0, 146.0, .64), doubleArrayOf(92.0, 82.0, 214.0, .8))
        val BEAMS = listOf(-158.0, -128.0, -98.0, -64.0, -28.0, 18.0, 152.0, 196.0)
        val RINGS = listOf(
            Triple(34f, 0xFFFF96BE.toInt(), .07), Triple(24f, 0xFFFF96BE.toInt(), .1), Triple(16f, 0xFFFFCE78.toInt(), .16), Triple(9f, 0xFFFFCE78.toInt(), .26), Triple(4.5f, 0xFFFFF4D6.toInt(), .6),
        )
        val MOTES = List(23) { i ->
            fun h(k: Int) = hash(i * 5.1 + k)
            val big = i < 5; val a = if (big) rad(doubleArrayOf(-150.0, -112.0, -72.0, -34.0, 8.0)[i]) else TAU * h(1); val v = if (big) 74 + 26 * h(2) else 60 + 80 * h(2)
            Mote(big, if (big) i * .05 else h(3) * .35, MID + 60 * cos(a), 190 + 34 * sin(a), v * cos(a), v * sin(a) * .85 - 14, if (big) doubleArrayOf(13.0, 8.5, 11.0, 7.0, 9.5)[i] else 1.3 + 1.5 * h(4), h(5))
        }
        fun seam(x: Double): Double {
            val i = SEAM.indexOfFirst { it.first >= x }.coerceAtLeast(1); val (ax, ay) = SEAM[i - 1]; val (bx, by) = SEAM[i]
            return lerp(ay.toDouble(), by.toDouble(), clamp01((x - ax) / (bx - ax)))
        }
    }
}
