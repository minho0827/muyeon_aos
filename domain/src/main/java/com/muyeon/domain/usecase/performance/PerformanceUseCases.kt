package com.muyeon.domain.usecase.performance

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.model.performance.PerformanceDetail
import com.muyeon.domain.model.performance.PerformanceDetailFilter
import com.muyeon.domain.model.performance.PerformanceSummary
import com.muyeon.domain.model.search.PerformanceSearchParams
import com.muyeon.domain.model.search.SearchPage
import com.muyeon.domain.repository.PerformanceRepository

class GetPerformancePageUseCase(private val repo: PerformanceRepository) {
    suspend operator fun invoke(
        genre: String?, detail: PerformanceDetailFilter, cursor: String?,
        range: com.muyeon.domain.model.performance.PerformanceRangeFilter = com.muyeon.domain.model.performance.PerformanceRangeFilter(),
        today: java.time.LocalDate = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")),
    ): ApiResult<CursorPage<PerformanceSummary>> {
        val sub = (detail as? PerformanceDetailFilter.Sub)?.code
        val tag = (detail as? PerformanceDetailFilter.Tag)?.code
        if (range.isEmpty) return repo.page(genre = genre, subGenre = sub, tag = tag, cursor = cursor)
        val r = range.range(today)
        return repo.pageFiltered(
            genre, sub, tag, cursor,
            from = r?.first?.toString(), to = r?.second?.toString(),
            sidos = range.sido, gu = range.gu?.takeIf { range.sido != null },
        )
    }

    suspend fun regions() = repo.regions()
}

class GetPerformanceDetailUseCase(private val repo: PerformanceRepository) {
    suspend operator fun invoke(id: Long): ApiResult<PerformanceDetail> = repo.detail(id)
}

/** 공연 검색 한 페이지. */
class SearchPerformancesUseCase(private val repo: PerformanceRepository) {
    suspend operator fun invoke(params: PerformanceSearchParams, cursor: String?): ApiResult<SearchPage<PerformanceSummary>> = repo.search(params, cursor)
}

/** 공연 검색 개수(필터 시트 'N개 보기'). */
class CountPerformanceSearchUseCase(private val repo: PerformanceRepository) {
    suspend operator fun invoke(params: PerformanceSearchParams): ApiResult<Int> = repo.searchCount(params)
}
