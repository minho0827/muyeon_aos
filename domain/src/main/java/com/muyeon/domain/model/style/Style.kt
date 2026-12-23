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
    /** ★ 12-05 3차 무용복 종류 — 실제 고른 코드(★ 12-10 대분류 또는 소분류). 없으면 null. */
    val category: String? = null,
    /** ★ 12-05 나가기 주소(서버가 이름표 붙여 쇼핑몰로 보냄)·제휴 링크인가. 옛 서버면 null·false → 원래 주소. */
    val goUrl: String? = null,
    val sponsored: Boolean = false,
    /** ★ 12-11 주소를 안 적은 태그([url] 이 빈 글자)의 브랜드 공식 주소 — 보여 주기만 하고 보내지 않는다. */
    val brandUrl: String? = null,
) {
    /** 누르면 열 주소 — StyleOutlink.openUrl. */
    val openUrl: String? get() = StyleOutlink.openUrl(goUrl, url)

    /** ★ 12-11 화면에 보일 쇼핑몰 주소 — 적은 주소, 없으면 브랜드 공식 주소. */
    val shownUrl: String get() = url.ifBlank { brandUrl.orEmpty() }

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
    /** ★ 12-06 올리기 흐름 새 칸 — 옛 서버면 null·빈 목록. */
    val title: String? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
) {
    /** ★ 12-06 사진 위 "172cm/78kg" 이름표(둘 다 없으면 null). */
    val bodyLabel: String? get() = StyleBody.label(heightCm, weightKg)
}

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
    /** ★ 12-06 제목(최대 40자)·유형 코드·스타일 코드·글에 박아 둔 키·몸무게. 옛 서버면 null·빈 목록. */
    val title: String? = null,
    val genre: String? = null,
    val styles: List<String> = emptyList(),
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    /** ★ 12-18 새 글을 올릴 때만 — 서버가 준 포인트 적립(없으면 null). 금액은 서버 값 그대로. */
    val reward: StyleReward? = null,
    /** ★ 12-23 카테고리(게시판) 코드 — null = 스타일. */
    val section: String? = null,
) {
    /** ★ 12-06 사진 왼쪽 위 "172cm/78kg"(하나만 있으면 그것만, 둘 다 없으면 null). */
    val bodyLabel: String? get() = StyleBody.label(heightCm, weightKg)

    val allTags: List<StyleTag> get() = images.flatMap { it.tags }

    /** ★ 12-05 상세 사진 아래 상품 줄 — 같은 상품은 한 칸(처음 나온 태그, [StyleProducts]). */
    val productTags: List<StyleTag> get() = StyleProducts.dedupe(allTags)

    /** ★ 12-05 3차 이 글의 무용복 종류(태그에서 모음) — 실시간·내가 올린 글을 칩에 넣을 때. */
    val categories: Set<String> get() = allTags.mapNotNull { StyleCategories.normalize(it.category) }
        .flatMapTo(LinkedHashSet()) { listOf(it, StyleCategories.major(it)) }
        .apply { section?.let { add(it) } } // ★ 12-23 게시판 칩에도 바로
    val brands: Set<String> get() = allTags.mapNotNullTo(LinkedHashSet()) { it.brand?.trim()?.takeIf { b -> b.isNotEmpty() } }

    /** ★ 12-05 3차 목록 카드 모양 — 새 글 하나를 받아 목록 맨 앞에 넣을 때. */
    fun toCard(): StyleCard = StyleCard(
        id = id,
        cover = images.firstOrNull()?.photo,
        photoCount = images.size,
        tagCount = allTags.size,
        bodyPreview = body.replace('\n', ' ').trim().take(BODY_PREVIEW_MAX),
        likeCount = likeCount,
        commentCount = commentCount,
        likedByMe = likedByMe,
        status = status,
        author = author,
        createdAt = createdAt,
        archived = archived,
        title = title,
        heightCm = heightCm,
        weightKg = weightKg,
    )

    companion object {
        /** 카드 본문 미리보기 길이(카드는 2줄만 보인다). */
        const val BODY_PREVIEW_MAX = 100
    }
}

/**
 * 글쓰기·고치기 본문.
 *   ★ 12-06 [title](최대 40, 빈 값 = 없음) · [genre](유형 코드 하나) · [styles](스타일 코드 최대 5) · [heightCm]·[weightKg](글에 박아 두는 체형).
 */
data class StyleDraft(
    val body: String,
    val images: List<StyleImage>,
    val title: String? = null,
    val genre: String? = null,
    val styles: List<String> = emptyList(),
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    /** ★ 12-10 소분류 칸(categoryCode)을 함께 보낼지 — [StyleCategoryTree.prepare] 가 정한다(예전 서버면 false). */
    val sendCategoryCode: Boolean = false,
    /** ★ 12-23 카테고리(게시판) — "" = 스타일, null = 보내지 않음(서버가 새 글은 스타일로, 고치기는 원래대로 둔다). */
    val section: String? = null,
)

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
    /** ★ 12-08 스타일 탭 정렬 줄 [추천순] — 서버가 모르면 최신순으로 본다(서버보다 앱이 먼저 나가도 안전). */
    const val SORT_RECOMMEND = "recommend"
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
    /** ★ 12-06 제목 한도(서버 STYLE_TITLE_MAX) · ★ 12-10 20 → 40. */
    const val TITLE_MAX = 40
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

/**
 * ★ 2026-12-08 스타일 탭 정렬 줄(추천순 · 인기순 · 최신순) — 기기에 하나만 기억하고 모든 칩이 같이 쓴다. 기본은 추천순.
 *   [value] 는 서버 쿼리 sort 값 그대로.
 */
enum class StyleSort(val value: String) {
    RECOMMEND(StyleQuery.SORT_RECOMMEND),
    POPULAR(StyleQuery.SORT_POPULAR),
    LATEST(StyleQuery.SORT_LATEST);

    companion object {
        val DEFAULT = RECOMMEND

        /** 저장해 둔 값 → 정렬. 없거나 모르는 값이면 [DEFAULT]. */
        fun from(value: String?): StyleSort = entries.firstOrNull { it.value == value } ?: DEFAULT
    }
}

/**
 * 칩 종류 — 서버 style_chips.kind. ★ 12-05 3차 CATEGORY(value = 무용복 종류 코드).
 *   ★ 12-09 EVENT — 글 목록 대신 이벤트 카드(GET /gift-events/list). 정렬 줄 · 실시간 새 글 없음.
 */
enum class StyleChipKind { LATEST, POPULAR, BRAND, KEYWORD, CATEGORY, EVENT }

/**
 * ★ 12-05 3차 무용복 종류 — GET /style/categories 의 items 한 줄. 코드는 서버와 고정 약속.
 *   [label] 이 비어 있으면 화면이 앱 문구(strings.xml)로 채운다(못 받았을 때의 기본 목록).
 */
data class StyleCategory(val code: String, val label: String)

object StyleCategories {
    const val TOP = "TOP"
    const val BOTTOM = "BOTTOM"
    const val DRESS = "DRESS"
    const val OUTER = "OUTER"
    const val LEOTARD = "LEOTARD"
    const val SKIRT = "SKIRT"
    const val TIGHTS = "TIGHTS"
    const val WARMER = "WARMER"
    const val SHOES = "SHOES"
    const val HAT = "HAT"
    const val BAG = "BAG"
    const val ACC = "ACC"

    /** 앱 기본 목록의 순서(★ 12-10 12개). 실제 목록은 서버가 정한다 — 이 목록으로 거르지 않는다. */
    val CODES = listOf(TOP, BOTTOM, DRESS, OUTER, LEOTARD, SKIRT, TIGHTS, WARMER, SHOES, HAT, BAG, ACC)
    private val SHAPE = Regex("^[A-Z0-9_]{2,20}$")

    /** ★ 12-10 코드 모양(대문자·숫자·밑줄 2~20자)만 본다 — 앱이 모르는 종류도 버리지 않는다. 모양이 틀리면 null. */
    fun normalize(code: String?): String? = code?.trim()?.uppercase(java.util.Locale.ROOT)?.takeIf { SHAPE.matches(it) }

    /** ★ 12-10 소분류 코드 → 대분류(첫 밑줄 앞). 대분류면 그대로. */
    fun major(code: String): String = code.substringBefore('_').ifEmpty { code }

    /** ★ 12-10 서버 두 칸(categoryCode · category) → 실제 고른 코드. 예전 서버는 categoryCode 칸이 없다. */
    fun picked(categoryCode: String?, category: String?): String? = normalize(categoryCode) ?: normalize(category)
}

/**
 * 스타일 탭 위 칩 하나 — GET /style/chips 의 items 한 줄.
 *   목록 요청: LATEST → sort=latest / POPULAR → sort=popular / BRAND → sort=latest&brand=value / KEYWORD → sort=latest&keyword=value.
 */
data class StyleChip(val key: String, val label: String, val kind: StyleChipKind, val value: String? = null) {
    val sort: String get() = if (kind == StyleChipKind.POPULAR) StyleQuery.SORT_POPULAR else StyleQuery.SORT_LATEST

    /** ★ 12-08 정렬 줄이 보이는 칩인가 — [인기] 칩은 이미 인기순이라 줄이 없다. ★ 12-09 [이벤트] 칩은 글 목록이 아니라 줄이 없다. */
    val usesSortRow: Boolean get() = kind != StyleChipKind.POPULAR && kind != StyleChipKind.EVENT

    /** ★ 12-09 글 목록 대신 이벤트 카드를 보이는 칩. */
    val isEvent: Boolean get() = kind == StyleChipKind.EVENT

    /** ★ 12-08 정렬 줄에서 고른 값으로 보낼 sort — [인기] 칩은 늘 popular, 나머지 칩은 고른 값(latest 자리를 바꾼다). */
    fun sortWith(selected: StyleSort): String = if (usesSortRow) selected.value else StyleQuery.SORT_POPULAR
    val brand: String? get() = value?.trim()?.takeIf { kind == StyleChipKind.BRAND && it.isNotEmpty() }
    /** 서버 검사(1~30자)에 맞춰 넘치면 자른다. */
    val keyword: String? get() = value?.trim()?.takeIf { kind == StyleChipKind.KEYWORD && it.isNotEmpty() }?.take(KEYWORD_MAX)
    /** ★ 12-05 3차 CATEGORY 칩 → category=코드(sort 는 latest). */
    val category: String? get() = if (kind == StyleChipKind.CATEGORY) StyleCategories.normalize(value) else null

    /**
     * ★ 12-05 3차 실시간 새 글이 이 칩에 들어가나 — 전체·인기는 모두, CATEGORY 는 categories 에, BRAND 는 brands 에(대소문자 무시).
     *   KEYWORD 는 본문을 모르니 넣지 않는다.
     */
    fun accepts(categories: Collection<String>, brands: Collection<String>): Boolean = when (kind) {
        StyleChipKind.LATEST, StyleChipKind.POPULAR -> true
        StyleChipKind.CATEGORY -> category?.let { c -> categories.mapNotNull(StyleCategories::normalize).any { it == c || StyleCategories.major(it) == c } } == true
        StyleChipKind.BRAND -> brand?.let { b -> brands.any { it.trim().equals(b, ignoreCase = true) } } == true
        StyleChipKind.KEYWORD, StyleChipKind.EVENT -> false
    }

    companion object {
        const val KEY_LATEST = "latest"
        const val KEY_POPULAR = "popular"
        const val KEYWORD_MAX = 30
        /** ★ 12-05 3차 기본 종류 칩 key 접두(서버 chipKey 와 겹치지 않게). */
        const val KEY_CATEGORY_PREFIX = "cat_"
    }
}

/**
 * 칩 줄 — 처음 고를 칩은 [defaultKey].
 * ★ 2026-12-09 [latestPostAt]·[latestEventAt] 칸 빨간 점용 최근 글·이벤트 시각(ISO, 서버 latestAt — 옛 서버면 null).
 */
data class StyleChips(
    val items: List<StyleChip>,
    val defaultKey: String,
    val latestPostAt: String? = null,
    val latestEventAt: String? = null,
) {
    companion object {
        /**
         * 칩을 못 받았을 때 — ★ 12-05 3차 서버 기본 칩과 같은 순서: 전체 · 인기 · 종류 12개(12-10).
         *   이름(label)은 비워 두고 화면이 앱 문구로 채운다(문구는 strings.xml 한 곳).
         */
        val FALLBACK = StyleChips(
            listOf(
                StyleChip(StyleChip.KEY_LATEST, "", StyleChipKind.LATEST),
                StyleChip(StyleChip.KEY_POPULAR, "", StyleChipKind.POPULAR),
            ) + StyleCategories.CODES.map { StyleChip(StyleChip.KEY_CATEGORY_PREFIX + it, "", StyleChipKind.CATEGORY, it) },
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
    /** ★ 12-05 무용복 종류 코드(없으면 null). */
    val category: String? = null,
    /** ★ 12-05 착용샷 — 그 태그가 달린 그 사진(원본 주소). 서버가 아직 안 주면 null. */
    val wearImage: String? = null,
    val wearImageWidth: Int? = null,
    val wearImageHeight: Int? = null,
    /** ★ 12-05 착용샷 위 태그 위치(0~1). null 이면 점을 그리지 않는다. */
    val x: Float? = null,
    val y: Float? = null,
    /** ★ 12-05 나가기 주소·제휴(StyleTag 와 같다). */
    val goUrl: String? = null,
    val sponsored: Boolean = false,
) {
    /** 누르면 열 주소 — StyleOutlink.openUrl. */
    val openUrl: String? get() = StyleOutlink.openUrl(goUrl, url)

    /** 미리보기 칸·길게 눌러 미리보기 사진 — 착용샷, 없으면(옛 서버) 글 표지. */
    val previewImage: String? get() = wearImage ?: cover

    /** 미리보기 사진 비율(높이/폭) — 착용샷 크기를 알 때만. */
    val previewAspect: Float? get() {
        val w = wearImageWidth ?: return null
        val h = wearImageHeight ?: return null
        return if (wearImage != null && w > 0 && h > 0) h.toFloat() / w else null
    }

    /** 태그 점 자리 — 착용샷·좌표·크기가 다 있을 때만(표지로 대신할 땐 다른 사진일 수 있어 그리지 않는다). */
    val previewDot: Pair<Float, Float>? get() {
        val px = x ?: return null
        val py = y ?: return null
        if (previewAspect == null || px !in 0f..1f || py !in 0f..1f) return null
        return px to py
    }

    /** 상세 상품 줄 부품을 그대로 쓰려고 태그 모양으로 바꾼다(좌표는 쓰지 않는다). */
    fun asTag(): StyleTag = StyleTag(
        id = tagId, name = name, brand = brand, url = url, x = 0.5f, y = 0.5f,
        brandLogoUrl = brandLogo, productImage = productImage, price = price,
    )
}

/**
 * ★ 12-05 [태그 상품] 한 쪽 — [categories] 는 첫 쪽(cursor 없음)에만 온다(종류별 개수가 있는 종류만, 고정 순서).
 *   null = 서버가 보내지 않음(옛 서버·다음 쪽) → 칩 줄은 자리만.
 */
data class StyleUserProductsPage(
    val items: List<StyleUserProduct>,
    val nextCursor: String?,
    val categories: List<StyleCategory>?,
)

// ── ★ 12-05 3차 검색 첫 화면 ──

/** 인기 검색어 한 줄 — [change] 양수 = 오름, 음수 = 내림, 0/null = 그대로. [isNew] 면 NEW. */
data class StylePopularSearch(val rank: Int, val query: String, val change: Int?, val isNew: Boolean)

/** GET /style/search/popular — [baseAt] 은 ISO 시각(없으면 null). */
data class StylePopularSearches(val baseAt: String?, val items: List<StylePopularSearch>) {
    companion object { val EMPTY = StylePopularSearches(null, emptyList()) }
}

/**
 * ★ 2026-12-08 스타일 탭 칩 목록 한 쪽 — 글 목록 + 첫 스타일 올리기 금액(첫 쪽에만, 이벤트가 진행 중일 때만. 아니면 null).
 */
data class StyleFeedPage(
    val page: com.muyeon.domain.common.CursorPage<StyleCard>,
    val firstPostReward: Long?,
)

/**
 * ★ 2026-12-18 스타일 글 올리기 포인트 — POST /style/posts 응답 reward { points, code:'style_post', waitingUntil }.
 *   [waitingUntil] 이 있으면 아직 안 들어온 적립(공개를 유지하면 그날 적립).
 */
data class StyleReward(val points: Long, val code: String?, val waitingUntil: String?) {
    companion object {
        /** 0P 이하면 없는 것으로. */
        fun of(points: Long?, code: String?, waitingUntil: String?): StyleReward? =
            points?.takeIf { it > 0 }?.let { StyleReward(it, code?.ifBlank { null }, waitingUntil?.ifBlank { null }) }
    }
}
