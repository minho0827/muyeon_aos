package com.muyeon.network.api

import com.muyeon.network.dto.reqlist.ReqHideResultDto
import com.muyeon.network.dto.reqlist.ReqListPageDto
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.QueryMap

/** 출처: ApiEndpoints.ReqList 주석. */
interface ReqListApi {
    /** ★ 2026-12-19 요청 카드 하나(알림 · 링크로 연 옛 요청) — GET /quotes/home/card/:id · 볼 수 없거나 취소됨이면 404. */
    @GET("${ApiEndpoints.API}/quotes/home/card/{id}")
    suspend fun card(@Path("id") id: Long): Response<com.muyeon.network.dto.quotefeed.QuoteFeedItemDto>

    @GET(ApiEndpoints.ReqList.AVAILABLE)
    suspend fun page(@QueryMap(encoded = false) query: Map<String, String>): Response<ReqListPageDto>

    @POST(ApiEndpoints.ReqList.QUOTE_HIDE)
    suspend fun hideQuote(@Path("quoteId") quoteId: Long): Response<ReqHideResultDto>

    @DELETE(ApiEndpoints.ReqList.QUOTE_HIDE)
    suspend fun unhideQuote(@Path("quoteId") quoteId: Long): Response<ReqHideResultDto>

    @POST(ApiEndpoints.ReqList.REQUESTER_HIDE)
    suspend fun hideRequester(@Path("userId") userId: Long): Response<ReqHideResultDto>

    @DELETE(ApiEndpoints.ReqList.REQUESTER_HIDE)
    suspend fun unhideRequester(@Path("userId") userId: Long): Response<ReqHideResultDto>
}
