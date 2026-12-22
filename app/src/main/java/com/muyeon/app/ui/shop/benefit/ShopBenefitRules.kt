package com.muyeon.app.ui.shop.benefit

import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitType
import com.muyeon.domain.model.shop.ShopMall

/**
 * ★ 2026-12-22 혜택 배너 한 장의 모양 — 혜택 종류마다 다른 컴포넌트(ShopBenefitBanner 가 이 값으로 고른다).
 *   [guide] 가 null 이면 화면이 기본 안내("결제 화면 할인 코드 칸에 붙여넣기")를 쓴다.
 */
sealed interface ShopBenefitVariant {
    val title: String
    val label: String

    data class Code(override val title: String, override val label: String, val code: String, val guide: String?) : ShopBenefitVariant
    data class CouponLink(override val title: String, override val label: String, val url: String, val guide: String?) : ShopBenefitVariant
    data class Memo(override val title: String, override val label: String, val memo: String) : ShopBenefitVariant
    data class Auto(override val title: String, override val label: String, val guide: String?) : ShopBenefitVariant
    data class Pool(override val title: String, override val label: String, val guide: String?, val busy: Boolean) : ShopBenefitVariant
    data class Locked(override val title: String, override val label: String) : ShopBenefitVariant
}

/** 이 화면에서 받은 CODE_POOL 코드 · 받는 중. 화면 UiState 안에 그대로 둔다. */
data class ShopBenefitClaimState(val claimedCode: String? = null, val claimBusy: Boolean = false)

object ShopBenefitRules {
    /** 혜택 → 배너 모양. 혜택이 없거나 보여 줄 게 없으면 null(배너 없음). */
    fun variant(benefit: ShopBenefit?, mall: ShopMall?, claim: ShopBenefitClaimState = ShopBenefitClaimState()): ShopBenefitVariant? {
        val b = benefit ?: return null
        if (b.title.isBlank()) return null
        if (b.locked) return ShopBenefitVariant.Locked(b.title, b.label)
        val guide = b.guide ?: mall?.couponHint
        return when (b.type) {
            ShopBenefitType.CODE -> b.usableCode()?.let { ShopBenefitVariant.Code(b.title, b.label, it, guide) }
            ShopBenefitType.CODE_POOL -> b.usableCode(claim.claimedCode)?.let { ShopBenefitVariant.Code(b.title, b.label, it, guide) }
                ?: ShopBenefitVariant.Pool(b.title, b.label, guide, claim.claimBusy)
            ShopBenefitType.COUPON_URL -> b.landingUrl?.let { ShopBenefitVariant.CouponLink(b.title, b.label, it, b.guide) }
            ShopBenefitType.MEMO -> b.memo?.let { ShopBenefitVariant.Memo(b.title, b.label, it) }
            ShopBenefitType.AUTO -> ShopBenefitVariant.Auto(b.title, b.label, b.guide)
        }
    }

    /** [공식몰 열기] 때 자동 복사할 코드 — 코드가 있고(CODE · 받은 CODE_POOL) 잠기지 않았을 때만. */
    fun autoCopyCode(benefit: ShopBenefit?, claim: ShopBenefitClaimState = ShopBenefitClaimState()): String? =
        benefit?.usableCode(claim.claimedCode)
}
