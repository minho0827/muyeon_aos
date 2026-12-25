package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.floor
import kotlin.math.sin

/** 메이트 · 마스터 둘레에 늘 떠 있는 물방울. 길마다 오르는 모양이 다르다. */
internal fun interface BeetAmbient {
    /** t초의 물방울마다 (x, y, 반지름, 진하기)를 넘긴다. */
    fun each(t: Double, put: (Double, Double, Double, Double) -> Unit)

    companion object {
        private val SIDE = doubleArrayOf(58.0, 322.0, 88.0, 300.0, 40.0, 340.0)
        private val STAR_X = doubleArrayOf(46.0, 74.0, 58.0, 96.0, 334.0, 306.0, 326.0, 290.0)
        private val STAR_Y = doubleArrayOf(330.0, 282.0, 236.0, 366.0, 346.0, 300.0, 250.0, 378.0)
        private val SPREAD = doubleArrayOf(.0, 9.0, -7.0)

        private inline fun rise(t: Double, n: Int, sec: Double, f: (Int, Double, Double) -> Unit) {
            for (i in 0 until n) { val v = t / sec + i.toDouble() / n; val c = floor(v); f(i, v - c, hash(c * 7.3 + i)) }
        }
        private fun fade(u: Double, a: Double = .15) = clamp01(u / a) * (1 - step(.8, 1.0, u))
        private inline fun ((Double, Double, Double, Double) -> Unit).show(x: Double, y: Double, r: Double, o: Double) { if (o > .02) this(x, y, r, o) }

        /** 피치 — 완만한 S자. */
        val PEACH = BeetAmbient { t, put -> rise(t, 5, 6.2) { i, u, h -> put.show(SIDE[i] + 13 * sin(TAU * (u * 1.1 + h)), 384 - 230 * u, 5 + 5 * h, .85 * fade(u)) } }
        /** 스카이 — 좌우에서 번갈아 퐁퐁. */
        val SKY = BeetAmbient { t, put ->
            rise(t, 6, 4.2) { i, u, h -> put.show((if (i % 2 == 1) 318 else 62) + (h - .5) * 46 + 4 * sin(TAU * u * 2), 386 - 200 * ease(u) - 20 * u, 4 + 6 * h, .9 * fade(u, .1)) }
        }
        /** 라벤더 — 별자리처럼 천천히 떠 있음. */
        val LAVENDER = BeetAmbient { t, put ->
            for (i in 0 until 8) { val h = hash(i + 40.0); put.show(STAR_X[i] + 7 * wave(t, 9.0, h), STAR_Y[i] + 9 * wave(t, 7.5, h * 2), 2.6 + 4.4 * h, .45 + .4 * wave(t, 4.6, h * 3)) }
        }
        /** 민트 — 작은 탄산이 2~3개씩. */
        val MINT = BeetAmbient { t, put ->
            rise(t, 4, 3.4) { i, u, h ->
                val x = SIDE[i] + (h - .5) * 24; val pop = clamp01((u - .7) / .12)
                for (k in 0 until if (h > .5) 3 else 2) {
                    put.show(x + SPREAD[k] + 2 * sin(TAU * (u * 3 + k / 3.0)), 384 - (150 + 24 * k) * u, (2.4 + k * .8 + 1.6 * h) * (1 + .5 * pop), .9 * clamp01(u / .1) * (1 - pop))
                }
            }
        }
    }
}
