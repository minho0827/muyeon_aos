package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBenefitClaim
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.model.shop.ShopMallContext

/** ★ 2026-12-22 브랜드 혜택(할인 코드) — 서버 shop 모듈(/api/shop/mall-context · /api/shop/benefits/…). */
interface ShopBenefitRepository {
    /** 앱 안 브라우저 지금 주소의 쇼핑몰 · 혜택. */
    suspend fun mallContext(url: String): ApiResult<ShopMallContext>

    /** 복사 기록 — 실패해도 화면은 모른다(보내고 잊기). */
    suspend fun recordEvent(benefitId: Long, kind: ShopBenefitEventKind, productId: Long? = null, from: String? = null)

    /** CODE_POOL 코드 받기(로그인 필수). 409 SHOP_BENEFIT_SOLD_OUT → [ShopBenefitClaim.SoldOut]. */
    suspend fun claim(benefitId: Long): ShopBenefitClaim
}
