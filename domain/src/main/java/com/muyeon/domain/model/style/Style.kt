package com.muyeon.domain.model.style

/**
 * ★ 2026-12-05 스타일 탭 — muyeon-backend style.service.ts(cards·detail·insights).
 *   사진 위 상품 칩 좌표 x·y 는 사진 안 비율 0~1. bubbleSide 는 auto|left|right.
 *   댓글은 커뮤니티 댓글 모델(CommunityComment)을 그대로 쓴다(모양이 같다 — 화면 부품을 함께 쓰려고).
 */
data class StyleAuthor(val id: Long?, val name: String?, val image: String?)

data class StylePhoto(val url: String, val width: Int, val height: Int) {
    /** 폭/높이. 모르면 4:5. */
    val aspect: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 0.8f
}

/** 상품 칩. 새로 붙이는 칩은 [id] 가 null. */
data class StyleTag(
    val id: Long?,
    val name: String?,
    val brand: String?,
    val url: String,
    val x: Float,
    val y: Float,
    val bubbleSide: String = SIDE_AUTO,
    /** ★ 12-05 브랜드 로고(서버가 브랜드 이름으로 찾아 준다). 없으면 null. */
    val brandLogoUrl: String? = null,
    /** ★ 12-05 이번에 새로 고른 로고 업로드 주소 — 저장 때만 보낸다(brandLogo). */
    val newBrandLogo: String? = null,
    /** ★ 12-05 상품 사진(선택) 업로드 주소. */
    val productImage: String? = null,
    /** ★ 12-05 가격(선택, 원). */
    val price: Int? = null,
) {
    /** 말풍선·상품 줄 왼쪽 네모 — 상품 사진 → 브랜드 로고. */
    val thumb: String? get() = productImage ?: shownLogo

    /** 화면에 보일 로고 — 새로 고른 것이 먼저. */
    val shownLogo: String? get() = newBrandLogo ?: brandLogoUrl

    /** 말풍선이 점 오른쪽인가 — auto 면 x<0.5 → 오른쪽(iOS·웹 같은 규칙). */
    val bubbleOnRight: Boolean get() = when (bubbleSide) {
        SIDE_RIGHT -> true
        SIDE_LEFT -> false
        else -> x < 0.5f
    }

    companion object {
        const val SIDE_AUTO = "auto"
        const val SIDE_LEFT = "left"
        const val SIDE_RIGHT = "right"
    }
}

data class StyleImage(val photo: StylePhoto, val tags: List<StyleTag>)

/**
 * ★ 12-05 브랜드 고르기 목록 한 줄 — GET /style/brands. 모든 사람이 쓴 브랜드, 많이 쓰인 순.
 *   [logoMine] 은 로고를 처음 넣은 사람이 나인지(그때만 로고 바꾸기).
 */
data class StyleBrand(val brand: String, val count: Int, val logoUrl: String?, val logoMine: Boolean)

/** 목록 카드. */
data class StyleCard(
    val id: Long,
    val cover: StylePhoto?,
    val photoCount: Int,
    val tagCount: Int,
    val bodyPreview: String,
    val likeCount: Int,
    val commentCount: Int,
    val likedByMe: Boolean,
    val status: String?,
    val author: StyleAuthor,
    val createdAt: String?,
    /** ★ 12-05 보관한 글(나만 보기) — 보관함 목록에서만 true. */
    val archived: Boolean = false,
)

/** 작성자에게만 오는 숫자. */
data class StyleStats(val viewCount: Int, val clickCount: Int)

data class StylePost(
    val id: Long,
    val body: String,
    val images: List<StyleImage>,
    val likeCount: Int,
    val commentCount: Int,
    val likedByMe: Boolean,
    val scrappedByMe: Boolean,
    val isMine: Boolean,
    val status: String?,
    val author: StyleAuthor,
    val createdAt: String?,
    val stats: StyleStats?,
    /** ★ 12-05 보관한 글 — 작성자만 상세를 본다(남에게는 404). */
    val archived: Boolean = false,
) {
    val allTags: List<StyleTag> get() = images.flatMap { it.tags }
}

/** 글쓰기·고치기 본문. */
data class StyleDraft(val body: String, val images: List<StyleImage>)

data class StyleTotals(
    val postCount: Int = 0,
    val viewCount: Int = 0,
    val clickCount: Int = 0,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val scrapCount: Int = 0,
)

data class StyleDaily(val date: String, val views: Int, val clicks: Int)

data class StyleTagStat(
    val id: Long,
    val name: String?,
    val brand: String?,
    val url: String?,
    val imageIndex: Int,
    val clickCount: Int,
    val removed: Boolean,
)

data class StylePostInsights(val postId: Long, val totals: StyleTotals, val daily: List<StyleDaily>, val tags: List<StyleTagStat>)

data class StylePostStatRow(
    val id: Long,
    val cover: StylePhoto?,
    val status: String?,
    val viewCount: Int,
    val clickCount: Int,
    val likeCount: Int,
    val commentCount: Int,
    val scrapCount: Int,
    val createdAt: String?,
    val archived: Boolean = false,
)

data class StyleMyInsights(val totals: StyleTotals, val posts: List<StylePostStatRow>)

/** 정렬·범위 값(서버 쿼리 그대로). */
object StyleQuery {
    const val SORT_RECENT = "recent"
    /** ★ 12-05 칩 약속의 최신순 값(서버는 popular 가 아니면 모두 최신순으로 본다 — recent 와 같다). */
    const val SORT_LATEST = "latest"
    const val SORT_POPULAR = "popular"
    const val SCOPE_SCRAPPED = "scrapped"
    /** ★ 12-05 보관함(로그인 필요, authorId 무시). */
    const val SCOPE_ARCHIVED = "archived"
}

/**
 * ★ 12-05 쇼핑몰 주소 확인 결과 — POST /style/link-check.
 *   BROKEN 만 [붙이기]를 막는다. UNKNOWN 은 통과(서버가 판단을 못 함·네트워크 실패). [message] 는 서버 문구 그대로.
 */
enum class StyleLinkStatus { OK, BROKEN, UNKNOWN }

data class StyleLinkCheck(val status: StyleLinkStatus, val message: String?) {
    companion object {
        /** 네트워크 실패·서버 오류 — 메시지 없이 통과. */
        val PASS = StyleLinkCheck(StyleLinkStatus.UNKNOWN, null)
    }
}

/** 글쓰기 한도 — 서버 CreateStylePostDto 와 같다. */
object StyleLimits {
    const val PHOTOS_MAX = 10
    const val TAGS_PER_PHOTO = 5
    const val BODY_MAX = 2000
    const val BRAND_MAX = 60
    const val NAME_MAX = 100
    const val URL_MAX = 1000
    /** ★ 12-05 가격 한도(원) — 서버 @Max(1000000000). */
    const val PRICE_MAX = 1_000_000_000
}

/** ★ 12-05 가격 표시 "2,599,000원" 의 숫자 부분. */
fun formatStylePrice(price: Int): String = "%,d".format(java.util.Locale.KOREA, price)

// ── ★ 12-05 스타일 탭 칩 · 상대 스타일 페이지 (PLAN_STYLE_PHASE2 "12-05 결정·진행") ──

/** 칩 종류 — 서버 style_chips.kind. */
enum class StyleChipKind { LATEST, POPULAR, BRAND, KEYWORD }

/**
 * 스타일 탭 위 칩 하나 — GET /style/chips 의 items 한 줄.
 *   목록 요청: LATEST → sort=latest / POPULAR → sort=popular / BRAND → sort=latest&brand=value / KEYWORD → sort=latest&keyword=value.
 */
data class StyleChip(val key: String, val label: String, val kind: StyleChipKind, val value: String? = null) {
    val sort: String get() = if (kind == StyleChipKind.POPULAR) StyleQuery.SORT_POPULAR else StyleQuery.SORT_LATEST
    val brand: String? get() = value?.trim()?.takeIf { kind == StyleChipKind.BRAND && it.isNotEmpty() }
    /** 서버 검사(1~30자)에 맞춰 넘치면 자른다. */
    val keyword: String? get() = value?.trim()?.takeIf { kind == StyleChipKind.KEYWORD && it.isNotEmpty() }?.take(KEYWORD_MAX)

    companion object {
        const val KEY_LATEST = "latest"
        const val KEY_POPULAR = "popular"
        const val KEYWORD_MAX = 30
    }
}

/** 칩 줄 — 처음 고를 칩은 [defaultKey]. */
data class StyleChips(val items: List<StyleChip>, val defaultKey: String) {
    companion object {
        /** 칩을 못 받았을 때 — 최신·인기 두 칩(서버 처음 두 줄과 같다). */
        val FALLBACK = StyleChips(
            listOf(
                StyleChip(StyleChip.KEY_LATEST, "최신", StyleChipKind.LATEST),
                StyleChip(StyleChip.KEY_POPULAR, "인기", StyleChipKind.POPULAR),
            ),
            StyleChip.KEY_LATEST,
        )
    }
}

/**
 * 상대 스타일 페이지 머리 — GET /style/users/:id.
 *   [blockedByMe] 면 사진·이름만 오고 숫자는 0(화면은 숫자·목록 없이 [차단 해제]만).
 */
data class StyleUserPage(
    val user: StyleAuthor,
    val postCount: Int,
    val productCount: Int,
    val isMe: Boolean,
    val blockedByMe: Boolean,
)

/** 상대 스타일 페이지 [태그 상품] 한 줄 — GET /style/users/:id/products. [cover] 는 그 글 표지 사진 주소. */
data class StyleUserProduct(
    val tagId: Long,
    val postId: Long,
    val brand: String?,
    val brandLogo: String?,
    val name: String?,
    val url: String,
    val productImage: String?,
    val price: Int?,
    val cover: String?,
) {
    /** 상세 상품 줄 부품을 그대로 쓰려고 태그 모양으로 바꾼다(좌표는 쓰지 않는다). */
    fun asTag(): StyleTag = StyleTag(
        id = tagId, name = name, brand = brand, url = url, x = 0.5f, y = 0.5f,
        brandLogoUrl = brandLogo, productImage = productImage, price = price,
    )
}
