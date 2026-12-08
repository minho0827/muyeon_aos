package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary

/** ★ 2026-12-08 포인트(/points 아래 경로, 로그인 필수). */
interface PointsRepository {
    suspend fun me(): ApiResult<PointsSummary>
    /** [cursor] null = 첫 쪽. */
    suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage>
    suspend fun rules(): ApiResult<PointsRules>
}
