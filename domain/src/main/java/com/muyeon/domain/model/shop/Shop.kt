package com.muyeon.domain.model.shop

/**
 * ★ 2026-12-06 쇼핑 카테고리 · 브랜드 — 서버 shop 모듈(SHOP_CONTRACT.md)의 앱 모양.
 *   사진 주소는 업로드 프록시 경로 그대로 둔다(화면의 RemoteImage 가 전체 주소로 바꾼다).
 */
data class ShopBrandRef(
    val id: Long,
    val name: String,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val verified: Boolean = false,
)

/** 상품 카드(목록·인기 상품). */
data class ShopProductCard(
    val id: Long,
    val name: String,
    val thumbnailUrl: String?,
    val brand: ShopBrandRef,
    val price: Int,
    val salePrice: Int? = null,
    val discountRate: Int = 0,
    val soldOut: Boolean = false,
    val scrapCount: Int = 0,
    val scrapped: Boolean = false,
    /** ★ 12-11 카드를 누르면 바로 열 나가기 주소. 없으면(옛 서버) 상품 상세를 연다. */
    val goUrl: String? = null,
) {
    fun outboundUrl(from: String?): String? = goUrl?.let { shopGoUrl(it, from) }
}

/** 나가기 주소 + ?ch=aos&from=…. 웹 shopOutboundUrl·iOS shopGoUrl 과 같은 규칙. */
fun shopGoUrl(go: String, from: String?): String = buildString {
    append(go).append(if (go.contains('?')) '&' else '?').append("ch=aos")
    if (!from.isNullOrBlank()) append("&from=").append(java.net.URLEncoder.encode(from, "UTF-8"))
}

/** 브랜드 줄(브랜드 탭·추천 브랜드·필터 브랜드 목록). */
data class ShopBrandRow(
    val id: Long,
    val name: String,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val verified: Boolean = false,
    val scrapCount: Int = 0,
    val scrapped: Boolean = false,
    val productCount: Int = 0,
)

data class ShopCategory(val id: Long, val name: String, val imageUrl: String? = null, val children: List<ShopCategory> = emptyList())

/** 1단 카테고리 홈 — 2단 썸네일 · 추천 브랜드 · 인기 상품. */
data class ShopCategoryHome(
    val category: ShopCategory,
    val children: List<ShopCategory>,
    val brands: List<ShopBrandRow>,
    val popular: List<ShopProductCard>,
)

data class ShopSize(val label: String, val soldOut: Boolean = false)

data class ShopCategoryPath(val id: Long, val name: String, val parent: ShopCategoryPath? = null)

data class ShopProductDetail(
    val card: ShopProductCard,
    val images: List<String>,
    val colors: List<String>,
    val sizes: List<ShopSize>,
    val gender: List<String>,
    val url: String?,
    val category: ShopCategoryPath?,
    /** ★ 12-06 서버 나가기 주소(/shop/go/:id) — 있으면 url 대신 ?ch=aos&from= 을 붙여 연다(서버가 기록·이름표 후 쇼핑몰로). */
    val goUrl: String? = null,
    /** ★ 2026-12-22 이 상품 쇼핑몰 · 브랜드 혜택(할인 코드). 옛 서버면 null(배너 없음). */
    val mall: ShopMall? = null,
    val benefit: ShopBenefit? = null,
) {
    /** 쇼핑몰 열 주소 — goUrl 이 있으면 ?ch=aos&from=…, 없으면(옛 서버) url 그대로. 웹 shopOutboundUrl·iOS outboundUrl 과 같은 규칙. */
    fun outboundUrl(from: String?): String? {
        if (url == null) return null
        return goUrl?.let { shopGoUrl(it, from) } ?: url
    }
}

data class ShopPriceRange(val min: Int, val max: Int)

/** 그 범위에 실제로 있는 값만 — 필터 시트 탭 내용. */
data class ShopFilterOptions(
    val sizes: List<String> = emptyList(),
    val brands: List<ShopBrandRow> = emptyList(),
    val price: ShopPriceRange? = null,
    val colors: List<String> = emptyList(),
)

data class ShopBrandTabRef(val id: Long, val name: String)

data class ShopBrandDetail(
    val row: ShopBrandRow,
    val story: String? = null,
    val bannerUrl: String? = null,
    val styleCount: Int = 0,
    val tabs: List<ShopBrandTabRef> = emptyList(),
    /** ★ 12-07 브랜드 자사몰 주소(http/https만) · 인스타그램 아이디(@ 없이). 없으면 버튼을 숨긴다. */
    val shopUrl: String? = null,
    val instagram: String? = null,
    /** ★ 2026-12-22 브랜드 자사몰 · 혜택(할인 코드). 옛 서버면 null(배너 없음). */
    val mall: ShopMall? = null,
    val benefit: ShopBenefit? = null,
) {
    /** 인스타그램 프로필 주소 — 앱이 깔려 있으면 인스타그램 앱으로 열린다. */
    val instagramUrl: String? get() = instagram?.let { "https://www.instagram.com/$it/" }
}

data class ShopIndexLetter(val letter: String, val offset: Int)

data class ShopScrapResult(val scrapped: Boolean, val scrapCount: Int)

/** 서버 목록 한 장 — `{ items, nextCursor, total }`. */
data class ShopPage<T>(val items: List<T>, val nextCursor: String?, val total: Int)

enum class ShopSort { RECOMMEND, POPULAR, NEWEST, PRICE_ASC, PRICE_DESC, DISCOUNT }

enum class ShopGender(val code: String) { F("F"), M("M"), K("K") }

enum class ShopBrandTabKind(val code: String) { ALL("all"), SAVED("saved"), PARTNER("partner") }

enum class ShopBrandLang(val code: String) { EN("en"), KO("ko") }

/**
 * 상품 목록 조건 — 목록·개수·필터 범위가 같은 값을 쓴다. 빈 집합은 "조건 없음".
 *   [brandFixed] 는 브랜드 상세(브랜드 고정 목록)에서만.
 */
data class ShopQuery(
    val category: Long? = null,
    val sub: Long? = null,
    val genders: Set<ShopGender> = emptySet(),
    val colors: Set<String> = emptySet(),
    val brands: Set<Long> = emptySet(),
    val sizes: Set<String> = emptySet(),
    val priceMin: Int? = null,
    val priceMax: Int? = null,
    val onSale: Boolean = false,
    val inStock: Boolean = false,
    val sort: ShopSort = ShopSort.RECOMMEND,
) {
    /** 필터 시트가 다루는 값(성별·색상·브랜드·사이즈·가격대)만 비운다 — 범위·정렬·체크 줄은 남긴다. */
    fun clearedSheetFilters(): ShopQuery = copy(genders = emptySet(), colors = emptySet(), brands = emptySet(), sizes = emptySet(), priceMin = null, priceMax = null)

    val hasSheetFilters: Boolean
        get() = genders.isNotEmpty() || colors.isNotEmpty() || brands.isNotEmpty() || sizes.isNotEmpty() || priceMin != null || priceMax != null
}
