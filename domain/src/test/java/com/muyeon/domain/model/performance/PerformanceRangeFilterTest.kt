package com.muyeon.domain.model.performance

import com.muyeon.domain.model.performance.PerformanceRangeFilter.Quick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 12-19 공연 거르기 — 이번 주말(그 주 토 · 일, 일요일이면 그날만) · 이번 달(오늘~말일) · 직접 고른 날. */
class PerformanceRangeFilterTest {
    private val wed = LocalDate.of(2026, 12, 16)

    @Test fun weekendFromWeekday() = assertEquals(LocalDate.of(2026, 12, 19) to LocalDate.of(2026, 12, 20), PerformanceRangeFilter.weekend(wed))
    @Test fun weekendOnSaturday() = assertEquals(LocalDate.of(2026, 12, 19) to LocalDate.of(2026, 12, 20), PerformanceRangeFilter.weekend(LocalDate.of(2026, 12, 19)))
    @Test fun weekendOnSunday() = assertEquals(LocalDate.of(2026, 12, 20) to LocalDate.of(2026, 12, 20), PerformanceRangeFilter.weekend(LocalDate.of(2026, 12, 20)))
    @Test fun month() = assertEquals(wed to LocalDate.of(2026, 12, 31), PerformanceRangeFilter(quick = Quick.MONTH).range(wed))
    @Test fun today() = assertEquals(wed to wed, PerformanceRangeFilter(quick = Quick.TODAY).range(wed))
    @Test fun picked() {
        val f = LocalDate.of(2026, 12, 24)
        assertEquals(f to f, PerformanceRangeFilter(from = f).range(wed))
    }
    @Test fun empty() {
        assertTrue(PerformanceRangeFilter().isEmpty)
        assertNull(PerformanceRangeFilter(sido = "11").range(wed))
    }
}
