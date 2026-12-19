package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListPage
import com.muyeon.domain.model.reqlist.ReqListQuery

/** ★ 2026-12-18 레슨을 찾는 회원 새 목록 — GET /quotes/available?v=2 · 숨기기(quote-hides.service.ts). 모두 로그인. */
interface ReqListRepository {
    suspend fun page(query: ReqListQuery): ApiResult<ReqListPage>
    suspend fun hideQuote(quoteId: Long): ApiResult<Unit>
    suspend fun unhideQuote(quoteId: Long): ApiResult<Unit>
    suspend fun hideRequester(userId: Long): ApiResult<Unit>
    suspend fun unhideRequester(userId: Long): ApiResult<Unit>
    /** ★ 2026-12-19 요청 카드 하나 — 받는 중이 아니면(open=false) · 없으면 null. 예전 서버(404)도 null. */
    suspend fun card(id: Long): ApiResult<ReqListItem?> = ApiResult.Success(null)
}
