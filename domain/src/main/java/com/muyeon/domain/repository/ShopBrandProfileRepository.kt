package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.domain.model.shop.ShopBrandProfileSaveResult

/** ★ 2026-12-07 내 브랜드 정보(/shop/manage/brands/:id/profile, 로그인 필수). */
interface ShopBrandProfileRepository {
    suspend fun profile(brandId: Long): ApiResult<ShopBrandProfile>
    /** 전체 바꾸기(PUT) — 빈 값은 지운다. [p].name 은 보내지 않는다(읽기 전용). */
    suspend fun save(p: ShopBrandProfile): ShopBrandProfileSaveResult
}
