package com.muyeon.app.ui.jobposting.power

import com.muyeon.app.ui.points.PointsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.time.Instant

class PowerBillTest {
    @Test fun 공고_200_파워_300_합계_500() {
        val b = PowerBill(200, 300, on = true, balance = 1624)
        assertEquals(500, b.total); assertEquals(1124L, b.after); assertFalse(b.short)
        assertEquals(200, b.copy(on = false).total)
    }

    @Test fun 모자라면_부족과_모으기_시트값() {
        val b = PowerBill(200, 300, on = true, balance = 350)
        assertTrue(b.short); assertEquals(150, b.shortfall)
        val s = b.shortage()!!
        assertEquals("POSTING_POWER", s.feature); assertEquals(500, s.required); assertEquals(350, s.balance); assertEquals(150, s.shortfall)
        assertNull(s.breakdown)
        assertEquals("공고 200P + 파워 공고 300P ·", b.shortage("공고 200P + 파워 공고 300P ·")!!.breakdown)
    }

    @Test fun 보유를_모르면_부족_아님() {
        val b = PowerBill(200, 300, on = true, balance = null)
        assertFalse(b.short); assertNull(b.after); assertNull(b.shortage())
    }

    @Test fun 칸이_꺼졌으면_파워를_안_싣는다() {
        val off = PowerWriteUi(guide = PointsUiState.Empty, on = true)
        assertNull(off.sendStyle); assertEquals(200, off.bill(200, 300).total)
        val on = PowerWriteUi(guide = PointsUiState.Content(false), on = true)
        assertEquals(on.style, on.sendStyle); assertEquals(500, on.bill(200, 300).total)
    }

    @Test fun 내_공고_줄_파워값() {
        val now = Instant.parse("2026-12-18T03:00:00Z")
        assertNull(PostingPower.from(JSONObject().put("kind", "SUB").put("canPower", true)))
        assertNull(PostingPower.from(JSONObject().put("kind", "JOB")))
        val active = PostingPower.from(JSONObject().put("kind", "JOB").put("powerUntil", "2026-12-18T05:04:00.000Z").put("powerActive", true)
            .put("canPower", false).put("powerCost", 300).put("powerStyle", JSONObject().put("anim", "A").put("color", "sky")))!!
        assertTrue(active.activeAt(now)); assertFalse(active.canRepost(now))
        assertEquals("14:04", PowerTime.hm(active.until!!))
        assertEquals(com.muyeon.domain.model.recruit.PowerAnim.A, active.style!!.anim)
        val ended = PostingPower.from(JSONObject().put("kind", "JOB").put("powerUntil", "2026-12-17T05:04:00.000Z").put("canPower", true).put("powerCost", 300))!!
        assertFalse(ended.activeAt(now)); assertTrue(ended.canRepost(now))
        val never = PostingPower.from(JSONObject().put("kind", "JOB").put("powerUntil", JSONObject.NULL).put("canPower", true).put("powerCost", 300))!!
        assertFalse(never.canRepost(now))
    }

    @Test fun 노출_시간은_비용표_powerHours_없으면_48() {
        val t = com.muyeon.app.ui.points.PointCostTable.parse("""{"costs":{"POSTING_POWER":300},"powerHours":72}""")!!
        assertEquals(72, t.powerHours); assertEquals(300L, t.cost("POSTING_POWER"))
        assertEquals(48, com.muyeon.app.ui.points.PointCostTable.parse("""{"costs":{}}""")!!.powerHours)
        assertEquals(48, com.muyeon.app.ui.points.PointCostTable.parse("""{"powerHours":0}""")!!.powerHours)
    }
}
