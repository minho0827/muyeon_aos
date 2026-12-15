package com.muyeon.app.ui.bit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-15 비트 움직임 순수 함수(docs/bit-motion.md). */
class BitAvatarFrameTest {
    private val eps = 1e-3f
    private fun f(mode: BitAvatarMode, t: Double, reduce: Boolean = false) = BitAvatarFrame.at(mode, t, reduce)
    private fun samples(until: Double = 10.0) = generateSequence(0.0) { it + 0.01 }.takeWhile { it <= until }

    @Test fun `숨쉬기·위아래 - 페이시 값 범위(1_00~1_03 · ±1_5dp), t=0 은 가운데 크기·맨 위`() {
        val z = f(BitAvatarMode.BREATHE, 0.0)
        assertEquals(1.015f, z.scale, eps)
        assertEquals(-1.5f, z.offsetYDp, eps)
        assertEquals(1.03f, f(BitAvatarMode.BREATHE, 0.6).scale, eps)   // 주기 1/4
        assertEquals(1.00f, f(BitAvatarMode.BREATHE, 1.8).scale, eps)   // 주기 3/4
        for (mode in listOf(BitAvatarMode.TILT, BitAvatarMode.SWAY, BitAvatarMode.BREATHE)) {
            samples().forEach { t ->
                val x = f(mode, t)
                assertTrue(x.scale in 0.9999f..1.0301f)
                assertTrue(x.offsetYDp in -1.5001f..1.5001f)
            }
        }
        assertEquals(0f, f(BitAvatarMode.BREATHE, 0.9).rotationDeg, 0f)
    }

    @Test fun `갸우뚱 - ±7°, 3_2초 주기, 끝에서 머묾`() {
        assertEquals(0f, f(BitAvatarMode.TILT, 0.0).rotationDeg, eps)
        assertEquals(7f, f(BitAvatarMode.TILT, 0.8).rotationDeg, eps)    // 1/4
        assertEquals(0f, f(BitAvatarMode.TILT, 1.6).rotationDeg, eps)    // 1/2
        assertEquals(-7f, f(BitAvatarMode.TILT, 2.4).rotationDeg, eps)   // 3/4
        assertEquals(0f, f(BitAvatarMode.TILT, 3.2).rotationDeg, eps)    // 끝
        samples().forEach { assertTrue(f(BitAvatarMode.TILT, it).rotationDeg in -7.0001f..7.0001f) }
        // 머묾: 1/4 주기에서 0.2초 떨어져도 사인보다 끝에 가깝다(|s|^0.6).
        val near = f(BitAvatarMode.TILT, 0.6).rotationDeg
        assertTrue(near > 7f * kotlin.math.sin(2 * Math.PI * 0.6 / 3.2).toFloat())
    }

    @Test fun `흔들림 - ±4°, 1_2초 주기`() {
        assertEquals(0f, f(BitAvatarMode.SWAY, 0.0).rotationDeg, eps)
        assertEquals(4f, f(BitAvatarMode.SWAY, 0.3).rotationDeg, eps)
        assertEquals(-4f, f(BitAvatarMode.SWAY, 0.9).rotationDeg, eps)
        assertEquals(0f, f(BitAvatarMode.SWAY, 1.2).rotationDeg, eps)
        samples().forEach { assertTrue(f(BitAvatarMode.SWAY, it).rotationDeg in -4.0001f..4.0001f) }
    }

    @Test fun `완료 통통 - 0_9초 안에 두 번 위로 6dp, 0_9초 뒤엔 숨쉬기만`() {
        assertEquals(0.0, BitAvatarFrame.hop(0.0), 1e-9)
        assertEquals(-6.0, BitAvatarFrame.hop(0.225), 1e-6)    // 첫 꼭대기
        assertEquals(0.0, BitAvatarFrame.hop(0.45), 1e-6)      // 착지
        assertEquals(-6.0, BitAvatarFrame.hop(0.675), 1e-6)    // 둘째 꼭대기
        // 0.9초 경계 근처는 0 에 가깝고(이음매 없음) 그 뒤는 정확히 0.
        assertTrue(kotlin.math.abs(BitAvatarFrame.hop(0.8999)) < 0.01)
        samples().filter { it >= 0.9 }.forEach { assertEquals(0.0, BitAvatarFrame.hop(it), 0.0) }
        samples(0.899).forEach { assertTrue(BitAvatarFrame.hop(it) in -6.0..0.0) }
        // 0.9초 뒤 HOP 은 BREATHE 와 같다.
        for (t in listOf(0.9, 1.3, 5.0)) assertEquals(f(BitAvatarMode.BREATHE, t), f(BitAvatarMode.HOP, t))
        // 꼭대기 두 번뿐.
        // 꼭대기(5.9dp 넘게 뜬 구간)는 두 덩어리뿐.
        val high = samples(0.9).map { BitAvatarFrame.hop(it) < -5.9 }.toList()
        val peaks = high.indices.count { i -> high[i] && (i == 0 || !high[i - 1]) }
        assertEquals(2, peaks)
    }

    @Test fun `동작 줄이기·STATIC - 늘 정지`() {
        for (mode in BitAvatarMode.entries) samples(3.0).forEach { assertEquals(BitFrame.REST, f(mode, it, reduce = true)) }
        samples(3.0).forEach { assertEquals(BitFrame.REST, f(BitAvatarMode.STATIC, it)) }
        assertTrue(BitAnimatorRules.reduceMotion(0f))
        assertFalse(BitAnimatorRules.reduceMotion(1f))
        assertFalse(BitAnimatorRules.reduceMotion(0.5f))
    }
}
