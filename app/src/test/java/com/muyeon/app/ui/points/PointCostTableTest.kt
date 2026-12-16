package com.muyeon.app.ui.points

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-17 관리자 금액 — 응답 값 우선, 빠진 칸은 마지막 받은 값 → 지금 값. */
class PointCostTableTest {
    @Test fun 응답값_그대로() {
        val t = PointCostTable.parse("""{"enabled":true,"version":7,"costs":{"POSTING_BUMP":400,"REMIND":0},"settings":{"drawMin":30,"drawMax":300,"attendanceStreakDays":4,"streakBonus":3,"drawMaxMultiplier":6}}""")!!
        assertEquals(7, t.version)
        assertEquals(400, t.cost(PointCostTable.POSTING_BUMP))
        assertEquals(0, t.cost(PointCostTable.REMIND)) // 끈 기능 = 0P
        assertEquals(30, t.drawMin); assertEquals(300, t.drawMax); assertEquals(4, t.streakDays); assertEquals(3, t.streakBonus); assertEquals(6, t.drawMaxMultiplier)
    }

    @Test fun 예전모양_items만() {
        val t = PointCostTable.parse("""{"enabled":true,"items":[{"feature":"QUOTE_SEND","label":"견적 보내기","cost":250}]}""")!!
        assertEquals(250, t.cost(PointCostTable.QUOTE_SEND))
        assertEquals(300, t.cost(PointCostTable.POSTING_BUMP))
    }

    @Test fun 빠진칸은_마지막받은값() {
        val last = PointCostTable.parse("""{"costs":{"POSTING_BUMP":450},"settings":{"drawMax":250}}""")!!
        val t = PointCostTable.parse("""{"costs":{"REMIND":120}}""", last)!!
        assertEquals(450, t.cost(PointCostTable.POSTING_BUMP))
        assertEquals(120, t.cost(PointCostTable.REMIND))
        assertEquals(250, t.drawMax)
    }

    @Test fun 잘못된본문은_null_지금값유지() {
        assertNull(PointCostTable.parse("<html>"))
        assertEquals(500, PointCostTable.DEFAULT.cost(PointCostTable.LESSON_REQUEST_BROADCAST))
    }
}
