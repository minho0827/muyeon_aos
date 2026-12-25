package com.muyeon.app.ui.earnloop.beet

import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.app.ui.earnloop.beet.grow.BeetGrowRules
import com.muyeon.app.ui.earnloop.beet.grow.BeetMotion
import com.muyeon.app.ui.earnloop.beet.grow.BeetPlay
import com.muyeon.domain.model.points.BeetChoice
import com.muyeon.domain.model.points.BeetForm
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeetMotionTest {
    private val stages = 1..5

    @Test fun 몸짓은_평소_자세에서_시작해_평소_자세로_끝난다() {
        for (s in stages) for (k in BeetPlay.entries) for (u in listOf(0f, 1f)) {
            val idle = BeetMotion.idle(s, 2f); val p = BeetMotion.act(s, k, u, idle)
            assertEquals("$s $k $u y", idle.y, p.y, .01f); assertEquals("$s $k $u rot", idle.rot, p.rot, .01f)
            assertEquals("$s $k $u sx", idle.sx, p.sx, .01f); assertEquals("$s $k $u sy", idle.sy, p.sy, .01f)
        }
    }

    @Test fun 스핀은_떨림없이_한바퀴_뒤에서는_눈이_없다() {
        for (s in stages) {
            assertEquals(1f, BeetMotion.spin(s, 0f).sx, .001f); assertEquals(1f, BeetMotion.spin(s, 1f).sx, .001f)
            assertTrue(BeetMotion.spin(s, .5f).sx < 0); assertFalse(BeetMotion.spin(s, .5f).eyeOn)
            assertTrue(BeetMotion.spin(s, .99f).white > .85f); assertEquals(0f, BeetMotion.spin(s, .3f).rot, 0f)
        }
    }

    @Test fun 착지는_85에서_108_그리고_눌렸다가_원래대로() {
        assertEquals(.85f, BeetMotion.land(0f).scale, .001f); assertEquals(1.08f, BeetMotion.land(.2201f).scale, .005f)
        val squash = BeetMotion.land(.5f); assertTrue(squash.sx > 1.2f && squash.sy < .72f)
        val rebound = BeetMotion.land(.75f); assertTrue(rebound.sy > 1.1f && rebound.y < -25)
        assertEquals(1f, BeetMotion.land(1f).sy, 0f)
    }

    @Test fun 진화는_빛이_가장_밝을때_바뀌고_2초5에_끝난다_수호신은_헤일로까지() {
        for (from in 1..4) {
            val to = from + 1
            val f = BeetMotion.scene(from, to, BeetMotion.SWAP_AT)
            assertTrue(f.grown); assertEquals(1f, f.flash, .001f); assertFalse(BeetMotion.scene(from, to, BeetMotion.SWAP_AT - .01f).grown)
            assertEquals(0f, BeetMotion.scene(from, to, 1.75f).flash, 0f)
            assertEquals(to != 5, BeetMotion.scene(from, to, 2.52f).done); assertTrue(BeetMotion.scene(from, to, 3.42f).done)
        }
        assertEquals(0f, BeetMotion.scene(4, 5, 2.3f).pose.haloIn, 0f); assertEquals(1f, BeetMotion.scene(4, 5, 3.45f).pose.haloIn, .001f)
    }

    @Test fun 진화가_끝난_뒤_평소_움직임으로_튀지_않고_이어진다() {
        for (from in 1..4) {
            var last = BeetMotion.scene(from, from + 1, BeetMotion.SWAP_AT).pose
            var t = BeetMotion.SWAP_AT
            while (t < 5f) {
                t += 1f / 120
                val p = BeetMotion.scene(from, from + 1, t).pose
                assertTrue("$from $t y ${last.y}→${p.y}", abs(p.y - last.y) < (if (t < BeetMotion.SWAP_AT + BeetMotion.LAND_SEC) 6f else .8f)); assertTrue("$from $t sy", abs(p.sy * p.scale - last.sy * last.scale) < (if (t < BeetMotion.SWAP_AT + BeetMotion.LAND_SEC) .1f else .01f))
                last = p
            }
            assertEquals(BeetMotion.idle(from + 1, t).y, last.y, .01f)
        }
    }

    @Test fun 그림이_없는_길은_고를수없고_모르는_모습은_방울로_그린다() {
        fun line(p: String) = BeetChoice("${p}_BEAT", p, null, BeetForm("${p}_BEAT", 3, p, p))
        assertEquals(listOf("MINT_BEAT"), BeetGrowRules.usable(listOf(line("MINT"), line("NEW"))).map { it.to })
        assertEquals(2, BeetGrowRules.art(BeetForm("NEW_BEAT", 3, "NEW", "새")).stage)
        assertEquals(listOf(1, 2, 3, 4, 5), listOf(BeetForm("EGG", 1, null, ""), BeetForm("DROP", 2, null, "")).plus((3..5).map { BeetForm("x", it, "SKY", "") }).map { BeetGrowRules.art(it).stage })
    }

    @Test fun 도감_읽기() {
        val d = BeetDex.parse("""{"paths":[{"code":"SKY","name":"스카이"}],"items":[{"code":"EGG","stage":1,"path":null,"name":"알 비트","metAt":"2026-12-25T00:00:00Z"},{"code":"SKY_BEAT","stage":3,"path":"SKY","name":"스카이 비트","metAt":null},{"code":"BAD","stage":9}],"have":1,"total":2}""")
        assertEquals(listOf(true, false), d.items.map { it.met }); assertEquals(null, d.items[0].form.path); assertEquals("스카이", d.paths[0].second)
    }
}
