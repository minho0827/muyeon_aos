package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.data.common.safeUnitCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBenefitClaim
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.model.shop.ShopMallContext
import com.muyeon.domain.repository.ShopBenefitRepository
import com.muyeon.network.api.ShopBenefitApi
import com.muyeon.network.dto.shop.ShopBenefitEventBody
import com.squareup.moshi.Moshi

/** ★ 2026-12-22 브랜드 혜택 저장소 — ShopRepositoryImpl 과 같은 모양(safeApiCall). */
class ShopBenefitRepositoryImpl(
    private val api: ShopBenefitApi,
    private val moshi: Moshi,
) : ShopBenefitRepository {
    override suspend fun mallContext(url: String): ApiResult<ShopMallContext> =
        safeApiCall(moshi) { api.mallContext(url) }.map { it.toDomain() }

    override suspend fun recordEvent(benefitId: Long, kind: ShopBenefitEventKind, productId: Long?, from: String?) {
        safeUnitCall(moshi) { api.event(benefitId, ShopBenefitEventBody(kind.name, productId, from?.takeIf { it.isNotBlank() })) }
    }

    override suspend fun claim(benefitId: Long): ShopBenefitClaim =
        when (val r = safeApiCall(moshi) { api.claim(benefitId) }) {
            is ApiResult.Success -> r.data.code?.trim()?.takeIf { it.isNotEmpty() }?.let { ShopBenefitClaim.Code(it) } ?: ShopBenefitClaim.Failed(com.muyeon.domain.common.UserFacingError.server)
            is ApiResult.Error -> if (r.statusCode == 409 || r.code == SOLD_OUT) ShopBenefitClaim.SoldOut else ShopBenefitClaim.Failed(r.message)
        }

    companion object {
        const val SOLD_OUT = "SHOP_BENEFIT_SOLD_OUT"
    }
}
