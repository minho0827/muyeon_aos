package com.muyeon.network.api

import com.muyeon.network.dto.shop.ShopManageBrandsDto
import com.muyeon.network.dto.shop.ShopManageIdDto
import com.muyeon.network.dto.shop.ShopManageProductDto
import com.muyeon.network.dto.shop.ShopManageRowDto
import com.muyeon.network.dto.shop.ShopManageStatusBody
import com.muyeon.network.dto.shop.ShopPageDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** ★ 2026-12-06 내 브랜드 상품 관리 — SHOP_MANAGE_CONTRACT.md(로그인 필수). */
interface ShopManageApi {
    @GET(ApiEndpoints.ShopManage.BRANDS)
    suspend fun brands(): Response<ShopManageBrandsDto>

    @GET(ApiEndpoints.ShopManage.PRODUCTS)
    suspend fun products(
        @Query("brandId") brandId: Long?,
        @Query("status") status: String?,
        @Query("q") q: String?,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): Response<ShopPageDto<ShopManageRowDto>>

    @GET(ApiEndpoints.ShopManage.PRODUCT)
    suspend fun product(@Path("id") id: Long): Response<ShopManageProductDto>

    @POST(ApiEndpoints.ShopManage.PRODUCTS)
    suspend fun create(@Body body: ShopManageProductDto): Response<ShopManageIdDto>

    @PUT(ApiEndpoints.ShopManage.PRODUCT)
    suspend fun update(@Path("id") id: Long, @Body body: ShopManageProductDto): Response<ShopManageIdDto>

    @PATCH(ApiEndpoints.ShopManage.STATUS)
    suspend fun status(@Path("id") id: Long, @Body body: ShopManageStatusBody): Response<ResponseBody>
}
