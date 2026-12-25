package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 반옆 그림이 없는 비트(알 · 비트)를 두께가 있는 덩어리로 살짝 트는 계산(기획안 solid.js).
 *  윤곽 안에서 ∇²h = -4 를 풀어 √h 를 두께로 쓴다 — 원이면 정확히 공이 된다. 그림 한 장에 한 번만, 뒤에서 계산한다.
 */
internal class BeetSolid private constructor(private val h: DoubleArray, private val w: Int, private val ht: Int) {
    private fun at(px: Double, py: Double) = sample(h, w, ht, 2, px, py)

    /** 그 자리의 두께(px). 다듬으며 번진 가장자리는 도로 깎는다. */
    fun depth(x: Double, y: Double): Double {
        val gx = (at(x + 2.5, y) - at(x - 2.5, y)) / 5; val gy = (at(x, y + 2.5) - at(x, y - 2.5)) / 5
        val z = sqrt(max(.0, at(x, y) - 1.35 * hypot(gx, gy) - 1.5))
        return z * z / (z + 12)
    }

    companion object {
        private const val EYE = 1150.0

        /** 세로축으로 [roll] 만큼 튼 뒤의 자리(원근 포함). */
        fun turnX(x: Double, z: Double, cx: Double, roll: Double): Double { val c = cos(roll); val n = sin(roll); return cx + ((x - cx) * c + z * n) * near(x, z, cx, c, n) }
        fun turnY(x: Double, y: Double, z: Double, cx: Double, cy: Double, roll: Double) = cy + (y - cy) * near(x, z, cx, cos(roll), sin(roll))
        private fun near(x: Double, z: Double, cx: Double, c: Double, n: Double) = EYE / (EYE - (-(x - cx) * n + z * c))

        private fun sample(h: DoubleArray, w: Int, ht: Int, cell: Int, px: Double, py: Double): Double {
            val gx = (px / cell - .5).coerceIn(.0, w - 1.001); val gy = (py / cell - .5).coerceIn(.0, ht - 1.001)
            val i = floor(gx).toInt(); val j = floor(gy).toInt(); val u = gx - i; val n = j * w + i
            return lerp(lerp(h[n], h[n + 1], u), lerp(h[n + w], h[n + w + 1], u), gy - j)
        }

        private fun relax(alpha: (Int, Int) -> Boolean, cell: Int, start: ((Double, Double) -> Double)?, rounds: Int, omega: Double): Triple<DoubleArray, Int, Int> {
            val w = 380 / cell; val ht = 420 / cell; val h = DoubleArray(w * ht); val src = 4.0 * cell * cell
            val inside = ArrayList<Int>()
            for (j in 1 until ht - 1) for (i in 1 until w - 1) if (alpha(i * cell / 2, j * cell / 2)) {
                val n = j * w + i; inside += n
                if (start != null) h[n] = max(.0, start((i + .5) * cell, (j + .5) * cell))
            }
            val at = inside.toIntArray()
            repeat(rounds) { for (n in at) h[n] += omega * ((h[n - 1] + h[n + 1] + h[n - w] + h[n + w] + src) / 4 - h[n]) }
            return Triple(h, w, ht)
        }

        /** [solid] 는 190×210 칸(2px)의 그림 안쪽 여부. */
        fun of(solid: (Int, Int) -> Boolean): BeetSolid {
            val (a, aw, ah) = relax(solid, 4, null, 240, 1.88)
            val (b, w, ht) = relax(solid, 2, { x, y -> sample(a, aw, ah, 4, x, y) }, 50, 1.5)
            var h = b
            repeat(4) {
                val o = DoubleArray(h.size)
                for (j in 1 until ht - 1) for (i in 1 until w - 1) {
                    val n = j * w + i
                    o[n] = (4 * h[n] + 2 * (h[n - 1] + h[n + 1] + h[n - w] + h[n + w]) + h[n - w - 1] + h[n - w + 1] + h[n + w - 1] + h[n + w + 1]) / 16
                }
                h = o
            }
            return BeetSolid(h, w, ht)
        }
    }
}
