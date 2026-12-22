package com.muyeon.network.api

import com.muyeon.network.dto.shop.ShopBenefitClaimDto
import com.muyeon.network.dto.shop.ShopBenefitEventBody
import com.muyeon.network.dto.shop.ShopMallContextDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** ★ 2026-12-22 브랜드 혜택(할인 코드) — 로그인 선택(토큰은 SessionHeadersInterceptor 가 있으면 붙인다). 받기만 로그인 필수. */
interface ShopBenefitApi {
    @GET(ApiEndpoints.ShopBenefit.MALL_CONTEXT)
    suspend fun mallContext(@Query("url") url: String): Response<ShopMallContextDto>

    @POST(ApiEndpoints.ShopBenefit.EVENTS)
    suspend fun event(@Path("id") id: Long, @Body body: ShopBenefitEventBody): Response<ResponseBody>

    @POST(ApiEndpoints.ShopBenefit.CLAIM)
    suspend fun claim(@Path("id") id: Long): Response<ShopBenefitClaimDto>
}
