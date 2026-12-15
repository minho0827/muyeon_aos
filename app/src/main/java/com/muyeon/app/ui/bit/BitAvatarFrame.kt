package com.muyeon.app.ui.bit

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * ★ 2026-12-15 비트 움직임 — 시간 → 모양 순수 함수(docs/bit-motion.md, 페이시 ConciergeAvatarRules 와 같은 값).
 *   화면(components/BitAnimatedImage)은 프레임 시계로 [at] 을 불러 그리기만 한다. 회전 기준점은 아래 가운데.
 */
enum class BitAvatarMode {
    /** 질문 중 — 갸우뚱 ±7°, 3.2초, 끝에서 잠깐 멈춤. */
    TILT,
    /** 기다림(Loading · 보내는 중) — 좌우 ±4°, 1.2초. */
    SWAY,
    /** 완료 — 처음 0.9초 두 번 통통, 그다음 숨쉬기만. */
    HOP,
    /** 실패 — 숨쉬기만. */
    BREATHE,
    /** 움직이지 않음(버튼 위 빼꼼 · 지난 줄 얼굴). */
    STATIC,
}

/** 한 프레임 — 크기 배율 · 위아래(dp, 위가 음수) · 회전(도). */
data class BitFrame(val scale: Float, val offsetYDp: Float, val rotationDeg: Float) {
    companion object {
        val REST = BitFrame(1f, 0f, 0f)
    }
}

object BitAvatarFrame {
    // 페이시와 같은 값.
    const val BREATHE_PERIOD_S = 2.4
    const val BREATHE_MIN = 1.00
    const val BREATHE_MAX = 1.03
    const val BOB_DP = 1.5
    const val SWAY_PERIOD_S = 1.2
    const val SWAY_DEG = 4.0
    const val POSE_CHANGE_MS = 120
    const val POSE_POP_FROM = 0.94f

    // 비트만.
    const val TILT_PERIOD_S = 3.2
    const val TILT_DEG = 7.0
    /** |s|^0.6 — 끝에서 머무는 모양. */
    const val TILT_HOLD_EXP = 0.6
    const val HOP_PERIOD_S = 0.45
    const val HOP_UNTIL_S = 0.9
    const val HOP_DP = 6.0

    private const val TAU = 2 * PI

    /** [t] = 이 동작을 시작한 뒤 흐른 초. 동작 줄이기·STATIC 이면 늘 [BitFrame.REST]. */
    fun at(mode: BitAvatarMode, t: Double, reduceMotion: Boolean): BitFrame {
        if (reduceMotion || mode == BitAvatarMode.STATIC) return BitFrame.REST
        val tt = t.coerceAtLeast(0.0)
        val scale = 1.015 + 0.015 * sin(TAU * tt / BREATHE_PERIOD_S)
        val bob = -BOB_DP * sin(TAU * tt / BREATHE_PERIOD_S + PI / 2)
        val rotation = when (mode) {
            BitAvatarMode.TILT -> {
                val s = sin(TAU * tt / TILT_PERIOD_S)
                TILT_DEG * sign(s) * abs(s).pow(TILT_HOLD_EXP)
            }
            BitAvatarMode.SWAY -> SWAY_DEG * sin(TAU * tt / SWAY_PERIOD_S)
            else -> 0.0
        }
        val hop = if (mode == BitAvatarMode.HOP) hop(tt) else 0.0
        return BitFrame(scale.toFloat(), (bob + hop).toFloat(), rotation.toFloat())
    }

    /**
     * 완료 통통 — 위로 6dp 두 번(0.9초 안, 0.45초마다 한 번), 그 뒤 0.
     *  문서 식 |sin(2πt/0.45)| 은 |sin| 주기가 절반이라 0.9초에 네 번 튄다 → '두 번' 뜻대로 |sin(πt/0.45)|.
     */
    fun hop(t: Double): Double = if (t < HOP_UNTIL_S) -HOP_DP * abs(sin(PI * t / HOP_PERIOD_S)) else 0.0
}

/** 시스템 애니메이터 배율 0('애니메이션 없애기') = 동작 줄이기. */
object BitAnimatorRules {
    fun reduceMotion(animatorScale: Float): Boolean = animatorScale == 0f
}
