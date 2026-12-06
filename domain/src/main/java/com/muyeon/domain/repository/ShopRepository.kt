package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopScrapResult

/** ★ 2026-12-06 쇼핑 카테고리 · 브랜드 — 서버 shop 모듈(/api/shop/…). */
interface ShopRepository {
    suspend fun categories(): ApiResult<List<ShopCategory>>
    suspend fun categoryHome(id: Long): ApiResult<ShopCategoryHome>
    /** [brandId] 가 있으면 브랜드 상세의 브랜드 고정 목록(/shop/brands/:id/products). */
    suspend fun products(query: ShopQuery, cursor: String?, limit: Int = 20, brandId: Long? = null): ApiResult<ShopPage<ShopProductCard>>
    suspend fun productCount(query: ShopQuery, brandId: Long? = null): ApiResult<Int>
    /** [brandId] 는 브랜드 상세 필터 시트 — 그 브랜드 상품의 값만. */
    suspend fun filters(category: Long?, sub: Long?, brandId: Long? = null): ApiResult<ShopFilterOptions>
    /** [from] = 어디서 눌렀는지(search·brand_list·category·brand·product) — 서버 이용 기록용(★ 12-06). null 이면 안 보낸다. */
    suspend fun product(id: Long, from: String? = null): ApiResult<ShopProductDetail>
    suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int = 30): ApiResult<ShopPage<ShopBrandRow>>
    suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?): ApiResult<List<ShopIndexLetter>>
    suspend fun brand(id: Long, from: String? = null): ApiResult<ShopBrandDetail>
    suspend fun scrapBrand(id: Long, on: Boolean): ApiResult<ShopScrapResult>
    suspend fun scrapProduct(id: Long, on: Boolean): ApiResult<ShopScrapResult>
}
