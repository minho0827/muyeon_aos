package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopPage

/** ★ 2026-12-06 내 브랜드 상품 관리(/shop/manage, 로그인 필수). */
interface ShopManageRepository {
    /** 내가 VERIFIED 인 브랜드 — 비면 진입 메뉴를 숨긴다. */
    suspend fun brands(): ApiResult<List<ShopManageBrand>>
    /** 최근 수정 순. [brandId] 를 빼면 내 브랜드 전부. cursor 는 서버 글자 그대로. */
    suspend fun products(brandId: Long?, status: ShopManageStatus?, q: String?, cursor: String?, limit: Int = 20): ApiResult<ShopPage<ShopManageRow>>
    suspend fun product(id: Long): ApiResult<ShopManageProduct>
    /** [p].id 가 null 이면 POST(등록), 아니면 PUT(전체 바꾸기). */
    suspend fun save(p: ShopManageProduct): ShopManageSaveResult
    suspend fun setStatus(id: Long, status: ShopManageStatus): ApiResult<Unit>
}
