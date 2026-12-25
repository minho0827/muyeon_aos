package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** 움직임 계산에 쓰는 작은 함수들(기획안 motion.js 와 같은 식). 때는 초, 각도는 도. */
internal const val TAU = PI * 2

internal fun ease(u: Double) = u * u * (3 - 2 * u)
internal fun lerp(a: Double, b: Double, u: Double) = a + (b - a) * u
internal fun clamp01(u: Double) = u.coerceIn(0.0, 1.0)
internal fun step(a: Double, b: Double, v: Double) = ease(clamp01((v - a) / (b - a)))
internal fun wave(t: Double, sec: Double, phase: Double = 0.0) = sin(TAU * (t / sec + phase))
internal fun rad(deg: Double) = deg * PI / 180

/** 같은 n 은 늘 같은 0~1 값. */
internal fun hash(n: Double): Double { val v = sin(n * 127.1 + 11.7) * 43758.5453; return v - floor(v) }

/** 때 · 값 · 때 · 값 … 사이를 부드럽게 잇는다. 프레임마다 불리므로 표([Keys])는 미리 만들어 둔다. */
internal class Keys(private vararg val list: Double) {
    operator fun invoke(u: Double): Double {
        var t0 = list[0]; var v0 = list[1]
        if (u <= t0) return v0
        var i = 2
        while (i < list.size) {
            val t = list[i]; val v = list[i + 1]
            if (u <= t) return lerp(v0, v, ease((u - t0) / (t - t0)))
            t0 = t; v0 = v; i += 2
        }
        return v0
    }
}
