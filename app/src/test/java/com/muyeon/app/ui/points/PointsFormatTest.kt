package com.muyeon.app.ui.points

import com.muyeon.domain.model.points.PointEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-08 포인트 숫자·날짜·달 묶음 규칙. */
class PointsFormatTest {
    private fun e(id: Long, at: String, amount: Long = 10) = PointEntry(id, amount, "style_view", 100, null, at)

    @Test fun number_groups_thousands() {
        assertEquals("0", PointsFormat.number(0))
        assertEquals("12,340", PointsFormat.number(12340))
        assertEquals("99,999,999", PointsFormat.number(99_999_999))
    }

    @Test fun signed_amount() {
        assertEquals("+10", PointsFormat.signed(10))
        assertEquals("-500", PointsFormat.signed(-500))
        assertEquals("-1,234,567", PointsFormat.signed(-1_234_567))
        assertEquals("0", PointsFormat.signed(0))
    }

    @Test fun percent_from_rate() {
        assertEquals("30", PointsFormat.percent(0.3))
        assertEquals("5", PointsFormat.percent(0.05))
        assertEquals("12.5", PointsFormat.percent(0.125))
        assertEquals("100", PointsFormat.percent(1.0))
    }

    @Test fun iso_utc_to_kst() {
        // UTC 15:30 = 한국 다음 날 00:30.
        val t = PointsFormat.kst("2026-11-30T15:30:00.000Z")!!
        assertEquals(PointsKstTime(2026, 12, 1, 0, 30), t)
        assertEquals("12.1 00:30", PointsFormat.rowDate("2026-11-30T15:30:00.000Z"))
        assertEquals("12.8 09:05", PointsFormat.rowDate("2026-12-08T00:05:00Z"))
        // 시간대가 붙어 온 값.
        assertEquals("12.8 09:05", PointsFormat.rowDate("2026-12-08T09:05:00+09:00"))
    }

    @Test fun bad_iso_falls_back() {
        assertNull(PointsFormat.kst("어제"))
        assertNull(PointsFormat.kst(null))
        assertEquals("2026-12-08", PointsFormat.rowDate("2026-12-08Tbad"))
    }

    @Test fun group_by_kst_month_keeps_order() {
        val items = listOf(
            e(1, "2026-12-08T00:00:00Z"),
            e(2, "2026-11-30T15:30:00Z"), // 한국 12월 1일 → 12월 묶음
            e(3, "2026-11-30T14:59:00Z"), // 한국 11월 30일 23:59 → 11월
            e(4, "2025-12-31T16:00:00Z"), // 한국 2026년 1월 1일
            e(5, "bad"),
        )
        val g = PointsFormat.groupByMonth(items)
        assertEquals(listOf(2026 to 12, 2026 to 11, 2026 to 1, 0 to 0), g.map { it.year to it.month })
        assertEquals(listOf(1L, 2L), g[0].entries.map { it.id })
        assertEquals(listOf(3L), g[1].entries.map { it.id })
        assertEquals(listOf(5L), g[3].entries.map { it.id })
    }

    @Test fun same_month_split_apart_is_one_group() {
        val g = PointsFormat.groupByMonth(listOf(e(1, "2026-12-08T00:00:00Z"), e(2, "2026-11-08T00:00:00Z"), e(3, "2026-12-01T00:00:00Z")))
        assertEquals(2, g.size)
        assertEquals(listOf(1L, 3L), g[0].entries.map { it.id })
        assertEquals(g.map { it.key }.distinct().size, g.size)
    }
}
