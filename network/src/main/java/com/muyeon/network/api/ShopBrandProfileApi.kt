package com.muyeon.network.api

import com.muyeon.network.dto.shop.ShopBrandProfileBody
import com.muyeon.network.dto.shop.ShopBrandProfileDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** ★ 2026-12-07 내 브랜드 정보 — 로그인 필수(다른 /shop/manage 와 같은 토큰). */
interface ShopBrandProfileApi {
    @GET(ApiEndpoints.ShopManage.BRAND_PROFILE)
    suspend fun profile(@Path("id") id: Long): Response<ShopBrandProfileDto>

    @PUT(ApiEndpoints.ShopManage.BRAND_PROFILE)
    suspend fun update(@Path("id") id: Long, @Body body: ShopBrandProfileBody): Response<ShopBrandProfileDto>
}
