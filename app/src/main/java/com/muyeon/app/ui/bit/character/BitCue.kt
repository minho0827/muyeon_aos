package com.muyeon.app.ui.bit.character

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.Channel

/** 바깥에서 몸을 직접 움직일 때의 한 순간 — 눈 · 몸 높이는 판 크기에 대한 비율, [shadow] 는 그림자 진하기. */
internal data class BodyDrive(
    val pose: BodyPose = BodyPose(),
    val eyeX: Float = 0f,
    val eyeY: Float = 0f,
    val shadow: Float = 1f,
)

/** 비트에게 시키는 한 번짜리 몸짓. [drive] 가 있으면 몸을 그 값대로 움직인다(그리기 단계에서만 읽는다). */
@Stable
class BitCue internal constructor(internal val drive: (() -> BodyDrive)? = null) {
    constructor() : this(null)

    internal var pops by mutableIntStateOf(0)
        private set
    internal val winks = Channel<Unit>(Channel.CONFLATED)

    /** 제자리에서 폴짝. */
    fun pop() { pops++ }
    /** 눈 한 번 감았다 뜨기. */
    fun wink() { winks.trySend(Unit) }
}
