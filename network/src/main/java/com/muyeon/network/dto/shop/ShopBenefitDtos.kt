package com.muyeon.network.dto.shop

import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitDiscount
import com.muyeon.domain.model.shop.ShopBenefitType
import com.muyeon.domain.model.shop.ShopDiscountKind
import com.muyeon.domain.model.shop.ShopMall
import com.muyeon.domain.model.shop.ShopMallContext
import com.squareup.moshi.JsonClass

/**
 * ★ 2026-12-22 브랜드 혜택(할인 코드) — 상품·브랜드 상세의 `mall` · `benefit`, GET /shop/mall-context.
 *   ⚠️ 칸은 전부 `?` — 옛 서버는 안 보낸다. id 가 없거나 모르는 type 이면 버린다(null → 배너 없음).
 */
@JsonClass(generateAdapter = true)
data class ShopMallDto(
    val id: Long? = null,
    val host: String? = null,
    val name: String? = null,
    val couponHint: String? = null,
) {
    fun toDomain(): ShopMall? {
        val id = id ?: return null
        val host = host?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return ShopMall(id, host, name?.takeIf { it.isNotBlank() }, couponHint?.takeIf { it.isNotBlank() })
    }
}

@JsonClass(generateAdapter = true)
data class ShopBenefitDiscountDto(
    val kind: String? = null,
    val value: Int? = null,
    val minOrder: Int? = null,
    val maxDiscount: Int? = null,
) {
    fun toDomain() = ShopBenefitDiscount(
        kind = ShopDiscountKind.entries.firstOrNull { it.name == kind },
        value = value,
        minOrder = minOrder,
        maxDiscount = maxDiscount,
    )
}

@JsonClass(generateAdapter = true)
data class ShopBenefitDto(
    val id: Long? = null,
    val type: String? = null,
    val title: String? = null,
    val guide: String? = null,
    val terms: String? = null,
    val label: String? = null,
    val discount: ShopBenefitDiscountDto? = null,
    val locked: Boolean? = null,
    val code: String? = null,
    val landingUrl: String? = null,
    val memo: String? = null,
    val endsAt: String? = null,
) {
    fun toDomain(): ShopBenefit? {
        val id = id ?: return null
        val type = ShopBenefitType.entries.firstOrNull { it.name == type } ?: return null
        val locked = locked == true
        return ShopBenefit(
            id = id,
            type = type,
            title = title.orEmpty().trim(),
            guide = guide?.takeIf { it.isNotBlank() },
            terms = terms?.takeIf { it.isNotBlank() },
            label = label.orEmpty().trim(),
            discount = discount?.toDomain() ?: ShopBenefitDiscount(),
            locked = locked,
            // 잠겼으면 서버가 null 로 주지만, 혹시 와도 쓰지 않는다.
            code = code?.trim()?.takeIf { it.isNotEmpty() && !locked },
            landingUrl = ShopBrandDetailDto.webUrl(landingUrl)?.takeIf { !locked },
            memo = memo?.takeIf { it.isNotBlank() && !locked },
            endsAt = endsAt?.takeIf { it.isNotBlank() },
        )
    }
}

@JsonClass(generateAdapter = true)
data class ShopMallContextDto(
    val mall: ShopMallDto? = null,
    val checkout: Boolean? = null,
    val benefit: ShopBenefitDto? = null,
) {
    fun toDomain() = ShopMallContext(mall?.toDomain(), checkout == true, benefit?.toDomain())
}

/** POST /shop/benefits/:id/events 몸. */
@JsonClass(generateAdapter = true)
data class ShopBenefitEventBody(
    val kind: String,
    val productId: Long? = null,
    val from: String? = null,
)

/** POST /shop/benefits/:id/claim → { code }. */
@JsonClass(generateAdapter = true)
data class ShopBenefitClaimDto(val code: String? = null)
