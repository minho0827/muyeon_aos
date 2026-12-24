package com.muyeon.app.ui.bit.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 등장 시간표(beat.js beatArrive) — 시각마다의 자리. */
class BitArrivalTest {
    private val titleTop = 154f
    private val titleBottom = 214f
    private val titleRight = 166f
    private val seatY = 62f

    private fun plan(width: Float, right: Float = titleRight) = BitArrival.plan(width, width / 2, seatY, 72f, right, titleBottom)

    @Test fun `393dp 에서 시각마다의 자리는 beat_js 와 같다`() {
        val a = plan(393f)!!
        val edge = 196.5f
        assertEquals(3_650f, a.endMs, .01f)
        assertEquals(edge + 124 * .62f, a.at(0f).x, .01f)                 // 화면 밖
        a.at(500f).let { assertEquals(edge + 124 * .08f, it.x, .01f); assertEquals(-15f, it.body.pose.deg, .01f) }   // 한쪽 눈
        assertEquals(edge + 124 * .3f, a.at(1_000f).x, .01f)              // 쏙
        a.at(1_500f).let { assertEquals(edge - 124 * .12f, it.x, .01f); assertEquals(-19f, it.body.pose.deg, .01f) } // 두 눈
        listOf(Triple(1_900f, .17f, null), Triple(2_100f, 0f, edge - 62), Triple(2_285f, .15f, null), Triple(2_470f, 0f, edge - 104), Triple(2_635f, .11f, null), Triple(2_800f, 0f, edge - 140)).forEach { (ms, up, x) ->
            assertEquals("$ms", -up, a.at(ms).body.pose.y, 1e-4f); if (x != null) assertEquals(x, a.at(ms).x, .01f)
        }
        a.at(3_030f).let { assertEquals(1.15f, it.body.pose.sx, 1e-3f); assertEquals(.8f, it.body.pose.sy, 1e-3f) } // 웅크림
        assertEquals(-30f, a.at(3_030f + 620 * .62f).y, .05f)
        a.at(a.endMs).let { assertEquals(0f, it.x, 0f); assertEquals(0f, it.y, 0f); assertEquals(72 / 124f, it.scale, 1e-4f); assertEquals(BodyPose(-0f), it.body.pose) }
    }

    @Test fun `뛰는 동안 발밑은 제목 아래선`() {
        val a = plan(393f)!!
        for (ms in 0..3_030 step 10) assertEquals(titleBottom, seatY + a.at(ms.toFloat()).y + 124 * BitArrival.TO_FLOOR, .01f)
    }

    @Test fun `320~430dp 에서 제목을 가리지 않는다`() {
        for (w in listOf(320f, 344f, 360f, 375f, 393f, 412f, 430f)) {
            val a = plan(w)!!
            for (ms in 0..a.endMs.toInt() step 5) {
                val m = a.at(ms.toFloat())
                val left = w / 2 + m.x - 124 * BitArrival.BODY_HALF * m.scale * m.body.pose.sx
                val bottom = seatY + m.y + 124 * BitArrival.TO_FLOOR * m.scale + m.body.pose.y * 124 * m.scale
                assertTrue("${w}dp ${ms}ms left=$left bottom=$bottom", left >= titleRight - 4f || bottom <= titleTop + 4f)
            }
        }
    }

    @Test fun `튀지 않고 이어진다`() {
        val a = plan(360f)!!
        for (ms in 5..a.endMs.toInt() step 5) {
            val (p, q) = a.at(ms - 5f) to a.at(ms.toFloat())
            assertTrue("$ms", abs(p.x - q.x) < 9f && abs(p.y - q.y) < 9f && abs(p.scale - q.scale) < .05f)
        }
    }

    @Test fun `글자가 아주 커서 뛸 자리가 없으면 등장하지 않는다`() {
        assertNotNull(plan(360f, right = 230f)); assertNull(plan(360f, right = 290f))
    }
}
