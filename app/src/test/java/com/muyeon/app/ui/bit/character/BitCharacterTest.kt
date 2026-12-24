package com.muyeon.app.ui.bit.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** 비트 표정 표와 움직임 곡선(beat/SPEC.md). */
class BitCharacterTest {
    private fun kst(month: Int, day: Int, hour: Int = 12) = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul")).apply { clear(); set(2026, month - 1, day, hour, 0) }.timeInMillis

    @Test fun `모든 표정이 표에 있다`() = assertEquals(BitMood.entries.toSet(), BitMoods.look.keys)

    @Test fun `모르는 표정은 idle, 없으면 null`() {
        assertEquals(BitMood.IDLE, BitMood.of("sparkle"))
        assertEquals(BitMood.EMPATHY, BitMood.of("empathy"))
        assertEquals(BitMood.CELEBRATE, BitMood.of("celebrate"))
        assertNull(BitMood.of(null))
    }

    @Test fun `12월 18~25일 한국 시각에만 모자를 쓴다`() {
        assertFalse(BitMoods.wearsHat(kst(12, 17, 23)))
        assertTrue(BitMoods.wearsHat(kst(12, 18, 0)))
        assertTrue(BitMoods.wearsHat(kst(12, 25, 23)))
        assertFalse(BitMoods.wearsHat(kst(12, 26, 0)))
    }

    @Test fun `웃는 눈 · 감은 눈 · 하트는 깜빡이지 않고 윙크는 왼눈만`() {
        val never = setOf(BitMood.EMPATHY, BitMood.JOY, BitMood.REST, BitMood.LOVE, BitMood.TEARFUL, BitMood.SHY, BitMood.CELEBRATE)
        BitMoods.look.forEach { (m, l) ->
            assertEquals(m.key, if (m in never) Blink.NONE else if (m == BitMood.CHEER) Blink.LEFT_ONLY else Blink.BOTH, l.blink)
        }
        assertEquals(10f, BitMoods.look.getValue(BitMood.CURIOUS).tiltDeg, 0f)
    }

    @Test fun `숨은 정해진 폭 안에서만`() {
        assertEquals(1f, BitMotionCurves.breath(0f, 1.7f).sy, 1e-4f)
        assertEquals(1.028f, BitMotionCurves.breath(1.7f, 1.7f).sy, 1e-4f)
        assertEquals(.984f, BitMotionCurves.breath(1.7f, 1.7f).sx, 1e-4f)
    }

    @Test fun `폴짝은 바닥에서 시작해 바닥에서 끝난다`() {
        assertEquals(BitMotionCurves.Shape(), BitMotionCurves.hop(0f, .09f).copy(y = 0f))
        assertEquals(-.09f, BitMotionCurves.hop(.5f, .09f).y, 1e-4f)
        assertEquals(0f, BitMotionCurves.hop(1f, .09f).y, 1e-4f)
        assertEquals(1f, BitMotionCurves.lift(BitMotionCurves.hop(.5f, .09f), .09f), 1e-3f)
    }

    @Test fun `생각 물방울은 차례로 나타난다`() {
        val drops = BitMoods.look.getValue(BitMood.THINK).props
        val shown = drops.map { it.motion.at(.4f - it.lateS).alpha }
        assertEquals(1f, shown[0], 1e-3f); assertTrue(shown[1] in .001f..0.5f); assertEquals(0f, shown[2], 0f)
    }

    @Test fun `되풀이는 이어져서 튀지 않는다`() {
        for (m in PropMotion.entries) for (i in 1 until 600) {
            val (a, b) = m.at((i - 1) / 100f) to m.at(i / 100f)
            // 투명할 때(물방울 · 땀 · 색종이가 다시 시작하는 순간)만 자리를 건너뛴다.
            if (a.alpha > .05f && b.alpha > .05f) assertTrue("$m $i", kotlin.math.abs(a.y - b.y) < .02f && kotlin.math.abs(a.x - b.x) < .01f)
        }
    }

    @Test fun `돋보기와 오른눈은 같이 움직인다`() {
        for (i in 0..56) assertEquals(PropMotion.PEEK.at(i / 20f), EyeMotion.PEEK.right(i / 20f))
        assertEquals(Frame(), EyeMotion.PEEK.left(.7f))
    }

    @Test fun `큰 판은 네 장뿐`() {
        val wide = BitMoods.look.filterValues { l -> l.on?.wide == true || l.props.any { it.wide } }.keys
        assertEquals(setOf(BitMood.WORK, BitMood.MEMO), wide)
    }

    @Test fun `앞에 물건을 놓는 표정만 머리에서 작아진다`() {
        assertEquals(mapOf(BitMood.WORK to .84f, BitMood.MEMO to .84f), BitMoods.look.filterValues { it.headScale != 1f }.mapValues { it.value.headScale })
    }

    @Test fun `몸짓 — 갸웃은 오른쪽 왼쪽 오른쪽, 두리번은 같은 것을 더 빨리, 끄덕은 눌렸다 돌아온다`() {
        for ((s, deg) in listOf(0f to 0f, .27f to 11f, .6f to 11f, 1.08f to -9f, 1.5f to -9f, 1.83f to 10f, 2.6f to 10f)) assertEquals("$s", deg, BitAct.THINK.at(s).deg, .05f)
        assertEquals(BitAct.THINK.at(1.5f).deg, BitAct.FIND.at(1.1f).deg, .01f)
        BitAct.TYPE.at(.324f).let { assertEquals(1.03f, it.sx, 1e-3f); assertEquals(.955f, it.sy, 1e-3f) }
        assertEquals(BodyPose(), BitAct.NONE.at(3f))
    }

    @Test fun `답이 오면 8퍼센트 높이로 폴짝`() {
        assertEquals(-.08f, BitMotionCurves.pop(.5f).y, 1e-4f); assertEquals(0f, BitMotionCurves.pop(1f).y, 0f); assertEquals(1f, BitMotionCurves.pop(0f).sy, 0f)
    }

    @Test fun `애니메이션 배율 0 이면 동작 줄이기`() {
        assertTrue(BitAnimatorRules.reduceMotion(0f))
        assertFalse(BitAnimatorRules.reduceMotion(1f))
    }
}
