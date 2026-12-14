package com.muyeon.network.api

import com.muyeon.network.dto.deposit.AskDepositBody
import com.muyeon.network.dto.deposit.DepositOptionsDto
import com.muyeon.network.dto.deposit.DepositSettlementPageDto
import com.muyeon.network.dto.deposit.PayoutAccountBody
import com.muyeon.network.dto.deposit.PayoutAccountDto
import com.muyeon.network.dto.deposit.SetDepositBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** ★ 2026-12-14 채팅 예약금 — 로그인 필수(공통 토큰 인터셉터). 결과 본문이 필요 없는 호출은 ResponseBody. */
interface LessonDepositApi {
    @GET(ApiEndpoints.LessonDeposits.OPTIONS)
    suspend fun options(@Query("roomId") roomId: Int): Response<DepositOptionsDto>

    @POST(ApiEndpoints.LessonDeposits.CONSENT)
    suspend fun consent(): Response<ResponseBody>

    @POST(ApiEndpoints.LessonDeposits.SET)
    suspend fun set(@Body body: SetDepositBody): Response<ResponseBody>

    @POST(ApiEndpoints.LessonDeposits.ASK)
    suspend fun ask(@Body body: AskDepositBody): Response<ResponseBody>

    @DELETE(ApiEndpoints.LessonDeposits.ONE)
    suspend fun cancelRequest(@Path("id") id: Int): Response<ResponseBody>

    @POST(ApiEndpoints.LessonDeposits.CANCEL)
    suspend fun studentCancel(@Path("id") id: Int): Response<ResponseBody>

    /** [cursor] null = 첫 쪽(Retrofit 은 null 쿼리를 빼고 보낸다). */
    @GET(ApiEndpoints.LessonDeposits.SETTLEMENTS)
    suspend fun settlements(@Query("cursor") cursor: String?): Response<DepositSettlementPageDto>

    @GET(ApiEndpoints.LessonDeposits.PAYOUT_ACCOUNT)
    suspend fun payoutAccount(): Response<PayoutAccountDto>

    @PUT(ApiEndpoints.LessonDeposits.PAYOUT_ACCOUNT)
    suspend fun savePayoutAccount(@Body body: PayoutAccountBody): Response<PayoutAccountDto>
}
