package com.muyeon.app.ui.benefits

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 스타일 상세 5초 보기 — 5초 채움 · 떠나면 버림 · 한 번만. */
@OptIn(ExperimentalCoroutinesApi::class)
class StyleViewDwellTest {
    @Test fun fires_once_after_five_seconds() = runTest {
        var n = 0
        val d = StyleViewDwell(backgroundScope) { n++ }
        d.start()
        advanceTimeBy(4_999); runCurrent()
        assertEquals(0, n)
        advanceTimeBy(1); runCurrent()
        assertEquals(1, n)
        assertTrue(d.fired)
        d.cancel(); d.start()
        advanceTimeBy(10_000); runCurrent()
        assertEquals(1, n)
    }

    @Test fun leaving_before_five_seconds_resets() = runTest {
        var n = 0
        val d = StyleViewDwell(backgroundScope) { n++ }
        d.start()
        advanceTimeBy(4_000); runCurrent()
        d.cancel()
        advanceTimeBy(10_000); runCurrent()
        assertEquals(0, n)
        // 다시 보이면 처음부터 5초
        d.start()
        advanceTimeBy(4_000); runCurrent()
        assertEquals(0, n)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(1, n)
    }

    @Test fun start_twice_does_not_double() = runTest {
        var n = 0
        val d = StyleViewDwell(backgroundScope) { n++ }
        d.start(); d.start()
        advanceTimeBy(20_000); runCurrent()
        assertEquals(1, n)
    }
}
