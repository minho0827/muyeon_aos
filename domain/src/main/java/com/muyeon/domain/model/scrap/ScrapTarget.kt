package com.muyeon.domain.model.scrap

/**
 * 찜(스크랩) 대상 — 서버 ScrapTargetType 과 같은 값. [pathSegment] 는 토글 경로 `/{segment}/:id/scrap`
 *   (scraps.controller.ts 가 영역별 경로로 받는다).
 */
/**
 * ★ 2026-11-08 찜 모아보기 한 칸(웹 Likes cardOf 의 재료) — 종류마다 채워지는 칸이 다르다.
 *   [target] 은 앱이 아는 종류일 때만(모르면 null — 화면은 그래도 보여 주고 누르면 아무것도 안 한다).
 */
data class LikedItem(
    val targetType: String,
    val targetId: Long,
    val title: String,
    val image: String?,
    val region: String?,
    val genre: String?,
    val venue: String?,
    val price: Int?,
    val pricePerHour: Int?,
    val fields: List<String>,
    val genres: List<String>,
    val career: String?,
    val salary: String?,
    val category: String?,
    val status: String?,
    /** ★ 2026-11-19 탈퇴한 강사·무용수(TEACHER·DANCER 만). 흐리게 + '탈퇴' 배지, 눌러도 상세로 간다. */
    val withdrawn: Boolean = false,
    /** ★ 2026-12-07 쇼핑 관심(BRAND·SHOP_PRODUCT) — /me/scraps 요약(shop-scrap-summary.service). 브랜드: 한글명·인증. 상품: 브랜드명·할인가·할인율·품절. */
    val nameKo: String? = null,
    val verified: Boolean = false,
    val brandName: String? = null,
    val salePrice: Int? = null,
    val discountRate: Int = 0,
    val soldOut: Boolean = false,
    /** ★ 12-11 관심 상품 나가기 주소(쇼핑몰로). */
    val goUrl: String? = null,
) {
    val target: ScrapTarget? get() = ScrapTarget.entries.firstOrNull { it.serverType == targetType }
    /** 공고류(JOB·SUB·CASTING) 마감. */
    val closed: Boolean get() = targetType in setOf("JOB", "SUB", "CASTING") && status == "CLOSED"
}

enum class ScrapTarget(val serverType: String, val pathSegment: String) {
    PERFORMANCE("PERFORMANCE", "performances"),
    TEACHER("TEACHER", "teachers"),
    DANCER("DANCER", "dancers"),
    LESSON("LESSON", "lesson-products"),
    JOB("JOB", "jobs"),
    SUB("SUB", "subs"),
    CASTING("CASTING", "casting"),
    QUOTE("QUOTE", "quotes"),
    SPACE("SPACE", "spaces"),
    /** 커뮤니티 글 — 경로 `/community/posts/:id/scrap`(가운데 '/' 는 Retrofit encoded 경로로 넣는다). */
    POST("POST", "community/posts"),
    /** ★ 2026-12-05 스타일 글(관심) — 경로 `/style/posts/:id/scrap`. */
    STYLE("STYLE", "style/posts"),
    /** ★ 2026-12-07 관심 브랜드 — 경로 `/shop/brands/:id/scrap`(서버가 scrapCount 도 같이 맞춘다). */
    BRAND("BRAND", "shop/brands"),
    /** ★ 2026-12-07 관심 상품 — 경로 `/shop/products/:id/scrap`. */
    SHOP_PRODUCT("SHOP_PRODUCT", "shop/products"),
}
