package com.muyeon.app.ui.bit.character

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/** 한 순간의 값 — [ease] 는 이 순간에서 다음 순간까지의 빠르기(CSS keyframes 와 같다). */
internal class Key(val at: Float, val value: Float, val ease: Easing = BitEase.InOut)

/** 값 하나의 시간표 — 처음보다 앞이면 첫 값, 끝을 지나면 마지막 값. */
internal class Track(private vararg val keys: Key) {
    fun at(t: Float): Float {
        val i = keys.indexOfLast { it.at <= t }
        if (i < 0) return keys.first().value
        val from = keys[i]
        val to = keys.getOrNull(i + 1) ?: return from.value
        val p = (t - from.at) / (to.at - from.at)
        return from.value + (to.value - from.value) * from.ease.transform(p)
    }
}

/** 기준 구현(beat.js)의 빠르기 이름 그대로. */
internal object BitEase {
    val InOut = CubicBezierEasing(.42f, 0f, .58f, 1f)
    val Linear = Easing { it }
    val Up = CubicBezierEasing(.2f, .6f, .4f, 1f)
    val Down = CubicBezierEasing(.6f, 0f, .8f, .4f)
    val Out = CubicBezierEasing(.3f, 1.3f, .5f, 1f)
}
