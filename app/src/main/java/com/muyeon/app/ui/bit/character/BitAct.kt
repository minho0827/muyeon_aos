package com.muyeon.app.ui.bit.character

/** 몸 전체의 자세 — 발밑이 중심. 길이는 판 크기에 대한 비율. */
internal data class BodyPose(val y: Float = 0f, val deg: Float = 0f, val sx: Float = 1f, val sy: Float = 1f)

/** 대화 중 되풀이하는 몸짓(SPEC '머리의 비트'). 새 몸짓 = 줄 하나. */
enum class BitAct(private val periodS: Float, private val pose: (Float) -> BodyPose) {
    NONE(1f, { BodyPose() }),
    /** 갸웃갸웃. */
    THINK(3f, ActTracks::tilt),
    /** 두리번 — 갸웃보다 빠르게. */
    FIND(2.2f, ActTracks::tilt),
    /** 끄덕끄덕. */
    TYPE(.72f, ActTracks::nod);

    internal fun at(t: Float): BodyPose = pose(t.coerceAtLeast(0f) / periodS % 1f)
}

private object ActTracks {
    private val tiltDeg = Track(Key(0f, 0f), Key(.09f, 11f), Key(.26f, 11f), Key(.36f, -9f), Key(.5f, -9f), Key(.61f, 10f), Key(.9f, 10f), Key(1f, 0f))
    private val tiltY = Track(Key(0f, 0f), Key(.09f, .01f), Key(.26f, .01f), Key(.36f, 0f), Key(.5f, 0f), Key(.61f, .01f), Key(.9f, .01f), Key(1f, 0f))
    private val nod = Track(Key(0f, 0f), Key(.45f, 1f), Key(1f, 0f))

    fun tilt(p: Float) = BodyPose(y = tiltY.at(p), deg = tiltDeg.at(p))
    fun nod(p: Float) = nod.at(p).let { BodyPose(y = .006f * it, sx = 1f + .03f * it, sy = 1f - .045f * it) }
}
