package com.muyeon.app.ui.ailesson

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 반복 · 예약 칸 · 서버 payload · 가격 검사. 2026-12-17(목) 기준. */
class AiLessonScheduleTest {
    private val today = "2026-12-17"
    private val rows = listOf(TimeRow(2, "19:00", "20:00"), TimeRow(4, "19:00", "20:00"), TimeRow(6, "10:00", "11:00"))

    @Test fun 반복안함_이번주_날짜항목() {
        val o = JSONObject()
        AiLessonSchedule.applyTo(o, rows, RepeatSpec(RepeatMode.NONE), today)
        assertEquals("ONEDAY", o.getString("lessonKind"))
        val s = o.getJSONArray("schedule")
        // 목 12-17 · 토 12-19 · 화 12-22
        assertEquals(listOf("2026-12-17", "2026-12-19", "2026-12-22"), (0 until s.length()).map { s.getJSONObject(it).getString("date") })
        assertFalse(o.has("repeatWeeks"))
        assertEquals(60, o.getInt("duration"))
    }

    @Test fun 매주_8주_repeatWeeks() {
        val o = JSONObject()
        AiLessonSchedule.applyTo(o, rows, RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.Weeks(8)), today)
        assertEquals("REGULAR", o.getString("lessonKind"))
        assertEquals(8, o.getInt("repeatWeeks"))
        assertEquals(3, o.getJSONArray("schedule").length())
        assertEquals(2, o.getJSONArray("schedule").getJSONObject(0).getInt("dayOfWeek"))
        assertEquals(24, AiLessonSchedule.slots(rows, RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.Weeks(8)), today).size)
        assertEquals("2027-02-10", AiLessonSchedule.endDate(RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.Weeks(8)), today))
    }

    @Test fun 날짜지정_endDate_종료없음_weeksAhead() {
        val d = JSONObject()
        AiLessonSchedule.applyTo(d, rows, RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.OnDate("2027-01-13")), today)
        assertEquals("2027-01-13", d.getString("endDate"))
        assertFalse(d.has("repeatWeeks"))
        val n = JSONObject()
        AiLessonSchedule.applyTo(n, rows, RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.Never), today)
        assertEquals(0, n.getInt("repeatWeeks"))
        assertEquals(8, n.getInt("weeksAhead"))
        assertNull(AiLessonSchedule.endDate(RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.Never), today))
    }

    @Test fun 휠_시간검사_5분() {
        assertFalse(AiLessonSchedule.validRange("19:00", "19:00"))
        assertFalse(AiLessonSchedule.validRange("19:00", "18:55"))
        assertTrue(AiLessonSchedule.validRange("19:00", "19:05"))
        assertEquals("19:05", AiLessonSchedule.snap("19:07"))
        assertEquals("06:00", AiLessonSchedule.snap("05:00"))
        assertEquals(18, AiLessonSchedule.HOURS.size)
        assertEquals(12, AiLessonSchedule.MINUTES.size)
    }

    @Test fun 가격검사() {
        assertEquals(AiLessonPrice.Check.Range, AiLessonPrice.check("9000"))
        assertEquals(AiLessonPrice.Check.Range, AiLessonPrice.check("1001000"))
        assertEquals(AiLessonPrice.Check.Step, AiLessonPrice.check("45500"))
        assertEquals(AiLessonPrice.Check.Ok(45000), AiLessonPrice.check("45,000"))
        assertEquals("1,000,000", AiLessonPrice.comma("1000000"))
        assertTrue(AiLessonPrice.decided(PriceChoice.Skip))
        assertNull(AiLessonPrice.value(PriceChoice.Skip))
    }

    @Test fun 저장형식_왕복() {
        val r = RepeatSpec(RepeatMode.WEEKLY, RepeatEnd.OnDate("2027-01-13"))
        assertEquals(r, AiLessonJson.decodeRepeat(AiLessonJson.encodeRepeat(r)))
        assertEquals(PriceChoice.Custom("45000"), AiLessonJson.decodePrice(AiLessonJson.encodePrice(PriceChoice.Custom("45000"))))
        val c = ComposeState("d1", "제목", listOf(com.muyeon.app.ui.blocks.ContentBlock.Text("a", "본문"), com.muyeon.app.ui.blocks.ContentBlock.Image("b", "https://x/1.jpg", null)), dirty = true)
        assertEquals(c, AiLessonJson.decodeCompose(AiLessonJson.encodeCompose(c)))
        assertEquals(300, AiLessonJson.rewardPoints("""{"id":1,"reward":{"points":300}}"""))
        assertNull(AiLessonJson.rewardPoints("""{"id":1,"reward":null}"""))
        assertEquals("a\nb", AiLessonJson.rewriteValue("""{"value":["a","b"]}"""))
    }
}
