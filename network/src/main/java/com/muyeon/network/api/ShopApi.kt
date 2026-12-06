package com.muyeon.network.api

import com.muyeon.network.dto.shop.ShopBrandDetailDto
import com.muyeon.network.dto.shop.ShopBrandIndexDto
import com.muyeon.network.dto.shop.ShopBrandRowDto
import com.muyeon.network.dto.shop.ShopCategoriesDto
import com.muyeon.network.dto.shop.ShopCategoryHomeDto
import com.muyeon.network.dto.shop.ShopCountDto
import com.muyeon.network.dto.shop.ShopFiltersDto
import com.muyeon.network.dto.shop.ShopPageDto
import com.muyeon.network.dto.shop.ShopProductCardDto
import com.muyeon.network.dto.shop.ShopProductDetailDto
import com.muyeon.network.dto.shop.ShopScrapDto
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/**
 * ★ 2026-12-06 쇼핑 카테고리 · 브랜드 — 출처: SHOP_CONTRACT.md(shop 모듈).
 *   상품 필터는 칸이 많아 [QueryMap] 하나로 보낸다(값을 비운 칸은 저장소가 빼고 넘긴다).
 */
interface ShopApi {
    @GET(ApiEndpoints.Shop.CATEGORIES)
    suspend fun categories(): Response<ShopCategoriesDto>

    @GET(ApiEndpoints.Shop.CATEGORY_HOME)
    suspend fun categoryHome(@Path("id") id: Long): Response<ShopCategoryHomeDto>

    @GET(ApiEndpoints.Shop.PRODUCTS)
    suspend fun products(@QueryMap query: Map<String, String>): Response<ShopPageDto<ShopProductCardDto>>

    @GET(ApiEndpoints.Shop.BRAND_PRODUCTS)
    suspend fun brandProducts(@Path("id") brandId: Long, @QueryMap query: Map<String, String>): Response<ShopPageDto<ShopProductCardDto>>

    @GET(ApiEndpoints.Shop.PRODUCT_COUNT)
    suspend fun productCount(@QueryMap query: Map<String, String>): Response<ShopCountDto>

    @GET(ApiEndpoints.Shop.PRODUCT)
    suspend fun product(@Path("id") id: Long, @Query("from") from: String? = null): Response<ShopProductDetailDto>

    @GET(ApiEndpoints.Shop.FILTERS)
    suspend fun filters(@Query("category") category: Long?, @Query("sub") sub: Long?, @Query("brand") brand: Long?): Response<ShopFiltersDto>

    @GET(ApiEndpoints.Shop.BRANDS)
    suspend fun brands(
        @Query("tab") tab: String,
        @Query("lang") lang: String,
        @Query("q") q: String?,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): Response<ShopPageDto<ShopBrandRowDto>>

    @GET(ApiEndpoints.Shop.BRAND_INDEX)
    suspend fun brandIndex(@Query("tab") tab: String, @Query("lang") lang: String, @Query("q") q: String?): Response<ShopBrandIndexDto>

    @GET(ApiEndpoints.Shop.BRAND)
    suspend fun brand(@Path("id") id: Long, @Query("from") from: String? = null): Response<ShopBrandDetailDto>

    @POST(ApiEndpoints.Shop.BRAND_SCRAP)
    suspend fun scrapBrand(@Path("id") id: Long): Response<ShopScrapDto>

    @DELETE(ApiEndpoints.Shop.BRAND_SCRAP)
    suspend fun unscrapBrand(@Path("id") id: Long): Response<ShopScrapDto>

    @POST(ApiEndpoints.Shop.PRODUCT_SCRAP)
    suspend fun scrapProduct(@Path("id") id: Long): Response<ShopScrapDto>

    @DELETE(ApiEndpoints.Shop.PRODUCT_SCRAP)
    suspend fun unscrapProduct(@Path("id") id: Long): Response<ShopScrapDto>
}
