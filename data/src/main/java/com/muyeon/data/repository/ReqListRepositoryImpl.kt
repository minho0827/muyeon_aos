package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.reqlist.ReqListPage
import com.muyeon.domain.model.reqlist.ReqListQuery
import com.muyeon.domain.repository.ReqListRepository
import com.muyeon.network.api.ReqListApi
import com.squareup.moshi.Moshi

/** ★ 2026-12-18 레슨을 찾는 회원 새 목록 — 웹 callGetAvailableQuotes(v=2) · 숨기기와 같은 호출. */
class ReqListRepositoryImpl(private val api: ReqListApi, private val moshi: Moshi) : ReqListRepository {
    override suspend fun page(query: ReqListQuery): ApiResult<ReqListPage> =
        safeApiCall(moshi) { api.page(query.params()) }.map { it.toDomain(query.page) }

    override suspend fun card(id: Long): ApiResult<com.muyeon.domain.model.reqlist.ReqListItem?> =
        safeApiCall(moshi) { api.card(id) }.map { dto -> if (dto.open == false) null else dto.toCard(dto.dayCodes.orEmpty()) }

    override suspend fun hideQuote(quoteId: Long): ApiResult<Unit> = safeApiCall(moshi) { api.hideQuote(quoteId) }.map { }
    override suspend fun unhideQuote(quoteId: Long): ApiResult<Unit> = safeApiCall(moshi) { api.unhideQuote(quoteId) }.map { }
    override suspend fun hideRequester(userId: Long): ApiResult<Unit> = safeApiCall(moshi) { api.hideRequester(userId) }.map { }
    override suspend fun unhideRequester(userId: Long): ApiResult<Unit> = safeApiCall(moshi) { api.unhideRequester(userId) }.map { }
}
