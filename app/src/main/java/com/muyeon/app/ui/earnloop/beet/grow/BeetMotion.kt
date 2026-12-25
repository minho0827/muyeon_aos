package com.muyeon.app.ui.earnloop.beet.grow

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 비트 자세 하나. 단위: 그림 폭 380 기준 px · 도. 기본값 = 가만히 선 모습. */
data class BeetPose(
    val y: Float = 0f, val rot: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val scale: Float = 1f,
    val eye: Float = 1f, val eyeX: Float = 0f, val eyeSx: Float = 1f, val eyeOn: Boolean = true,
    val glow: Float = 0f, val cheek: Float = 0f, val dropA: Float = 0f, val dropB: Float = 0f,
    val halo: Float = 0f, val haloIn: Float = 1f, val shine: Float = 0f, val white: Float = 0f,
)

enum class BeetPlay { TAP, FEED }

/** 진화 장면 한 순간 — [grown] 이면 다음 모습, [flash] 0..1 은 빛의 진하기 · [flashR] 은 화면 폭에 대한 반지름. */
data class BeetSceneFrame(val grown: Boolean, val pose: BeetPose, val flash: Float, val flashR: Float, val done: Boolean)

/**
 * ★ 2026-12-25 비트 움직임 — 순수 계산(시안 grow/evo/site/motion.js 를 그대로 옮김, iOS BeatMotion 과 같은 숫자).
 *   진화는 떨림 없이 약 2.5초: 한 바퀴 스핀 + 빛 모으기 1.1 → 빛이 퍼지며 바뀜 → 뿅(85 → 108%) · 깊게 짜부 · 튕겨 오름 1.05. 4 → 5 는 착지 뒤 헤일로가 내려온다.
 */
object BeetMotion {
    const val BLINK_EVERY = 4.2f
    private const val BLINK_SEC = .16f
    const val SPIN_SEC = 1.1f
    private const val FLASH_AT = 1f
    private const val FLASH_SEC = .7f
    /** 빛이 가장 밝을 때 다음 모습으로 바꾼다. */
    const val SWAP_AT = 1.36f
    const val LAND_SEC = 1.05f
    private const val TOUCH = .4f
    const val TOUCH_AT = SWAP_AT + LAND_SEC * TOUCH
    private const val HALO_SEC = 1f
    private const val SETTLE_SEC = .6f
    private const val REST_SEC = .1f
    private val DEPTH = floatArrayOf(0f, .86f, .86f, .84f, .42f, .42f)
    private val EYE_TRAVEL = floatArrayOf(0f, 0f, 42f, 88f, 34f, 26f)
    private val TAP_SEC = floatArrayOf(0f, .9f, .75f, 1.1f, 1.1f, 1.6f)
    private val FEED_SEC = floatArrayOf(0f, .9f, .75f, 1.3f, 1.3f, 1.6f)
    private val TAP_BUBBLES = intArrayOf(0, 2, 0, 0, 7, 8)
    private val FEED_BUBBLES = intArrayOf(0, 2, 1, 3, 5, 6)
    const val EVOLVE_BUBBLES = 6

    fun seconds(stage: Int, play: BeetPlay) = (if (play == BeetPlay.TAP) TAP_SEC else FEED_SEC)[stage]
    fun bubbles(stage: Int, play: BeetPlay) = (if (play == BeetPlay.TAP) TAP_BUBBLES else FEED_BUBBLES)[stage]

    private fun s(turns: Float): Float = sin(2 * PI * turns).toFloat()
    private fun wave(t: Float, sec: Float, a: Float = 1f, ph: Float = 0f): Float = a * sin(2 * PI * t / sec + ph).toFloat()
    private fun half(u: Float): Float = sin(PI * u).toFloat()
    fun ease(u: Float) = u * u * (3 - 2 * u)
    private fun lerp(a: Float, b: Float, u: Float) = a + (b - a) * u
    private fun hop(u: Float, h: Float) = -h * 4 * u * (1 - u)

    /** 평소 — 까딱(1) → 통통(3) → 둥둥(4) → 우아한 부유(5). */
    fun idle(stage: Int, t: Float): BeetPose {
        val p = when (stage) {
            1 -> wave(t, 3.6f).let { BeetPose(sx = 1 + .018f * it, sy = 1 + .018f * it, glow = .5f + .5f * it) }
            2 -> wave(t, 2.6f).let { BeetPose(sx = 1 - .024f * it, sy = 1 + .035f * it) }
            3 -> wave(t, 3.4f).let { BeetPose(sx = 1 - .012f * it, sy = 1 + .02f * it) }
            4 -> BeetPose(y = -8 + wave(t, 3.4f, 6f), rot = wave(t, 5.2f, 1.6f), dropA = wave(t, 2.8f, 7f), dropB = wave(t, 4.1f, 10f, 1f))
            else -> BeetPose(y = -10 + wave(t, 4.8f, 8f), rot = wave(t, 7f, 1.1f), sx = 1 + wave(t, 2.4f, .012f), dropA = wave(t, 3.6f, 6f), dropB = wave(t, 5f, 9f, 1f), halo = t / 10)
        }
        val b = t % BLINK_EVERY
        return if (stage > 1 && b < BLINK_SEC) p.copy(eye = 1 - .92f * half(b / BLINK_SEC)) else p
    }

    /** 누르거나(TAP) 물 · 간식을 줬을 때(FEED). [u] 0..1 — 평소 자세 [p] 위에 얹는다. */
    fun act(stage: Int, play: BeetPlay, u: Float, p: BeetPose): BeetPose {
        val fade = 1 - u
        val tap = play == BeetPlay.TAP
        return when (stage) {
            1 -> p.copy(rot = p.rot + (if (tap) 9f else 6f) * s(3 * u) * fade)
            2 -> if (u < .55f) { val v = u / .55f; p.copy(y = p.y + hop(v, 30f), sy = p.sy * (1 + .06f * half(v))) }
            else { val v = (u - .55f) / .45f; val k = s(v) * (1 - v); p.copy(sy = p.sy * (1 - .16f * k), sx = p.sx * (1 + .13f * k)) }
            3 -> if (tap) p.copy(y = p.y + hop((u * 2) % 1f, if (u < .5f) 26f else 16f), rot = p.rot + 6 * half(u), cheek = half(u)) else p.copy(rot = p.rot + 7 * s(4 * u) * fade)
            4 -> if (tap) p.copy(y = p.y + hop((u / .6f).coerceAtMost(1f), 30f), shine = half(u))
            else p.copy(rot = p.rot + 5 * s(5 * u) * fade, sx = p.sx * (1 + .05f * s(8 * u) * fade), shine = half(u))
            else -> p.copy(y = p.y - 14 * half(u), shine = half(u), halo = p.halo + .25f * ease(u))
        }
    }

    /** 제자리 한 바퀴 — 뒤를 보는 동안 눈은 안 보이고, 돌 때 눈이 옆으로 흐른다. */
    fun spin(stage: Int, u: Float): BeetPose {
        val a = 2 * PI * ease(u)
        val c = cos(a).toFloat(); val n = sin(a).toFloat(); val d = DEPTH[stage]
        val side = if (c < 0) -1 else 1
        return BeetPose(
            sx = sqrt(c * c + d * d * n * n) * side, scale = 1 + .07f * ease(u), glow = 1f, white = .92f * ease(u),
            eyeX = n * EYE_TRAVEL[stage] * side, eyeSx = max(.05f, abs(c)), eyeOn = c > .05f,
        )
    }

    /** 뿅 → 내려옴 → 아래로 짜부 → 튕겨 오름 → 100%. */
    fun land(u: Float): BeetPose = when {
        u >= 1f -> BeetPose()
        u < .22f -> ease(u / .22f).let { BeetPose(y = -50 * it, scale = lerp(.85f, 1.08f, it), white = .7f * (1 - it)) }
        u < TOUCH -> ((u - .22f) / (TOUCH - .22f)).let { BeetPose(y = -50 * (1 - it * it), sx = 1 - .05f * it, sy = 1 + .07f * it, scale = lerp(1.08f, 1f, it)) }
        else -> {
            val v = (u - TOUCH) / (1 - TOUCH)
            val k = sin(v * PI * 2.5).toFloat() * (1 - v).pow(1.1f)
            val start = max(0f, 1 - v / .06f)
            BeetPose(y = if (k < 0) k * 84 else 0f, sx = 1 + .32f * k - .05f * start, sy = 1 - .4f * k + .07f * start)
        }
    }

    /** 진화 장면 [t]초. [from] → [to] 는 단계 번호. */
    fun scene(from: Int, to: Int, t: Float): BeetSceneFrame {
        val f = ((t - FLASH_AT) / FLASH_SEC).coerceIn(0f, 1f)
        val flash = when { f <= 0f || f >= 1f -> 0f; f < .45f -> f / .45f; f < .6f -> 1f; else -> (1 - f) / .4f }
        val scale = when { f < .45f -> lerp(.25f, 1.5f, f / .45f); f < .6f -> lerp(1.5f, 1.9f, (f - .45f) / .15f); else -> lerp(1.9f, 2.5f, (f - .6f) / .4f) }
        if (t < SWAP_AT) return BeetSceneFrame(false, spin(from, (t / SPIN_SEC).coerceAtMost(1f)), flash, scale * FLASH_R, false)
        val since = t - SWAP_AT
        val l = land((since / LAND_SEC).coerceAtMost(1f))
        val k = ((since - LAND_SEC) / SETTLE_SEC).coerceIn(0f, 1f)
        val i = idle(to, t)
        val h = if (to == LAST) ((since - LAND_SEC) / HALO_SEC).coerceIn(0f, 1f) else 1f
        val pose = l.copy(
            y = l.y + i.y * k, rot = i.rot * k, sx = l.sx * lerp(1f, i.sx, k), sy = l.sy * lerp(1f, i.sy, k), eye = if (k >= 1f) i.eye else 1f,
            glow = i.glow * k, dropA = i.dropA * k, dropB = i.dropB * k, halo = i.halo, haloIn = ease(h), shine = if (to == LAST) half(h) else 0f,
        )
        return BeetSceneFrame(true, pose, flash, scale * FLASH_R, since >= LAND_SEC + (if (to == LAST) HALO_SEC else REST_SEC))
    }

    const val LAST = 5
    private const val FLASH_R = .45f
}
