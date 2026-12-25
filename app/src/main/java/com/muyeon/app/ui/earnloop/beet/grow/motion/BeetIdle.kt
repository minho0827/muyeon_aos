package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/** 가만히 있을 때 — 숨쉬기 · 깜빡임 · 가끔 옆을 슬쩍 보기. */
internal object BeetIdle {
    /** 단계마다 [주기, 가로 폭, 세로 폭]. */
    private val breath = arrayOf(doubleArrayOf(2.8, .0, .0), doubleArrayOf(2.2, .025, -.025), doubleArrayOf(2.2, .014, -.016), doubleArrayOf(2.0, .018, -.022), doubleArrayOf(2.6, .006, -.008))
    private val sway = doubleArrayOf(.0, 3.0, 3.5, 3.5, 4.0)
    private val peek = Keys(.0, .0, .4, 1.0, 1.7, 1.0, 2.15, .0)

    /** 반옆 그림이 있는 비트(방울 · 메이트 · 마스터). */
    fun canTurn(stage: Int) = stage == 2 || stage >= 4

    /** 3~5초마다 깜빡임. 감는 시간(.08)보다 뜨는 시간(.16)이 길다. */
    fun blink(t: Double): Double {
        val n = floor(t / 4); val s = t - n * 4 - 1.2 - hash(n)
        return when { s < 0 || s > .27 -> .0; s < .08 -> ease(s / .08); s < .11 -> 1.0; else -> 1 - ease((s - .11) / .16) }
    }

    /** 11초에 한 번쯤 45° 까지만 옆을 본다. */
    fun glance(t: Double): Double { val n = floor(t / 11); return (if (hash(n + 3) > .5) 45 else -45) * peek(t - n * 11 - 6.4) }

    fun pose(stage: Int, t: Double): BeetPose {
        val (sec, bx, by) = breath[stage - 1]
        val b = wave(t, sec); val lean = sway[stage - 1]; val off = if (stage == 2) .005 else .0
        return BeetPose(
            y = when (stage) { 5 -> -9 + 5 * wave(t, sec, .1); 4 -> -2.2 * max(.0, -b); else -> .0 },
            sx = 1 + off + bx * b, sy = 1 - off + by * b, scale = if (stage == 1) 1.01 + .01 * b else 1.0,
            head = lean * wave(t, 6.6), tilt = lean * .16 * wave(t - .15, 6.6), sheen = .5 + .5 * wave(t, 3.4), glow = .5 + .5 * b, haloTurn = t / 8,
            close = if (stage > 1) blink(t) else .0, turn = if (canTurn(stage)) glance(t) else .0,
        )
    }

    /** 앞을 보는 정도 — 26° 부터는 0. */
    fun facing(turn: Double): Double { val a = fullTurn(turn); return 1 - step(8.0, 26.0, minOf(a, 360 - a)) }
}

internal fun fullTurn(a: Double) = ((a % 360) + 360) % 360

/** 눈 · 볼은 기우는 쪽으로 먼저 가고, 귀 · 고리 · 꼬리 구슬은 0.11초 늦게 따라온다. [at] 은 그때의 자세를 주는 함수. */
internal object BeetFollow {
    const val LAG = .11

    inline fun pose(t: Double, at: (Double) -> BeetPose): BeetPose {
        val now = at(t)
        return join(now, at(t - LAG))
    }

    fun join(p: BeetPose, o: BeetPose): BeetPose {
        val now = p.leaning(); val was = o.leaning()
        val lead = (now * .45 + (now - was) * .35).coerceIn(-3.4, 3.4)
        return p.copy(
            look = p.look * .8 + lead, lean = now, earLag = ((was - now) * 1.3).coerceIn(-14.0, 14.0),
            earDrop = ((o.y - p.y) * .75 + (p.sy - o.sy) * 55).coerceIn(-16.0, 16.0), orbX = (was - now) * .9, orbY = ((o.y - p.y) * .4).coerceIn(-9.0, 9.0),
            haloLean = was, haloY = o.y, haloLook = o.look + 6 * sin(o.roll), front = BeetIdle.facing(p.turn),
        )
    }
}
