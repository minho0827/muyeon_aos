package com.muyeon.app.ui.earnloop.beet.grow.motion

/**
 * 알 깨우기(4.0초, 기획안 hatch.js) — 돌지도 떨지도 않는다. 빛이 모이고 → 이음새가 벌어지고 → 뚜껑이 열리며 빼꼼 나와 눈을 맞추고 →
 *   껍데기만 투명해지며 퍼지고 → 바닥에 뽀잉.
 */
internal object BeetHatch {
    const val SWAP_AT = 1.3
    const val TOUCH_AT = 1.97
    const val LAND_SEC = 2.7
    const val END = 4.0
    const val LID_SEC = .45
    const val SHELL_FROM = 1.55
    const val SHELL_TO = 2.0
    const val LEAK_SEC = 1.1
    const val MOTE_SEC = 1.9
    private const val PEEK = -84.0

    private val crack = Keys(.7, .0, 1.3, 1.0)
    private val leak = Keys(.0, .0, .7, .3, 1.3, 1.0)

    /** t초의 알 자세. */
    fun egg(t: Double): BeetPose {
        val gather = step(.0, .7, t)
        return BeetPose(crack = crack(t), leak = leak(t), glow = .5 + .5 * gather, sheen = .5 + .5 * gather, scale = 1 + .05 * gather + .008 * wave(t, 1.3))
    }

    private val rise = Keys(.08, -8.0, .5, PEEK - 5, .68, PEEK)
    private val press = Keys(TOUCH_AT - .02, .0, TOUCH_AT + .13, 1.0, TOUCH_AT + .31, -.42, TOUCH_AT + .52, .1, TOUCH_AT + .73, .0)
    private val size = Keys(.06, .5, .5, 1.0)
    private val gaze = Keys(.7, .0, .85, -1.0, 1.05, -1.0, 1.2, 1.0, 1.4, .0)
    private val wink = Keys(1.0, .0, 1.09, 1.0, 1.12, 1.0, 1.3, .0)
    private val wide = Keys(.5, .0, .7, 1.0, TOUCH_AT, 1.0, TOUCH_AT + .5, .0)
    private val cheek = Keys(.4, .0, .8, .9, 2.0, .7, 2.7, .0)

    /** 뚜껑이 열린 뒤 t초 — 올라와 눈을 맞추다가 내려앉는다. 닿을 때는 배 밑면만 눌린다. */
    fun popOut(t: Double): BeetPose {
        val y = when {
            t < TOUCH_AT - .3 -> rise(t) + 1.5 * wave(t, 1.1) * step(.7, .9, t)
            t < TOUCH_AT -> { val u = (t - TOUCH_AT + .3) / .3; PEEK * (1 - u * u) }
            else -> 0.0
        }
        val k = press(t)
        return BeetPose(
            x = -12 * (1 - step(1.5, TOUCH_AT, t)), y = y, scale = size(t), white = .3 * (1 - clamp01(t / .4)), look = 3 * gaze(t), close = wink(t),
            eyeS = 1 + .1 * wide(t), blush = cheek(t), flat = .09 * maxOf(0.0, k), sx = 1 + .14 * k, sy = 1 - (if (k > 0) .115 else .16) * k,
        )
    }

    // 배 밑면만 누르기 — 얼굴 아래 구간만 납작해지고 눈 · 볼은 그대로 내려온다.
    private const val FACE = 256.0
    private const val LOW = 56.0
    private const val PRESS = .64
    fun flatX(f: Double, y: Double) = 1 + f * (.09 * step(165.0, 225.0, y) + .13 * step(220.0, 262.0, y) - .05 * step(276.0, 312.0, y))
    fun flatY(f: Double, y: Double) = y + f * PRESS * (if (y < FACE) LOW else 312 - y)
}
