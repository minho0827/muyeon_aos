package com.muyeon.app.ui.jobposting.power

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * ★ 2026-12-18 파워 카드 움직임 계산 — 기획 시뮬레이션(ps.html frame())과 같은 속도 · 구간. 화면 없이 시험한다.
 *   p = 주기 안 진행(0..1).
 */
object PowerMotion {
    const val A_MS = 3200
    const val B_MS = 2600
    const val C_ZOOM_MS = 6000
    const val C_SWAP_MS = 5000
    const val C_SPARK_MS = 2400

    fun ease(x: Float): Float = if (x < .5f) 2 * x * x else 1 - (-2 * x + 2).pow(2) / 2

    /** A — 빛 띠 진행(0 = 왼쪽 밖 · 1 = 오른쪽 밖). 55~85% 구간만 움직인다. */
    fun shine(p: Float): Float = when {
        p < .55f -> 0f
        p > .85f -> 1f
        else -> ease((p - .55f) / .3f)
    }

    /** A — 빛 띠 왼쪽 끝(카드 너비 비율): -60% → 130%. */
    fun shineLeft(p: Float): Float = -0.6f + 1.9f * shine(p)

    /** A — [광고] 칩 크기(60~68% 커지고 68~76% 돌아옴, 최대 1.2배). */
    fun adScale(p: Float): Float {
        val k = when {
            p < .6f -> 0f
            p < .68f -> (p - .6f) / .08f
            p < .76f -> 1 - (p - .68f) / .08f
            else -> 0f
        }
        return 1 + .2f * k
    }

    /** B — 테두리 빛 각도(도). */
    fun ringAngle(p: Float): Float = (p * 360f) % 360f

    /** B — 아이콘 흔들림(도) — 70~86% 에서 ±14도 감쇠. */
    fun wobble(p: Float): Float {
        if (p <= .7f || p >= .86f) return 0f
        val u = (p - .7f) / .16f
        return (sin(u * PI * 3) * 14 * (1 - u)).toFloat()
    }

    /** B — 흰 원 퍼짐(크기, 투명도) — 72% 뒤. 그 전엔 null(안 그림). */
    fun wave(p: Float): Pair<Float, Float>? {
        if (p <= .72f) return null
        val u = (p - .72f) / .28f
        return (1 + 1.8f * u) to (.9f * (1 - u))
    }

    /** C — 배경 확대 정도(0..1). 크기 = 1 + 0.14 × 이 값. */
    fun zoom(p: Float): Float = ((sin(p * 2 * PI) + 1) / 2).toFloat()

    /** C — 두 줄 위치(0 = 첫 줄 · 1 = 둘째 줄). 40~50% 올라가고 90~100% 내려온다. */
    fun swap(p: Float): Float = when {
        p < .4f -> 0f
        p < .5f -> ease((p - .4f) / .1f)
        p < .9f -> 1f
        else -> 1 - ease((p - .9f) / .1f)
    }

    /** C — 반짝이 [i] 밝기(0..1). */
    fun sparkle(p: Float, i: Int): Float = ((sin(p * 2 * PI + i * 2.1) + 1) / 2).toFloat()
}
