package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 그림 한 장의 줄(2px)마다 왼쪽 끝 · 오른쪽 끝. 그림을 읽을 때 한 번만 만든다. */
internal class RowEnds(private val left: DoubleArray, private val right: DoubleArray) {
    fun left(y: Double) = row(left, y)
    fun right(y: Double) = row(right, y)
    fun mirrored() = RowEnds(DoubleArray(ROWS) { 380 - right[it] }, DoubleArray(ROWS) { 380 - left[it] })
    private fun row(e: DoubleArray, y: Double): Double { val v = (y / 2).coerceIn(.0, ROWS - 1.001); val i = v.toInt(); return lerp(e[i], e[i + 1], v - i) }

    companion object {
        const val COLS = 190
        const val ROWS = 210

        /** [solid] (칸, 줄) 이 그림 안쪽인가 — 190×210 칸으로 잰 뒤 부드럽게 다듬는다. */
        fun of(solid: (Int, Int) -> Boolean): RowEnds {
            val l = DoubleArray(ROWS); val r = DoubleArray(ROWS); val has = ArrayList<Int>()
            for (j in 0 until ROWS) {
                val a = (0 until COLS).firstOrNull { solid(it, j) } ?: continue
                val b = (COLS - 1 downTo 0).first { solid(it, j) }
                has += j; l[j] = a * 2.0; r[j] = b * 2 + 2.0
            }
            if (has.isEmpty()) return RowEnds(l, r)
            var q = 0
            for (j in 0 until ROWS) {
                while (q < has.size - 1 && abs(has[q + 1] - j) <= abs(has[q] - j)) q++
                l[j] = l[has[q]]; r[j] = r[has[q]]
            }
            return RowEnds(soften(l), soften(r))
        }
        private fun soften(e: DoubleArray) = DoubleArray(e.size) { j ->
            var s = .0; var m = .0
            for (k in -7..7) { val q = j + k; if (q !in e.indices) continue; val w = exp(-k * k / 14.0); s += e[q] * w; m += w }
            s / m
        }
    }
}

/**
 * 앞모습과 반옆모습 사이를 끊김 없이 잇기(기획안 turn.js) — 두 그림을 줄마다 '사이 윤곽'으로 휘고 앞면 무늬를 도는 쪽으로 밀면서 겹쳐 바꾼다.
 *  [x], [y], [r] 둥근 머리, [neck] 그 아래 몸 반폭, [tail] 이면 S자 꼬리가 좌우로 바뀌는 동안 가운데로 모았다가 편다.
 */
internal class BeetTurn(private val x: Double, private val y: Double, private val r: Double, private val neck: Double, private val tail: Boolean) {
    /** 사이 자리 0(앞) ~ 1(반옆). */
    fun at(turn: Double): Double { val a = fullTurn(turn); return min(min(a, 360 - a), 45.0) / 45 }
    /** 오른쪽을 보나 — 반옆 그림을 좌우로 뒤집어 쓴다. */
    fun right(turn: Double) = fullTurn(turn) > 180
    /** 반옆 그림의 진하기. */
    fun mix(u: Double, right: Boolean) = if (tail && right) step(.32, .68, u) else step(.2, .8, u)

    /** 한 점의 새 가로 자리. [own] 그리는 그림, [front]·[side] 두 그림의 윤곽(side 는 뒤집은 것까지 반영), [half] 반옆 그림인가. */
    fun warp(front: RowEnds, side: RowEnds, half: Boolean, right: Boolean, u: Double, px: Double, py: Double): Double {
        val dy = (py - y) / r; val cap = sqrt(max(.0, 1 - dy * dy)); val hw = maxOf(if (dy > 0) neck else .0, cap * r, 1.0)
        val own = if (half) side else front
        val q = (px - x) / hw
        val to = when {
            q < -1 -> x - hw - (x - hw - px) * min(1.5, wing(wingL(front, py, hw), wingL(side, py, hw), u) / max(1.0, wingL(own, py, hw)))
            q > 1 -> x + hw + (px - x - hw) * min(1.5, wing(wingR(front, py, hw), wingR(side, py, hw), u) / max(1.0, wingR(own, py, hw)))
            else -> x + hw * (q + (if (right) -1 else 1) * (if (half) SLIDE * (1 - u) else -SLIDE * u) * (1 - q * q))
        }
        val narrow = if (tail && right) .48 * sin(PI * u) * step(206.0, 246.0, py) else .0
        return x + (to - x) * (1 - narrow)
    }
    private fun wingL(m: RowEnds, py: Double, hw: Double) = max(.0, x - hw - m.left(py))
    private fun wingR(m: RowEnds, py: Double, hw: Double) = max(.0, m.right(py) - x - hw)
    /** 사라질 쪽(귀 · 꼬리)은 먼저 접히고 새로 나올 쪽은 나중에 펴진다. */
    private fun wing(a: Double, b: Double, u: Double) = if (b < a) lerp(a, b, clamp01(u / .62)) else lerp(a, b, clamp01((u - .38) / .62))

    companion object {
        private const val SLIDE = .36
        val DROP = BeetTurn(190.0, 231.0, 67.0, 20.0, false)
        val MATE = BeetTurn(190.0, 205.0, 118.0, 66.0, false)
        val MASTER = BeetTurn(190.0, 158.0, 71.0, 28.0, true)
    }
}
