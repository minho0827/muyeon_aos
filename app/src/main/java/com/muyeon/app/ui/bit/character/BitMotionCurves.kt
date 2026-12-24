package com.muyeon.app.ui.bit.character

import kotlin.math.PI
import kotlin.math.cos

/** 한 순간의 모양 — 길이는 판 크기에 대한 비율(위 · 왼쪽이 음수). */
data class Frame(val x: Float = 0f, val y: Float = 0f, val deg: Float = 0f, val scale: Float = 1f, val alpha: Float = 1f)

/** 떠 있는 것의 움직임 — [at] = 시작한 뒤 흐른 초 → 모양. */
enum class PropMotion(val at: (Float) -> Frame) {
    /** 생각 물방울 — 톡 나타나 머물며 떠오르다 옅어진다. 차례 전에는 투명. */
    DROP(BitLoop(2.4f, 0f to Frame(y = .03f, scale = .5f, alpha = 0f), .146f to Frame(scale = 1.08f), .21f to Frame(y = -.001f), .833f to Frame(y = -.012f), 1f to Frame(y = -.027f, alpha = 0f))::at),
    BOB({ t -> Frame(y = .01f - .02f * BitMotionCurves.swing(t, 1.6f)) }),
    TWINKLE({ t -> BitMotionCurves.swing(t, 1.1f).let { Frame(scale = .94f + .10f * it, alpha = .35f + .65f * it) } }),
    /** 느낌표 — 한 번만 톡. */
    POP({ t -> BitLoop(1f, 0f to Frame(scale = .5f, alpha = 0f), .7f to Frame(scale = 1.15f), 1f to Frame()).at((t / .42f).coerceAtMost(.9999f)) }),
    /** 연필 — 오른쪽으로 쓰고 돌아온다. */
    WRITE(BitLoop(.9f, 0f to Frame(), .25f to Frame(.009f, -.0035f, 2f), .5f to Frame(.017f, -.007f), .75f to Frame(.008f, -.002f, -2f), 1f to Frame())::at),
    /** 돋보기 — 오른쪽 눈([EyeMotion.PEEK])과 같이. */
    PEEK(BitMotionCurves.peek::at),
    SWEAT(BitLoop(2.2f, 0f to Frame(y = -.015f, alpha = 0f), .2f to Frame(y = -.003f), .75f to Frame(y = .03f), 1f to Frame(y = .05f, alpha = 0f))::at),
    TEAR({ t -> BitMotionCurves.swing(t, 1.5f).let { Frame(y = .01f * it, alpha = .75f + .25f * it) } }),
    /** 색종이 — 아래에서 톡 터져 내려앉으며 사라진다. */
    CONFETTI(BitLoop(2.6f, 0f to Frame(y = .08f, scale = .6f, alpha = 0f), .18f to Frame(y = -.02f, scale = 1.06f), .75f to Frame(y = .031f, scale = 1.03f), 1f to Frame(y = .05f, scale = 1.02f, alpha = 0f))::at),
}

/** 눈만의 되풀이 — 왼눈 · 오른눈. */
enum class EyeMotion(val left: (Float) -> Frame, val right: (Float) -> Frame) {
    NONE({ Frame() }, { Frame() }),
    /** 하트 두근. */
    PULSE({ Frame(scale = .92f + .18f * BitMotionCurves.swing(it, .9f)) }, { Frame(scale = .92f + .18f * BitMotionCurves.swing(it, .9f)) }),
    /** 화면을 읽듯 좌우로. */
    READ(BitMotionCurves.read::at, BitMotionCurves.read::at),
    /** 돋보기 속 오른눈만. */
    PEEK({ Frame() }, BitMotionCurves.peek::at),
}

/** 되풀이 움직임 — [keys] 는 한 바퀴(0~1) 안의 자리마다의 모양, 사이는 부드럽게 잇는다. */
class BitLoop(private val periodS: Float, private vararg val keys: Pair<Float, Frame>) {
    fun at(t: Float): Frame {
        if (t < 0f) return keys.first().second
        val p = t / periodS % 1f
        val i = keys.indexOfLast { it.first <= p }.coerceIn(0, keys.size - 2)
        val (from, a) = keys[i]
        val (to, b) = keys[i + 1]
        val f = BitMotionCurves.swing((p - from) / (to - from), 1f)
        fun mix(x: Float, y: Float) = x + (y - x) * f
        return Frame(mix(a.x, b.x), mix(a.y, b.y), mix(a.deg, b.deg), mix(a.scale, b.scale), mix(a.alpha, b.alpha))
    }
}

/** 비트 몸 움직임 — 시간 → 모양 순수 함수(SPEC.md 값, 시험 대상). */
object BitMotionCurves {
    const val FLOOR = .91f
    const val TILT_MS = 260
    const val HOP_MS = 560
    const val SQUASH_MS = 380
    const val POP_MS = 460
    const val POP_HEIGHT = .08f
    const val FADE_MS = 160
    const val BLINK_MS = 240
    const val BLINK_CLOSED = .08f

    data class Shape(val y: Float = 0f, val sx: Float = 1f, val sy: Float = 1f)

    val read = BitLoop(2.6f, 0f to Frame(), .3f to Frame(.011f, .005f), .6f to Frame(-.005f, .005f), 1f to Frame())
    val peek = BitLoop(2.8f, 0f to Frame(), .25f to Frame(-.022f, -.008f), .6f to Frame(.012f, .01f), 1f to Frame())

    /** 0 ↔ 1 을 [period] 초마다 부드럽게 오간다. */
    fun swing(t: Float, period: Float): Float = ((1 - cos(PI * t / period)) / 2).toFloat()

    fun breath(t: Float, period: Float): Shape = swing(t, period).let { Shape(sx = 1f - .016f * it, sy = 1f + .028f * it) }
    fun sway(t: Float, degrees: Float, period: Float): Float = degrees * (2 * swing(t, period) - 1)

    /** 폴짝 한 번 — [p] 0~1: 눌림 → 뛰어오름 → 내려와 눌림 → 제자리. */
    fun hop(p: Float, height: Float): Shape = keyed(p, HOP_KEYS).let { it.copy(y = -height * it.y) }

    /** 답이 도착했을 때 제자리에서 작게 폴짝. */
    fun pop(p: Float): Shape = keyed(p, POP_KEYS).let { it.copy(y = -POP_HEIGHT * it.y) }

    /** 표정이 바뀔 때 — 눌림 → 튀어 오름 → 제자리. */
    fun squash(p: Float): Shape = keyed(p, SQUASH_KEYS)

    /** 얼마나 떠 있나(0~1) — 그림자가 그만큼 좁고 옅어진다. */
    fun lift(shape: Shape, height: Float): Float = if (height <= 0f) 0f else (-shape.y / height).coerceIn(0f, 1f)

    private val HOP_KEYS = listOf(Shape(), Shape(0f, 1.07f, .92f), Shape(1f, .96f, 1.05f), Shape(0f, 1.06f, .93f), Shape())
    private val POP_KEYS = listOf(Shape(), Shape(0f, 1.07f, .92f), Shape(1f, .97f, 1.04f), Shape(0f, 1.04f, .96f), Shape())
    private val SQUASH_KEYS = listOf(Shape(), Shape(0f, 1.05f, .94f), Shape(0f, .97f, 1.04f), Shape())

    private fun keyed(p: Float, keys: List<Shape>): Shape {
        val at = p.coerceIn(0f, 1f) * (keys.size - 1)
        val i = at.toInt().coerceAtMost(keys.size - 2)
        val f = swing(at - i, 1f)
        val (a, b) = keys[i] to keys[i + 1]
        fun mix(x: Float, y: Float) = x + (y - x) * f
        return Shape(mix(a.y, b.y), mix(a.sx, b.sx), mix(a.sy, b.sy))
    }
}

/** 시스템 애니메이터 배율 0('애니메이션 없애기') = 동작 줄이기. */
object BitAnimatorRules {
    fun reduceMotion(animatorScale: Float): Boolean = animatorScale == 0f
}
