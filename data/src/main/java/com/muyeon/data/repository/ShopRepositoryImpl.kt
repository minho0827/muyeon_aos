package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.UserFacingError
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
import com.muyeon.domain.repository.ShopRepository
import com.muyeon.network.api.ShopApi
import com.squareup.moshi.Moshi

/** ★ 2026-12-06 쇼핑 저장소 — StyleRepositoryImpl 과 같은 모양(safeApiCall). */
class ShopRepositoryImpl(
    private val api: ShopApi,
    private val moshi: Moshi,
) : ShopRepository {
    override suspend fun categories(): ApiResult<List<ShopCategory>> =
        safeApiCall(moshi) { api.categories() }.map { d -> d.items.orEmpty().mapNotNull { it.toDomain() } }

    override suspend fun categoryHome(id: Long): ApiResult<ShopCategoryHome> =
        safeApiCall(moshi) { api.categoryHome(id) }.map { it.toDomain(id) }

    override suspend fun products(query: ShopQuery, cursor: String?, limit: Int, brandId: Long?): ApiResult<ShopPage<ShopProductCard>> {
        val params = queryParams(query, includeSort = true) + listOfNotNull(cursor?.let { "cursor" to it }, "limit" to limit.coerceIn(1, 40).toString())
        return safeApiCall(moshi) { if (brandId != null) api.brandProducts(brandId, params) else api.products(params) }
            .map { p -> ShopPage(p.items.orEmpty().mapNotNull { it.toDomain() }, p.nextCursor?.takeIf { it.isNotBlank() }, p.total ?: 0) }
    }

    override suspend fun productCount(query: ShopQuery, brandId: Long?): ApiResult<Int> {
        // 브랜드 고정 목록은 count 를 따로 두지 않았다 — brands=id 로 같은 결과를 받는다.
        val q = if (brandId != null) query.copy(brands = setOf(brandId)) else query
        return safeApiCall(moshi) { api.productCount(queryParams(q, includeSort = false)) }.map { it.total ?: 0 }
    }

    override suspend fun filters(category: Long?, sub: Long?, brandId: Long?): ApiResult<ShopFilterOptions> =
        safeApiCall(moshi) { api.filters(category, sub, brandId) }.map { it.toDomain() }

    override suspend fun product(id: Long, from: String?): ApiResult<ShopProductDetail> =
        safeApiCall(moshi) { api.product(id, from) }.flatMapNull { it.toDomain() }

    override suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopBrandRow>> =
        safeApiCall(moshi) { api.brands(tab.code, lang.code, q?.trim()?.takeIf { it.isNotEmpty() }, cursor, limit.coerceIn(1, 60)) }
            .map { p -> ShopPage(p.items.orEmpty().mapNotNull { it.toDomain() }, p.nextCursor?.takeIf { it.isNotBlank() }, p.total ?: 0) }

    override suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?): ApiResult<List<ShopIndexLetter>> =
        safeApiCall(moshi) { api.brandIndex(tab.code, lang.code, q?.trim()?.takeIf { it.isNotEmpty() }) }.map { it.toDomain() }

    override suspend fun brand(id: Long, from: String?): ApiResult<ShopBrandDetail> =
        safeApiCall(moshi) { api.brand(id, from) }.flatMapNull { it.toDomain() }

    override suspend fun scrapBrand(id: Long, on: Boolean): ApiResult<ShopScrapResult> =
        safeApiCall(moshi) { if (on) api.scrapBrand(id) else api.unscrapBrand(id) }.map { it.toDomain() }

    override suspend fun scrapProduct(id: Long, on: Boolean): ApiResult<ShopScrapResult> =
        safeApiCall(moshi) { if (on) api.scrapProduct(id) else api.unscrapProduct(id) }.map { it.toDomain() }

    companion object {
        /** 조건 → 쿼리 칸. 빈 값은 넣지 않는다(서버가 "조건 없음"으로 본다). 목록·개수가 같은 규칙을 쓴다. */
        fun queryParams(q: ShopQuery, includeSort: Boolean): Map<String, String> = buildMap {
            q.category?.let { put("category", it.toString()) }
            q.sub?.let { put("sub", it.toString()) }
            if (q.genders.isNotEmpty()) put("gender", q.genders.sortedBy { it.ordinal }.joinToString(",") { it.code })
            if (q.colors.isNotEmpty()) put("colors", q.colors.sorted().joinToString(","))
            if (q.brands.isNotEmpty()) put("brands", q.brands.sorted().joinToString(","))
            if (q.sizes.isNotEmpty()) put("sizes", q.sizes.sorted().joinToString(","))
            q.priceMin?.let { put("priceMin", it.toString()) }
            q.priceMax?.let { put("priceMax", it.toString()) }
            if (q.onSale) put("onSale", "1")
            if (q.inStock) put("inStock", "1")
            if (includeSort) put("sort", q.sort.name)
        }
    }
}

/** 성공이지만 모양이 틀려(id 없음) 앱 값으로 못 바꾸면 서버 오류로 본다. */
private inline fun <T, R : Any> ApiResult<T>.flatMapNull(transform: (T) -> R?): ApiResult<R> = when (this) {
    is ApiResult.Error -> this
    is ApiResult.Success -> transform(data)?.let { ApiResult.Success(it) }
        ?: ApiResult.Error(IllegalStateException("bad shape"), UserFacingError.server, kind = ErrorKind.SERVER)
}
