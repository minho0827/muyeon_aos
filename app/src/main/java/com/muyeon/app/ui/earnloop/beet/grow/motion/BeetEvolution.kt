package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/** 진화 장면의 한 순간. [grown] 다음 모습인지, [flash] 빛 진하기, [flashR] 화면 폭에 대한 빛 반지름. */
internal class EvolutionFrame(val grown: Boolean, val flash: Double, val flashR: Double, val done: Boolean, val pose: BeetPose)

/** 한 번의 진화 — 언제 바뀌고 언제 바닥에 닿고 언제 끝나나. 단계마다 다른 것은 [of] 로 고른다. */
internal sealed class BeetEvolution(val from: Int, val swapAt: Double, val touchAt: Double, val end: Double) {
    val to = from + 1
    abstract fun at(t: Double): EvolutionFrame

    protected fun flashR(t: Double) = .45 * lerp(.5, 1.05, step(.2, 2.0, t))

    protected fun after(t: Double, flash: Double, landSec: Double, early: Double, land: BeetPose, aura: Double): EvolutionFrame {
        val since = t - swapAt
        val k = ease(clamp01((since - landSec + early) / SETTLE_SEC)); val i = BeetIdle.pose(to, t)
        val master = to == 5
        val ring = if (master) clamp01((since - .6) / HALO_SEC) else 1.0
        val pose = land.copy(
            turn = i.turn * k, y = land.y + i.y * (if (master) step(.25, 1.5, since) else k), sx = land.sx * lerp(1.0, i.sx, k), sy = land.sy * lerp(1.0, i.sy, k),
            head = i.head * k, tilt = i.tilt * k, close = max(land.close, if (k >= 1) i.close else .0), haloIn = ease(ring), haloTurn = i.haloTurn, glow = i.glow,
            sheen = if (master) i.sheen + sin(PI * ring) else i.sheen, aura = aura,
        )
        return EvolutionFrame(true, flash, flashR(t), t >= end, pose)
    }

    /** 알 깨우기(4.0초). */
    object Hatch : BeetEvolution(1, BeetHatch.SWAP_AT, BeetHatch.SWAP_AT + BeetHatch.TOUCH_AT, BeetHatch.END) {
        override fun at(t: Double): EvolutionFrame =
            if (t < swapAt) EvolutionFrame(false, .0, flashR(t), false, BeetHatch.egg(t))
            else after(t, .0, BeetHatch.LAND_SEC, .3, BeetHatch.popOut(t - swapAt), .0)
    }

    /** 나머지 진화(3.5초) — 빛 모으기 → 갸웃하는 동안 빛이 번짐 → 크기 100 → 72 → 100% 로 새 모습 → 눌림 · 반동 · 안착. 한 바퀴 돌지 않고 떨지 않는다. */
    class Grow(from: Int) : BeetEvolution(from, 2.0, 2.25, 3.5) {
        override fun at(t: Double): EvolutionFrame = if (t < swapAt) before(t) else {
            val since = t - swapAt
            after(t, FLASH(t), .9, .0, land(since), 1 - step(.2, 1.3, since))
        }

        private fun before(t: Double): EvolutionFrame {
            val w = SWAY(t); val i = BeetIdle.pose(from, t); val gather = step(.0, .7, t); val views = BeetIdle.canTurn(from)
            val pose = i.copy(
                close = .0, turn = if (views) -22 * w else i.turn, roll = if (views) .0 else .45 * .9 * w, head = (if (views) 4 else 5) * w, tilt = (if (views) .7 else .8) * w,
                scale = 1 + .04 * gather - (1.04 - DIP) * step(1.72, swapAt, t), blush = .5 * gather, sheen = .5 + .7 * gather, white = .9 * step(1.55, swapAt, t), aura = gather,
            )
            return EvolutionFrame(false, FLASH(t), flashR(t), false, pose)
        }

        private fun land(s: Double): BeetPose {
            val at = touchAt - swapAt; val k = PRESS(s)
            return BeetPose(
                y = if (s < at) -14 * (1 - (s / at) * (s / at)) else .0, scale = lerp(DIP, 1.0, step(.0, at, s)), white = .9 * (1 - step(.0, .42, s)),
                sx = 1 + .13 * k, sy = 1 - .14 * k, ear = EAR(s),
            )
        }
    }

    companion object {
        private const val DIP = .72
        private const val SETTLE_SEC = .6
        private const val HALO_SEC = .9
        private val FLASH = Keys(.0, .0, .7, .3, 1.6, .78, 1.95, .95, 2.08, .95, 2.7, .0)
        private val SWAY = Keys(.0, .0, .4, -1.0, .95, 1.0, 1.4, .0)
        private val PRESS = Keys(.23, .0, .4, 1.0, .58, -.45, .9, .0)
        private val EAR = Keys(.0, .5, .25, .4, .4, -.35, .65, .1, .9, .0)

        fun of(from: Int): BeetEvolution = if (from == 1) Hatch else Grow(from)
    }
}
