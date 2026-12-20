package com.muyeon.domain.model.performance

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.repository.PerformanceRepository
import com.muyeon.domain.usecase.performance.GetPerformancePageUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.LocalDate

/** 12-19 — 거르기 없으면 예전 page, 있으면 from · to · sidos · gu(gu 는 시 · 도가 있을 때만). */
class GetPerformancePageRangeTest {
    private val calls = mutableListOf<String>()
    private val repo = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PerformanceRepository::class.java)) { _, m, args ->
        when (m.name) {
            "page" -> { calls += "page"; ApiResult.Success(CursorPage(emptyList<PerformanceSummary>(), null)) }
            "regions" -> { calls += "regions ${args.take(5).joinToString(" ")}"; ApiResult.Success(emptyList<PerformanceRegion>()) }
            "pageFiltered" -> { calls += "filtered ${args[4]} ${args[5]} ${args[6]} ${args[7]}"; ApiResult.Success(CursorPage(emptyList<PerformanceSummary>(), null, 3)) }
            else -> throw UnsupportedOperationException(m.name)
        }
    } as PerformanceRepository

    @Test fun routes() = runBlocking {
        val uc = GetPerformancePageUseCase(repo)
        val today = LocalDate.of(2026, 12, 16)
        uc(null, PerformanceDetailFilter.All, null, PerformanceRangeFilter(), today)
        uc(null, PerformanceDetailFilter.All, null, PerformanceRangeFilter(quick = PerformanceRangeFilter.Quick.WEEKEND, sido = "11", gu = "종로구"), today)
        uc(null, PerformanceDetailFilter.All, null, PerformanceRangeFilter(gu = "종로구", from = today), today)
        assertEquals(listOf("page", "filtered 2026-12-19 2026-12-20 11 종로구", "filtered 2026-12-16 2026-12-16 null null"), calls)
    }

    /** ★ 12-20 지역 시트 숫자는 목록과 같은 장르 · 세부 · 날짜(지역은 빼고) — 한국무용인데 "인천 2" → 적용 0개 이던 것. */
    @Test fun regionsFollowListFilter() = runBlocking {
        val uc = GetPerformancePageUseCase(repo)
        val today = LocalDate.of(2026, 12, 16)
        uc.regions(null, PerformanceDetailFilter.All, PerformanceRangeFilter(), today)
        uc.regions("한국무용", PerformanceDetailFilter.Sub("TRAD"), PerformanceRangeFilter(quick = PerformanceRangeFilter.Quick.WEEKEND), today)
        assertEquals(listOf("regions null null null null null", "regions 한국무용 TRAD null 2026-12-19 2026-12-20"), calls)
    }
}
