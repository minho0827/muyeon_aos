package com.muyeon.app.ui.jobposting.power

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 기획 시뮬레이션(ps.html)과 같은 구간 · 속도. */
class PowerMotionTest {
    private val e = 1e-4f

    @Test fun 주기는_기획과_같다() {
        assertEquals(3200, PowerMotion.A_MS); assertEquals(2600, PowerMotion.B_MS)
        assertEquals(6000, PowerMotion.C_ZOOM_MS); assertEquals(5000, PowerMotion.C_SWAP_MS); assertEquals(2400, PowerMotion.C_SPARK_MS)
    }

    @Test fun A_빛띠는_55에서_85퍼센트_구간만() {
        assertEquals(0f, PowerMotion.shine(.3f), e); assertEquals(0f, PowerMotion.shine(.55f), e)
        assertEquals(.5f, PowerMotion.shine(.7f), e); assertEquals(1f, PowerMotion.shine(.9f), e)
        assertEquals(-.6f, PowerMotion.shineLeft(0f), e); assertEquals(1.3f, PowerMotion.shineLeft(.95f), e)
    }

    @Test fun A_광고칩은_68퍼센트에_1_2배() {
        assertEquals(1f, PowerMotion.adScale(.5f), e); assertEquals(1.2f, PowerMotion.adScale(.68f), e)
        assertEquals(1.1f, PowerMotion.adScale(.64f), e); assertEquals(1f, PowerMotion.adScale(.8f), e)
    }

    @Test fun B_테두리빛과_흔들림_퍼짐() {
        assertEquals(180f, PowerMotion.ringAngle(.5f), e)
        assertEquals(0f, PowerMotion.wobble(.5f), e); assertEquals(0f, PowerMotion.wobble(.9f), e)
        assertTrue(kotlin.math.abs(PowerMotion.wobble(.72f)) in 0.1f..14f)
        assertNull(PowerMotion.wave(.7f))
        assertNotNull(PowerMotion.wave(1f))
        val w = PowerMotion.wave(1f)!!
        assertEquals(2.8f, w.first, e); assertEquals(0f, w.second, e)
    }

    @Test fun C_두줄은_40에서_올라가고_90에서_내려온다() {
        assertEquals(0f, PowerMotion.swap(.3f), e); assertEquals(1f, PowerMotion.swap(.6f), e)
        assertEquals(.5f, PowerMotion.swap(.45f), e); assertEquals(.5f, PowerMotion.swap(.95f), e)
        assertEquals(.5f, PowerMotion.zoom(0f), e); assertEquals(1f, PowerMotion.zoom(.25f), e)
        assertTrue(PowerMotion.sparkle(.1f, 1) in 0f..1f)
    }
}
