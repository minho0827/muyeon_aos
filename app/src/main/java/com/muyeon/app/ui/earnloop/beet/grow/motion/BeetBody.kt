package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** 몸의 자리(그림 380×420). cx·floor 바닥 중심, hx·hy·hr 얼굴, neck 목, ear 귀 뿌리, orb 꼬리 구슬, shadow 그림자. 없는 것은 null. */
internal class BeetAnatomy(
    val stage: Int, val cx: Double, val floor: Double, val shadow: DoubleArray,
    val hx: Double? = null, val hy: Double? = null, val hr: Double? = null, val neck: Double? = null,
    val earX: Double? = null, val earY: Double = 0.0, val earLow: Double = 0.0, val orb: DoubleArray? = null, val halo: Double = 0.0,
) {
    companion object {
        private fun master(earLow: Double, halo: Double) =
            BeetAnatomy(5, 190.0, 392.0, doubleArrayOf(192.0, 410.0, 64.0), 190.0, 162.0, 71.0, 218.0, 66.0, 122.0, earLow, doubleArrayOf(190.0, 350.0), halo)

        val EGG = BeetAnatomy(1, 175.0, 368.0, doubleArrayOf(175.0, 372.0, 99.0))
        val DROP = BeetAnatomy(2, 190.0, 312.0, doubleArrayOf(190.0, 313.0, 72.0), 190.0, 244.0, 60.0)
        val BEAT = BeetAnatomy(3, 166.0, 353.0, doubleArrayOf(167.0, 355.0, 99.0), 166.0, 244.0, 105.0)
        val MATE = BeetAnatomy(4, 190.0, 400.0, doubleArrayOf(200.0, 402.0, 104.0), 190.0, 205.0, 118.0, 288.0, 112.0, 205.0, 274.0, doubleArrayOf(310.0, 330.0))
        val MASTER = master(176.0, 25.0)
        val MASTER_LAVENDER = master(176.0, 27.0)
        val MASTER_MINT = master(176.0, 23.0)
        /** 스카이는 귀가 아래로 늘어진다. */
        val MASTER_SKY = master(258.0, 18.0)
        private val plain = listOf(EGG, DROP, BEAT, MATE, MASTER)
        fun of(stage: Int) = plain[stage - 1]
    }
}

/** 그림 위의 한 점이 이 자세에서 어디로 가나. 바닥 중심이 늘고 눌리는 기준. 결과는 [x] · [y] 에 둔다(점마다 새 객체를 만들지 않게). */
internal class BeetWarp {
    var x = 0.0; private set
    var y = 0.0; private set

    private fun spin(deg: Double, ox: Double, oy: Double) {
        if (deg == 0.0) return
        val a = rad(deg); val c = cos(a); val n = sin(a); val dx = x - ox; val dy = y - oy
        x = ox + dx * c - dy * n; y = oy + dx * n + dy * c
    }

    fun at(a: BeetAnatomy, p: BeetPose, px: Double, py: Double) {
        x = px; y = py
        val hx = a.hx; val hy = a.hy; val hr = a.hr
        if (hr != null && hx != null && hy != null) {
            val fx = (px - hx) / (hr * .85); val fy = (py - hy) / (hr * .7)
            val f = exp(-1.3 * (fx * fx + fy * fy)); val k = hr / 62
            x += p.look * k * f; y += p.lookY * k * f
        }
        a.orb?.let { o ->
            val fx = (px - o[0]) / 34; val fy = (py - o[1]) / 34
            val f = exp(-(fx * fx + fy * fy) * 1.2) * p.front
            x += p.orbX * f; y += p.orbY * f
        }
        if (a.earX != null && hx != null) ear(a, p, hx, a.earX, px, py)
        val top = when { a.neck != null -> 1 - step(a.neck - 16, a.neck + 26, py); hr != null && hy != null -> 1 - step(hy - hr * .9, a.floor, py); else -> 0.0 }
        spin(p.head * top, hx ?: a.cx, a.neck ?: (a.floor - 20))
        val upper = if (a.neck != null) 1 - step(a.neck, a.floor - 40, py) else 1 - step(a.floor - 170, a.floor, py)
        spin((p.twist + p.push) * upper, a.cx, a.neck?.plus(62) ?: a.floor)
        spin(p.tilt + (if (a.stage == 1) p.head else 0.0), a.cx, a.floor)
        val thin = 1 - min(.04, abs(p.look) * .006)
        if (p.flat != 0.0) { x = a.cx + (x - a.cx) * BeetHatch.flatX(p.flat, py); y = BeetHatch.flatY(p.flat, y) }
        x = a.cx + (x - a.cx) * p.sx * thin * p.scale + p.x
        y = a.floor + (y - a.floor) * p.sy * p.scale + p.y
    }

    private fun ear(a: BeetAnatomy, p: BeetPose, hx: Double, earX: Double, px: Double, py: Double) {
        val side = if (px < hx) -1 else 1
        val w = step(earX, earX + 34, abs(px - hx)) * (1 - step(a.earLow, a.earLow + 16, py)) * p.front
        if (w == 0.0) return
        val fold = p.ear * w; val ox = hx + side * earX
        x = ox + (x - ox) * (1 - .3 * fold)
        spin(side * (16 * fold + p.earDrop * w) + p.earLag * w, ox, a.earY)
    }
}

/** 그림자 — 높이 뜰수록 작고 연하게, 눌리면 넓고 진하게. */
internal object BeetShadow {
    fun size(p: BeetPose) = (1 - .38 * lift(p)) * (1 + (p.sx - 1) * 1.5)
    fun alpha(p: BeetPose) = maxOf(.1, .5 - .32 * lift(p) + (p.sx - 1) * 1.2)
    private fun lift(p: BeetPose) = clamp01(-p.y / 60)
}
