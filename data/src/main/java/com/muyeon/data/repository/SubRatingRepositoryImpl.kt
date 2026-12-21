package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.repository.SubRatingRepository
import com.muyeon.network.api.AccountApi
import com.muyeon.network.dto.account.SubRatingBody
import com.muyeon.network.dto.account.SubRatingPaidBody
import com.squareup.moshi.Moshi

/** ★ 2026-12-21 대타 매너 온도 · 서로 평가 — AccountApi(대타 신뢰도와 같은 창구). */
class SubRatingRepositoryImpl(private val api: AccountApi, private val moshi: Moshi) : SubRatingRepository {
    override suspend fun mine(): ApiResult<MySubManner> = safeApiCall(moshi) { api.mySubManner() }.map { it.toDomain() }

    override suspend fun form(applicationId: Long): ApiResult<SubRatingForm> =
        safeApiCall(moshi) { api.subRating(applicationId) }.map { it.toDomain(applicationId) }

    override suspend fun submit(applicationId: Long, mood: String, goodTags: List<String>, badTags: List<String>, paid: String?): ApiResult<SubRatingForm> =
        safeApiCall(moshi) { api.submitSubRating(applicationId, SubRatingBody(mood, goodTags, badTags, paid)) }.map { it.toDomain(applicationId) }

    override suspend fun answerPaid(applicationId: Long, paid: String): ApiResult<SubRatingForm> =
        safeApiCall(moshi) { api.answerSubRatingPaid(applicationId, SubRatingPaidBody(paid)) }.map { it.toDomain(applicationId) }
}
