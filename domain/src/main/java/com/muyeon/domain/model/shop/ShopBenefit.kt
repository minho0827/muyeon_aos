package com.muyeon.domain.model.shop

/**
 * ★ 2026-12-22 브랜드 혜택(할인 코드) — 입점 브랜드가 준 코드를 회원이 그 브랜드 자사몰(Cafe24) 결제 화면에 붙여 넣는다.
 *   서버 shop 모듈의 `mall` · `benefit` 칸. 옛 서버는 칸을 안 보내므로 전부 null 이면 예전 화면 그대로.
 */
data class ShopMall(
    val id: Long,
    val host: String,
    val name: String? = null,
    /** 결제 화면 할인 코드 칸 안내(쇼핑몰마다 다름) — 없으면 기본 안내 문구. */
    val couponHint: String? = null,
)

/** 혜택 모양 — 모르는 값은 서버에서 와도 버린다(배너 없음). */
enum class ShopBenefitType { CODE, COUPON_URL, MEMO, AUTO, CODE_POOL }

enum class ShopDiscountKind { RATE, AMOUNT, FREE_SHIP, GIFT }

data class ShopBenefitDiscount(
    /** 모르는 값이면 null. */
    val kind: ShopDiscountKind? = null,
    val value: Int? = null,
    val minOrder: Int? = null,
    val maxDiscount: Int? = null,
)

data class ShopBenefit(
    val id: Long,
    val type: ShopBenefitType,
    val title: String,
    val guide: String? = null,
    val terms: String? = null,
    /** 배지 글자(예: "7%"). */
    val label: String = "",
    val discount: ShopBenefitDiscount = ShopBenefitDiscount(),
    /** 회원 전용인데 로그인 전 — 이때 code · landingUrl · memo 는 null. */
    val locked: Boolean = false,
    val code: String? = null,
    val landingUrl: String? = null,
    val memo: String? = null,
    /** ISO 시각 그대로. */
    val endsAt: String? = null,
) {
    /**
     * 바로 복사할 수 있는 코드 — CODE 이거나 이미 받은 CODE_POOL 이고, 잠기지 않았을 때만.
     *   [claimed] = 이 화면에서 방금 받은 코드(CODE_POOL).
     */
    fun usableCode(claimed: String? = null): String? {
        if (locked) return null
        return when (type) {
            ShopBenefitType.CODE -> code
            ShopBenefitType.CODE_POOL -> claimed ?: code
            ShopBenefitType.COUPON_URL, ShopBenefitType.MEMO, ShopBenefitType.AUTO -> null
        }?.takeIf { it.isNotBlank() }
    }
}

/** GET /shop/mall-context — 앱 안 브라우저의 지금 쇼핑몰 · 결제 화면인지 · 혜택. */
data class ShopMallContext(
    val mall: ShopMall? = null,
    val checkout: Boolean = false,
    val benefit: ShopBenefit? = null,
)

/** POST /shop/benefits/:id/events 의 kind. */
enum class ShopBenefitEventKind { COPY, AUTO_COPY }

/** CODE_POOL 받기 결과 — 받음 · 다 나감 · 그 밖 실패(문구). */
sealed interface ShopBenefitClaim {
    data class Code(val code: String) : ShopBenefitClaim
    data object SoldOut : ShopBenefitClaim
    data class Failed(val message: String) : ShopBenefitClaim
}
