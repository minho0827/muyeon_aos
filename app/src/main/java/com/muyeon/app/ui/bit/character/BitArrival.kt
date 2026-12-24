package com.muyeon.app.ui.bit.character

/**
 * 등장 한 번의 시간표(beat.js beatArrive) — 오른쪽 끝에서 빼꼼(한쪽 눈 → 쏙 → 두 눈) → 통통통 → 이름표 위로 점프해 앉는다.
 *   길이는 dp, 시간은 밀리초. (0, 0) = 머리 자리의 가운데. 화면은 [at] 이 준 값을 그리기만 한다.
 *
 * @param toEdge 머리 자리 가운데에서 화면 오른쪽 끝까지.
 * @param floor 뛰는 바닥일 때 그림 가운데의 높이.
 * @param endScale 앉았을 때 크기 / [size].
 * @param run 화면 끝에서 안쪽으로 뛰어 들어오는 거리.
 */
internal class BitArrival private constructor(val size: Float, toEdge: Float, floor: Float, endScale: Float, run: Float) {
    /** 그림 전체의 자리 · 크기와 몸짓. */
    data class Moment(val x: Float, val y: Float, val scale: Float, val body: BodyDrive)

    private val hops = HOPS.map { (ms, height, into) -> Hop(ms, height, toEdge - into / FULL_RUN * run) }
    private class Hop(val ms: Float, val height: Float, val x: Float)

    private val crouchAt = PEEK_MS + HOPS.sumOf { it.first.toDouble() }.toFloat()
    private val leapAt = crouchAt + CROUCH_MS
    /** 앉는 순간. */
    val endMs = leapAt + LEAP_MS

    private val x: Track
    private val y = Track(Key(0f, floor), Key(leapAt, floor, BitEase.Up), Key(leapAt + LEAP_MS * .62f, -30f, BitEase.Down), Key(endMs, 0f))
    private val scale = Track(Key(0f, 1f), Key(leapAt, 1f, BitEase.Up), Key(leapAt + LEAP_MS * .62f, endScale * 1.12f, BitEase.Down), Key(endMs, endScale))
    private val hopY: Track
    private val sx: Track
    private val sy: Track
    private val shadow: Track
    private val deg = Track(
        Key(0f, 0f), Key(300f, -15f), Key(800f, -15f), Key(960f, -5f), Key(1080f, -5f), Key(1330f, -19f), Key(PEEK_MS - 120f, -19f), Key(PEEK_MS, -5f),
        Key(leapAt, 0f), Key(leapAt + LEAP_MS * .4f, -12f), Key(endMs, 0f),
    )
    private val eyeX = Track(Key(0f, -.016f), Key(crouchAt, -.016f), Key(leapAt, -.01f), Key(endMs, 0f))
    private val eyeY = Track(Key(0f, 0f), Key(crouchAt, 0f), Key(leapAt, -.02f), Key(endMs, 0f))

    init {
        val xs = mutableListOf(
            Key(0f, toEdge + size * .62f, BitEase.Out), Key(300f, toEdge + size * .08f), Key(800f, toEdge + size * .08f), Key(960f, toEdge + size * .3f),
            Key(1080f, toEdge + size * .3f, BitEase.Out), Key(1330f, toEdge - size * .12f), Key(PEEK_MS, toEdge - size * .12f, BitEase.Linear),
        )
        val body = mutableListOf(Body(0f), Body(PEEK_MS - 160f), Body(PEEK_MS, sx = 1.1f, sy = .87f, ease = BitEase.Up))
        val shade = mutableListOf(Key(0f, 1f), Key(PEEK_MS, 1f))
        var t = PEEK_MS
        hops.forEach { h ->
            xs += Key(t + h.ms, h.x, BitEase.Linear)
            body += Body(t + h.ms / 2, h.height, .95f, 1.06f, BitEase.Down)
            body += Body(t + h.ms, 0f, 1.08f, .9f, BitEase.Up)
            shade += Key(t + h.ms / 2, .5f)
            shade += Key(t + h.ms, 1f)
            t += h.ms
        }
        body += listOf(Body(leapAt, sx = 1.15f, sy = .8f, ease = BitEase.Up), Body(leapAt + 150f, sx = .9f, sy = 1.13f), Body(endMs - 120f, sx = .97f, sy = 1.04f), Body(endMs))
        xs += listOf(Key(leapAt, hops.last().x, BitEase.Linear), Key(endMs, 0f))
        shade += listOf(Key(leapAt, 1f), Key(leapAt + 120f, 0f), Key(endMs, 0f))
        x = Track(*xs.toTypedArray())
        hopY = Track(*body.map { Key(it.at, -it.up, it.ease) }.toTypedArray())
        sx = Track(*body.map { Key(it.at, it.sx, it.ease) }.toTypedArray())
        sy = Track(*body.map { Key(it.at, it.sy, it.ease) }.toTypedArray())
        shadow = Track(*shade.toTypedArray())
    }

    private class Body(val at: Float, val up: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val ease: androidx.compose.animation.core.Easing = BitEase.InOut)

    fun at(ms: Float) = Moment(
        x.at(ms), y.at(ms), scale.at(ms),
        BodyDrive(BodyPose(hopY.at(ms), deg.at(ms), sx.at(ms), sy.at(ms)), eyeX.at(ms), eyeY.at(ms), shadow.at(ms)),
    )

    companion object {
        const val SIZE = 124f
        const val START_DELAY_MS = 200f
        /** 눈을 감았다 뜨는 때. */
        val WINKS_MS = listOf(560f, 1_440f)
        const val PEEK_MS = 1_700f
        private const val CROUCH_MS = 230f
        private const val LEAP_MS = 620f
        /** (시간, 높이 — 판 비율, 화면 끝에서 안쪽으로 들어온 거리). */
        private val HOPS = listOf(Triple(400f, .17f, 62f), Triple(370f, .15f, 104f), Triple(330f, .11f, 140f))
        private const val FULL_RUN = 140f
        /** 몸이 보이는 반폭 — 판 비율. */
        const val BODY_HALF = .37f
        /** 그림 가운데에서 바닥까지 — 판 비율. */
        const val TO_FLOOR = .41f
        private const val TITLE_GAP = 8f
        /** 이보다 짧게밖에 못 뛰면(아주 큰 글자) 등장하지 않는다. */
        private const val MIN_RUN = 48f

        /** 제목을 가리지 않는 만큼만 뛴다. 뛸 자리가 없으면 null. 모두 화면 왼쪽 위에서의 dp. */
        fun plan(screenWidth: Float, seatX: Float, seatY: Float, seatSize: Float, titleRight: Float, titleBottom: Float): BitArrival? {
            val run = minOf(FULL_RUN, screenWidth - titleRight - TITLE_GAP - SIZE * BODY_HALF)
            if (run < MIN_RUN) return null
            return BitArrival(SIZE, screenWidth - seatX, titleBottom - SIZE * TO_FLOOR - seatY, seatSize / SIZE, run)
        }
    }
}
