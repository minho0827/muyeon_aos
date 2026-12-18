package com.muyeon.domain.model.reqlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-18 레슨을 찾는 회원 — 필터 수 · 지역 고르기 · 서버 쿼리(req-list-api.md 1절). */
class ReqListFilterTest {
    @Test fun `빈 필터는 0개 · v=2 와 탭 · 정렬만 보낸다`() {
        val f = ReqListFilter()
        assertEquals(0, f.count)
        assertTrue(f.isEmpty)
        assertEquals(
            mapOf("v" to "2", "page" to "0", "requesterType" to "GENERAL", "sort" to "new"),
            ReqListQuery().params(),
        )
    }

    @Test fun `필터 수 — 지역은 시·도와 구·군을 합쳐 하나 · 토글도 센다`() {
        val f = ReqListFilter(regionCodes = setOf("11", "41570"), categories = setOf("ballet"), asap = true, notSent = true)
        assertEquals(4, f.count)
    }

    @Test fun `시·도 전체를 켜면 그 시·도 구·군은 빠진다`() {
        val f = ReqListFilter(regionCodes = setOf("11680", "11650", "41570")).toggleSido("11")
        assertEquals(setOf("11", "41570"), f.regionCodes)
        assertEquals(setOf("41570"), f.toggleSido("11").regionCodes)
    }

    @Test fun `구·군을 켜면 그 시·도 전체는 빠진다`() {
        val f = ReqListFilter(regionCodes = setOf("11", "41")).toggleGu("11680")
        assertEquals(setOf("41", "11680"), f.regionCodes)
        assertTrue(f.hasGuIn("11"))
        assertFalse(f.hasGuIn("41"))
        assertEquals(setOf("41"), f.toggleGu("11680").regionCodes)
    }

    @Test fun `쿼리 — 목록은 정렬해 쉼표로 · 토글 · 숨긴 목록 · 쪽`() {
        val q = ReqListQuery(
            tab = ReqRequesterType.ACADEMY,
            filter = ReqListFilter(
                regionCodes = setOf("41570", "11"), categories = setOf("modern", "ballet"), days = setOf("wed", "mon"),
                times = setOf("evening"), formats = setOf("private"), classes = setOf("adult"), methods = setOf("visitThem", "any"),
                asap = true, notSent = true,
            ),
            sort = ReqSort.DEADLINE, hiddenOnly = true, page = 2,
        ).params()
        assertEquals("2", q["v"])
        assertEquals("2", q["page"])
        assertEquals("ACADEMY", q["requesterType"])
        assertEquals("deadline", q["sort"])
        assertEquals("11,41570", q["regionCodes"])
        assertEquals("ballet,modern", q["categories"])
        assertEquals("mon,wed", q["days"])
        assertEquals("evening", q["times"])
        assertEquals("private", q["formats"])
        assertEquals("adult", q["classes"])
        assertEquals("any,visitThem", q["method"])
        assertEquals("asap", q["when"])
        assertEquals("1", q["notSent"])
        assertEquals("1", q["hidden"])
    }

    @Test fun `정렬 · 보기 — 모르는 값은 기본(최신순 · 그리드)`() {
        assertEquals(ReqSort.NEW, ReqSort.of("few"))
        assertEquals(ReqSort.DEADLINE, ReqSort.of("deadline"))
        assertEquals(ReqViewMode.GRID, ReqViewMode.of(null))
        assertEquals(ReqViewMode.LARGE, ReqViewMode.of("large"))
    }
}
