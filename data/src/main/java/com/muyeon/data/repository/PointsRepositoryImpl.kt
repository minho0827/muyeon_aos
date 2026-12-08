package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.repository.PointsRepository
import com.muyeon.network.api.PointsApi
import com.squareup.moshi.Moshi

/** ★ 2026-12-08 포인트 저장소 — DTO → 앱 모델만(캐시 없음). */
class PointsRepositoryImpl(
    private val api: PointsApi,
    private val moshi: Moshi,
) : PointsRepository {
    override suspend fun me(): ApiResult<PointsSummary> =
        safeApiCall(moshi) { api.me() }.map { it.toDomain() }

    override suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage> =
        safeApiCall(moshi) { api.history(cursor, limit, type.code) }.map { it.toDomain() }

    override suspend fun rules(): ApiResult<PointsRules> =
        safeApiCall(moshi) { api.rules() }.map { it.toDomain() }
}
