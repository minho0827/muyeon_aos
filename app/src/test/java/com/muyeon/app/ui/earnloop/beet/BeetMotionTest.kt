package com.muyeon.app.ui.earnloop.beet

import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetEvolution
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetFollow
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetIdle
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetPose
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 비트 움직임이 기획안(motion.js · hatch.js)과 같은 숫자인지 — 표는 node 로 뽑았다(test/resources/beet_motion.tsv). */
class BeetMotionTest {
    private fun values(p: BeetPose) = doubleArrayOf(
        p.x, p.y, p.aura, p.scale, p.sx, p.sy, p.crack, p.leak, p.flat, p.turn, p.roll, p.head, p.tilt, p.twist, p.look, p.lookY, p.ear, p.push, p.sheen, p.white, p.glow, p.blush,
        p.haloIn, p.haloTurn, p.eyeS, p.smile, p.close, p.glint, p.heart,
    )

    private fun rows(kind: String) = javaClass.getResourceAsStream("/beet_motion.tsv")!!.bufferedReader().readLines().filter { it.startsWith("$kind ") }.map { it.split("\t") }

    private fun same(name: String, want: List<String>, got: DoubleArray) {
        assertEquals("$name 칸 수", want.size, got.size)
        want.forEachIndexed { i, w -> if (w.isNotEmpty()) assertEquals("$name 의 ${FIELDS.getOrElse(i - (want.size - FIELDS.size)) { "장면 $i" }}", w.toDouble(), got[i], .01) }
    }

    @Test fun 알깨우기와_진화가_기획안과_같다() {
        val all = rows("scene"); assertEquals(364, all.size)
        all.forEach { r ->
            val (_, from, t) = r[0].split(" "); val f = BeetEvolution.of(from.toInt()).at(t.toDouble())
            same(r[0], r.drop(1), doubleArrayOf(f.flash, f.flashR, if (f.grown) 1.0 else .0, if (f.done) 1.0 else .0) + values(f.pose))
        }
    }

    @Test fun 감정과_반응이_기획안과_같다() {
        val all = rows("act"); assertEquals(BeetAct.entries.size * 3 * 17, all.size)
        all.forEach { r -> val (_, kind, stage, s) = r[0].split(" "); val n = stage.toInt(); same(r[0], blended(kind, s.toDouble(), r.drop(1)), values(BeetAct.valueOf(kind).pose(n, s.toDouble(), 1, BeetIdle.pose(n, 20 + s.toDouble())))) }
    }

    /** 신남의 처음 · 끝에서 고개만 다르다 — 기획안 식은 평소 자세에서 바로 0 으로 튀어서, 앱은 이어지게 섞는다. */
    private fun blended(kind: String, s: Double, want: List<String>): List<String> =
        if (kind != "EXCITED" || s / BeetAct.EXCITED.sec in .12.. .86) want else want.mapIndexed { i, w -> if (FIELDS[i] in setOf("head", "tilt", "roll")) "" else w }

    @Test fun 가만히_있을_때도_기획안과_같다() = rows("idle").forEach { r -> val (_, stage, t) = r[0].split(" "); same(r[0], r.drop(1), values(BeetIdle.pose(stage.toInt(), t.toDouble()))) }

    @Test fun 어느_순간에도_8도_넘게_기울지_않는다() {
        var most = .0
        for (from in 1..4) for (i in 0..900) most = maxOf(most, abs(BeetEvolution.of(from).at(i * .005).pose.leaning()))
        for (a in BeetAct.entries) for (stage in 1..5) for (phase in 0 until 7) for (i in 0..200) {
            val s = a.sec * i / 200; most = maxOf(most, abs(a.pose(stage, s, if (phase % 2 == 0) 1 else -1, BeetIdle.pose(stage, phase * 1.3 + s)).leaning()))
        }
        assertTrue("가장 많이 기운 각도 $most", most <= 8.0)
    }

    @Test fun 자라는_동안_한_바퀴_돌지_않는다() {
        for (from in 1..4) for (i in 0..800) {
            val p = BeetEvolution.of(from).at(i * .005).pose
            assertTrue("$from 단계 ${i * .005}초 turn ${p.turn}", abs(p.turn) <= 45.0); assertTrue("$from 단계 roll ${p.roll}", abs(p.roll) < Math.PI / 4)
        }
    }

    @Test fun 끝은_평소_자세로_이어진다() {
        for (from in 1..4) {
            val e = BeetEvolution.of(from); val t = e.end + .31 // 알은 버튼이 나온 뒤 .3초에 걸쳐 평소 자세로 마저 돌아온다
            same("$from 끝", values(BeetIdle.pose(from + 1, t)).map { it.toString() }, values(e.at(t).pose))
        }
        for (a in BeetAct.entries) for (stage in 1..5) for (s in listOf(.0, a.sec)) {
            val idle = BeetIdle.pose(stage, 30 + s); val p = a.pose(stage, s, 1, idle)
            assertEquals("$a $stage $s 기울기", idle.leaning(), p.leaning(), .15); assertEquals("$a $stage $s 높이", idle.y, p.y, .15); assertEquals("$a $stage $s 크기", idle.sx * idle.scale, p.sx * p.scale, .01)
        }
    }

    /** 다음 순간(1/60초)에 튀지 않는다 — 바뀌는 순간은 흰 빛이 덮는다. */
    @Test fun 움직임이_끊기지_않는다() {
        for (from in 1..4) {
            val e = BeetEvolution.of(from)
            for (i in 0 until 270) {
                val a = e.at(i / 60.0); val b = e.at((i + 1) / 60.0)
                if (a.grown != b.grown) continue
                assertTrue("$from ${i / 60.0} 기울기", abs(a.pose.leaning() - b.pose.leaning()) < 2.0); assertTrue("$from ${i / 60.0} 높이", abs(a.pose.y - b.pose.y) < 16.0)
            }
        }
    }

    @Test fun 길이는_알_4초_진화_3초_반() {
        assertEquals(4.0, BeetEvolution.of(1).end, .0); for (from in 2..4) assertEquals(3.5, BeetEvolution.of(from).end, .0)
        assertTrue(BeetEvolution.of(1).at(4.0).done); assertTrue(!BeetEvolution.of(3).at(3.49).done)
    }

    @Test fun 귀와_고리는_늦게_따라오되_정해진_폭을_넘지_않는다() {
        for (a in BeetAct.entries) for (i in 0..100) {
            val p = BeetFollow.pose(20 + a.sec * i / 100) { t -> val s = t - 20; if (s < 0 || s >= a.sec) BeetIdle.pose(5, t) else a.pose(5, s, 1, BeetIdle.pose(5, t)) }
            assertTrue(abs(p.earLag) <= 14.0 && abs(p.earDrop) <= 16.0 && abs(p.orbY) <= 9.0 && abs(p.haloLean) <= 8.0)
        }
    }

    private companion object {
        val FIELDS = "x y aura scale sx sy crack leak flat turn roll head tilt twist look lookY ear push sheen white glow blush haloIn haloTurn eyeS smile close glint heart".split(" ")
    }
}
