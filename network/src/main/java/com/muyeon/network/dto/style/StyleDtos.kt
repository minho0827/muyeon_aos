package com.muyeon.network.dto.style

import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleBody
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleComposeOption
import com.muyeon.domain.model.style.StyleComposeOptions
import com.muyeon.domain.model.style.StyleCategories
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleCategoryGroup
import com.muyeon.domain.model.style.StyleCategoryTree
import com.muyeon.domain.model.style.StylePopularSearch
import com.muyeon.domain.model.style.StylePopularSearches
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.model.style.StyleUserPage
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.model.style.StyleUserProductsPage
import com.muyeon.domain.model.style.StyleDaily
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StyleMyInsights
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StylePostInsights
import com.muyeon.domain.model.style.StylePostStatRow
import com.muyeon.domain.model.style.StyleStats
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StyleLinkStatus
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.model.style.StyleTagStat
import com.muyeon.domain.model.style.StyleTotals
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * ★ 2026-12-05 스타일 — style.service.ts(cards·detail·commentsPage·postInsights·myInsights). ⚠️ 서버 null 칸은 전부 `?`.
 */
@JsonClass(generateAdapter = true)
data class StyleAuthorDto(val id: Long? = null, val name: String? = null, val image: String? = null, val memberTypes: List<String>? = null) {
    fun toDomain() = StyleAuthor(id, name?.takeIf { it.isNotBlank() }, image?.takeIf { it.isNotBlank() })
}

@JsonClass(generateAdapter = true)
data class StylePhotoDto(val url: String? = null, val width: Int? = null, val height: Int? = null) {
    fun toDomain(): StylePhoto? = url?.takeIf { it.isNotBlank() }?.let { StylePhoto(it, width ?: 0, height ?: 0) }
}

/** ★ 12-11 앱이 쓸 쇼핑몰 주소 — 안 적은 태그([auto])는 빈 글자(누르면 goUrl = 브랜드 공식 주소), 옛 서버의 빈 주소는 null(버림). */
private fun styleShopUrl(url: String?, auto: Boolean?): String? =
    if (auto == true) "" else url?.trim()?.takeIf { it.isNotEmpty() }

@JsonClass(generateAdapter = true)
data class StyleTagDto(
    val id: Long? = null,
    val name: String? = null,
    val brand: String? = null,
    val url: String? = null,
    val x: Double? = null,
    val y: Double? = null,
    val bubbleSide: String? = null,
    val brandLogoUrl: String? = null, // ★ 12-05 브랜드 로고
    val productImage: String? = null, // ★ 12-05 상품 사진·가격
    val price: Long? = null,
    val category: String? = null, // ★ 12-05 3차 무용복 종류(★ 12-10 대분류)
    val categoryCode: String? = null, // ★ 12-10 실제 고른 코드(대분류·소분류). 예전 서버는 칸이 없다
    val brandUrl: String? = null, // ★ 12-11 안 적은 태그의 브랜드 공식 주소
    val urlAuto: Boolean? = null, // ★ 12-11 쇼핑몰 주소를 안 적은 태그(url 은 옛 앱용 값이라 쓰지 않는다)
    val goUrl: String? = null, // ★ 12-05 나가기 주소·제휴
    val sponsored: Boolean? = null,
) {
    fun toDomain(): StyleTag? {
        val u = styleShopUrl(url, urlAuto) ?: return null
        return StyleTag(
            id = id,
            name = name?.takeIf { it.isNotBlank() },
            brand = brand?.takeIf { it.isNotBlank() },
            url = u,
            x = (x ?: 0.5).toFloat().coerceIn(0f, 1f),
            y = (y ?: 0.5).toFloat().coerceIn(0f, 1f),
            bubbleSide = bubbleSide ?: StyleTag.SIDE_AUTO,
            brandLogoUrl = brandLogoUrl?.takeIf { it.isNotBlank() },
            productImage = productImage?.takeIf { it.isNotBlank() },
            price = price?.takeIf { it >= 0 }?.coerceAtMost(StyleLimits.PRICE_MAX.toLong())?.toInt(),
            category = StyleCategories.picked(categoryCode, category),
            goUrl = goUrl?.takeIf { it.isNotBlank() },
            sponsored = sponsored == true,
            brandUrl = brandUrl?.takeIf { it.isNotBlank() },
        )
    }
}

/** ★ 12-05 GET /style/brands */
@JsonClass(generateAdapter = true)
data class StyleBrandDto(val brand: String? = null, val count: Int? = null, val logoUrl: String? = null, val logoMine: Boolean? = null)

@JsonClass(generateAdapter = true)
data class StyleBrandsDto(val items: List<StyleBrandDto>? = null) {
    fun toDomain(): List<com.muyeon.domain.model.style.StyleBrand> = items.orEmpty().mapNotNull { b ->
        b.brand?.trim()?.takeIf { it.isNotEmpty() }?.let {
            com.muyeon.domain.model.style.StyleBrand(it, b.count ?: 0, b.logoUrl?.takeIf { u -> u.isNotBlank() }, b.logoMine == true)
        }
    }
}

@JsonClass(generateAdapter = true)
data class StyleImageDto(val url: String? = null, val width: Int? = null, val height: Int? = null, val tags: List<StyleTagDto>? = null) {
    fun toDomain(): StyleImage? {
        val p = StylePhotoDto(url, width, height).toDomain() ?: return null
        return StyleImage(p, tags.orEmpty().mapNotNull { it.toDomain() })
    }
}

@JsonClass(generateAdapter = true)
data class StyleCardDto(
    val id: Long? = null,
    val cover: StylePhotoDto? = null,
    val photoCount: Int? = null,
    val tagCount: Int? = null,
    val bodyPreview: String? = null,
    val likeCount: Int? = null,
    val commentCount: Int? = null,
    val likedByMe: Boolean? = null,
    val status: String? = null,
    val author: StyleAuthorDto? = null,
    val createdAt: String? = null,
    val archived: Boolean? = null, // ★ 12-05 보관(없으면 false)
    val title: String? = null, // ★ 12-06 올리기 흐름 새 칸(옛 서버면 없음)
    val heightCm: Int? = null,
    val weightKg: Int? = null,
) {
    fun toDomain(): StyleCard? {
        val pid = id ?: return null
        return StyleCard(
            id = pid,
            cover = cover?.toDomain(),
            photoCount = photoCount ?: 0,
            tagCount = tagCount ?: 0,
            bodyPreview = bodyPreview.orEmpty(),
            likeCount = likeCount ?: 0,
            commentCount = commentCount ?: 0,
            likedByMe = likedByMe == true,
            status = status,
            author = author?.toDomain() ?: StyleAuthor(null, null, null),
            createdAt = createdAt,
            archived = archived == true,
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            heightCm = heightCm?.takeIf { it in StyleBody.HEIGHT_RANGE },
            weightKg = weightKg?.takeIf { it in StyleBody.WEIGHT_RANGE },
        )
    }
}

@JsonClass(generateAdapter = true)
data class StyleStatsDto(val viewCount: Int? = null, val clickCount: Int? = null)

/** ★ 12-18 POST /style/posts 의 reward { points, code, waitingUntil }. */
@JsonClass(generateAdapter = true)
data class StyleRewardDto(val points: Long? = null, val code: String? = null, val waitingUntil: String? = null)

@JsonClass(generateAdapter = true)
data class StylePostDto(
    val id: Long? = null,
    val body: String? = null,
    val images: List<StyleImageDto>? = null,
    val likeCount: Int? = null,
    val commentCount: Int? = null,
    val likedByMe: Boolean? = null,
    val scrappedByMe: Boolean? = null,
    val isMine: Boolean? = null,
    val status: String? = null,
    val author: StyleAuthorDto? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val stats: StyleStatsDto? = null,
    val archived: Boolean? = null, // ★ 12-05 보관(없으면 false)
    // ★ 12-06 올리기 흐름 새 칸 — 옛 서버면 없음(null·빈 목록)
    val title: String? = null,
    val genre: String? = null,
    val styles: List<String>? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val reward: StyleRewardDto? = null, // ★ 12-18 새 글 포인트(없으면 null)
    val section: String? = null, // ★ 12-23 카테고리(없으면 스타일)
) {
    fun toDomain(): StylePost? {
        val pid = id ?: return null
        return StylePost(
            id = pid,
            body = body.orEmpty(),
            images = images.orEmpty().mapNotNull { it.toDomain() },
            likeCount = likeCount ?: 0,
            commentCount = commentCount ?: 0,
            likedByMe = likedByMe == true,
            scrappedByMe = scrappedByMe == true,
            isMine = isMine == true,
            status = status,
            author = author?.toDomain() ?: StyleAuthor(null, null, null),
            createdAt = createdAt,
            stats = stats?.let { StyleStats(it.viewCount ?: 0, it.clickCount ?: 0) },
            archived = archived == true,
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            genre = StyleComposeOptions.normalizeGenre(genre),
            styles = StyleComposeOptions.normalizeStyles(styles),
            heightCm = heightCm?.takeIf { it in StyleBody.HEIGHT_RANGE },
            weightKg = weightKg?.takeIf { it in StyleBody.WEIGHT_RANGE },
            reward = reward?.let { com.muyeon.domain.model.style.StyleReward.of(it.points, it.code, it.waitingUntil) },
            section = com.muyeon.domain.model.style.StyleCategories.normalize(section),
        )
    }
}

/** 댓글 — 커뮤니티 댓글 모델로 바꿔 화면 부품을 함께 쓴다. 지운·숨긴 댓글은 author 가 null. */
@JsonClass(generateAdapter = true)
data class StyleCommentDto(
    val id: Long? = null,
    val parentId: Long? = null,
    val author: StyleAuthorDto? = null,
    val body: String? = null,
    val likeCount: Int? = null,
    val likedByMe: Boolean? = null,
    val isMine: Boolean? = null,
    val deleted: Boolean? = null,
    val createdAt: String? = null,
    val replyCount: Int? = null,
    /** ★ 12-05 태그된 사람(없으면 [] · 옛 서버는 칸 없음). */
    val mentions: List<StyleMentionDto>? = null,
) {
    fun toDomain(): CommunityComment? {
        val cid = id ?: return null
        return CommunityComment(
            id = cid,
            parentId = parentId,
            author = CommunityAuthor(author?.id, author?.name?.takeIf { it.isNotBlank() }, author?.image?.takeIf { it.isNotBlank() }, false),
            body = body.orEmpty(),
            likeCount = likeCount ?: 0,
            likedByMe = likedByMe == true,
            deleted = deleted == true,
            createdAt = createdAt,
            replyCount = replyCount ?: 0,
            isAnonymous = false,
            isMine = isMine == true,
            mentions = mentions.orEmpty().mapNotNull { it.toDomain() },
        )
    }
}

/** ★ 12-05 댓글 태그 한 사람 — 보낼 때·받을 때 같은 모양 { id, name }. */
@JsonClass(generateAdapter = true)
data class StyleMentionDto(val id: Long? = null, val name: String? = null) {
    fun toDomain(): CommentMention? {
        val i = id?.takeIf { it > 0 } ?: return null
        val n = name?.takeIf { it.isNotBlank() } ?: return null
        return CommentMention(i, n)
    }

    companion object {
        fun of(m: List<CommentMention>): List<StyleMentionDto>? = m.takeIf { it.isNotEmpty() }?.map { StyleMentionDto(it.id, it.name) }
    }
}

/** ★ 12-05 태그 사람 찾기 GET /style/mention-search → { items: [{ id, name, image }] }. */
@JsonClass(generateAdapter = true)
data class StyleMentionSearchDto(val items: List<StyleMentionUserDto>? = null) {
    fun toDomain(): List<CommunityAuthor> = items.orEmpty().mapNotNull { u ->
        val i = u.id?.takeIf { it > 0 } ?: return@mapNotNull null
        val n = u.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        CommunityAuthor(i, n, u.image?.takeIf { it.isNotBlank() }, false)
    }
}

@JsonClass(generateAdapter = true)
data class StyleMentionUserDto(val id: Long? = null, val name: String? = null, val image: String? = null)

// ── ★ 12-05 보관·쇼핑몰 주소 확인 ──

@JsonClass(generateAdapter = true)
data class StyleArchiveResultDto(val ok: Boolean? = null, val archived: Boolean? = null)

@JsonClass(generateAdapter = true)
data class StyleLinkCheckBody(val url: String)

/** title·image·httpStatus·finalUrl 도 오지만 지금은 쓰지 않는다. 모르는 status 는 unknown(통과). */
@JsonClass(generateAdapter = true)
data class StyleLinkCheckDto(val status: String? = null, val message: String? = null) {
    fun toDomain() = StyleLinkCheck(
        status = when (status?.lowercase()) {
            "ok" -> StyleLinkStatus.OK
            "broken" -> StyleLinkStatus.BROKEN
            else -> StyleLinkStatus.UNKNOWN
        },
        message = message?.trim()?.takeIf { it.isNotEmpty() },
    )
}

// ── 보내는 본문 ──

@JsonClass(generateAdapter = true)
data class StyleTagBody(
    val id: Long? = null,
    val name: String? = null,
    val brand: String? = null,
    val url: String,
    val x: Double,
    val y: Double,
    val bubbleSide: String? = null,
    val brandLogo: String? = null, // ★ 12-05 새로 고른 브랜드 로고(선택)
    val productImage: String? = null, // ★ 12-05 상품 사진·가격(선택)
    val price: Int? = null,
    /** ★ 12-05 3차 무용복 종류 코드(없으면 보내지 않음 = 서버 null). */
    val category: String? = null,
    /** ★ 12-10 실제 고른 코드 — [twoLevel] 일 때만 보낸다([StyleTagBodyAdapterFactory]). */
    val categoryCode: String? = null,
    /** 소분류를 아는 서버인가 — true 면 종류 두 칸을 null 까지 또렷이 보낸다(해제 = null). */
    @Json(ignore = true) val twoLevel: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class StyleImageBody(val url: String, val width: Int, val height: Int, val tags: List<StyleTagBody>)

/**
 * ★ 12-06 [title]·[genre]·[styles] 는 늘 보낸다(빈 글자 = 서버가 null 로, [] = 비우기 — 고치기에서 지운 값도 지워진다).
 *   [heightCm]·[weightKg] 는 값이 있을 때만(Moshi 는 null 칸을 빼고 보낸다). 옛 서버는 모르는 칸을 조용히 버린다.
 */
@JsonClass(generateAdapter = true)
data class StylePostBody(
    val body: String?,
    val images: List<StyleImageBody>,
    val title: String? = null,
    val genre: String? = null,
    val styles: List<String>? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    /** ★ 12-23 "" = 스타일(서버가 비운다). null 이면 칸째 빠진다. */
    val section: String? = null,
) {
    companion object {
        /** 좌표는 소수 넷째 자리까지(iOS·웹 같음). */
        fun round4(v: Float): Double = Math.round(v.coerceIn(0f, 1f).toDouble() * 10000.0) / 10000.0

        fun of(d: StyleDraft) = StylePostBody(
            body = d.body,
            title = com.muyeon.domain.model.style.cleanStyleTitle(d.title).orEmpty(),
            genre = StyleComposeOptions.normalizeGenre(d.genre).orEmpty(),
            styles = StyleComposeOptions.normalizeStyles(d.styles),
            heightCm = d.heightCm?.takeIf { it in StyleBody.HEIGHT_RANGE },
            weightKg = d.weightKg?.takeIf { it in StyleBody.WEIGHT_RANGE },
            section = d.section,
            images = d.images.map { img ->
                StyleImageBody(
                    url = img.photo.url,
                    width = img.photo.width.coerceAtLeast(1),
                    height = img.photo.height.coerceAtLeast(1),
                    tags = img.tags.map { t ->
                        StyleTagBody(
                            id = t.id,
                            name = t.name?.trim()?.takeIf { it.isNotEmpty() },
                            brand = t.brand?.trim()?.takeIf { it.isNotEmpty() },
                            url = t.url.trim(),
                            x = round4(t.x),
                            y = round4(t.y),
                            bubbleSide = t.bubbleSide,
                            brandLogo = t.newBrandLogo?.takeIf { t.brand?.isNotBlank() == true },
                            productImage = t.productImage,
                            price = t.price,
                            category = StyleCategories.normalize(t.category)?.let(StyleCategories::major),
                            categoryCode = StyleCategories.normalize(t.category)?.takeIf { d.sendCategoryCode },
                            twoLevel = d.sendCategoryCode,
                        )
                    },
                )
            },
        )
    }
}

@JsonClass(generateAdapter = true)
data class StyleCommentBody(val body: String, val parentId: Long? = null, val mentions: List<StyleMentionDto>? = null)

/** ★ 12-05 수정 — mentions 를 보내면 서버가 그 목록으로 바꾼다(앱은 늘 보낸다, [] = 태그 비우기). */
@JsonClass(generateAdapter = true)
data class StyleCommentEditBody(val body: String, val mentions: List<StyleMentionDto>? = null)

// ── 통계 ──

@JsonClass(generateAdapter = true)
data class StyleTotalsDto(
    val postCount: Int? = null,
    val viewCount: Int? = null,
    val clickCount: Int? = null,
    val likeCount: Int? = null,
    val commentCount: Int? = null,
    val scrapCount: Int? = null,
) {
    fun toDomain() = StyleTotals(postCount ?: 0, viewCount ?: 0, clickCount ?: 0, likeCount ?: 0, commentCount ?: 0, scrapCount ?: 0)
}

@JsonClass(generateAdapter = true)
data class StyleDailyDto(val date: String? = null, val views: Int? = null, val clicks: Int? = null)

@JsonClass(generateAdapter = true)
data class StyleTagStatDto(
    val id: Long? = null,
    val name: String? = null,
    val brand: String? = null,
    val url: String? = null,
    val imageIndex: Int? = null,
    val clickCount: Int? = null,
    val removed: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class StylePostInsightsDto(
    val postId: Long? = null,
    val totals: StyleTotalsDto? = null,
    val daily: List<StyleDailyDto>? = null,
    val tags: List<StyleTagStatDto>? = null,
) {
    fun toDomain(fallbackId: Long) = StylePostInsights(
        postId = postId ?: fallbackId,
        totals = totals?.toDomain() ?: StyleTotals(),
        daily = daily.orEmpty().mapNotNull { d -> d.date?.let { StyleDaily(it, d.views ?: 0, d.clicks ?: 0) } },
        tags = tags.orEmpty().mapNotNull { t ->
            t.id?.let { StyleTagStat(it, t.name, t.brand, t.url, t.imageIndex ?: 0, t.clickCount ?: 0, t.removed == true) }
        },
    )
}

@JsonClass(generateAdapter = true)
data class StylePostStatRowDto(
    val id: Long? = null,
    val cover: StylePhotoDto? = null,
    val status: String? = null,
    val viewCount: Int? = null,
    val clickCount: Int? = null,
    val likeCount: Int? = null,
    val commentCount: Int? = null,
    val scrapCount: Int? = null,
    val createdAt: String? = null,
    val archived: Boolean? = null, // ★ 12-05
)

@JsonClass(generateAdapter = true)
data class StyleMyInsightsDto(val totals: StyleTotalsDto? = null, val posts: List<StylePostStatRowDto>? = null) {
    fun toDomain() = StyleMyInsights(
        totals = totals?.toDomain() ?: StyleTotals(),
        posts = posts.orEmpty().mapNotNull { p ->
            p.id?.let {
                StylePostStatRow(it, p.cover?.toDomain(), p.status, p.viewCount ?: 0, p.clickCount ?: 0, p.likeCount ?: 0,
                    p.commentCount ?: 0, p.scrapCount ?: 0, p.createdAt, p.archived == true)
            }
        },
    )
}

// ── ★ 12-05 칩 · 상대 스타일 페이지 (PLAN_STYLE_PHASE2 "12-05 결정·진행") ──

@JsonClass(generateAdapter = true)
data class StyleChipDto(val chipKey: String? = null, val label: String? = null, val kind: String? = null, val value: String? = null) {
    /** 모르는 종류·key·이름이 없는 칩은 버린다(앱이 요청을 만들 수 없다). BRAND·KEYWORD 인데 값이 없어도 버린다. */
    fun toDomain(): StyleChip? {
        val key = chipKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val name = label?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val k = runCatching { StyleChipKind.valueOf(kind?.trim()?.uppercase().orEmpty()) }.getOrNull() ?: return null
        val v = value?.trim()?.takeIf { it.isNotEmpty() }
        if ((k == StyleChipKind.BRAND || k == StyleChipKind.KEYWORD) && v == null) return null
        // ★ 12-10 CATEGORY 는 코드 모양만 본다(앱이 모르는 종류도 그대로 보여 준다).
        if (k == StyleChipKind.CATEGORY) return StyleCategories.normalize(v)?.let { StyleChip(key, name, k, it) }
        return StyleChip(key, name, k, v)
    }
}

@JsonClass(generateAdapter = true)
data class StyleChipsDto(val items: List<StyleChipDto>? = null, val defaultKey: String? = null, val latestAt: StyleChipsLatestDto? = null) {
    fun toDomain() = StyleChips(
        items.orEmpty().mapNotNull { it.toDomain() }, defaultKey?.trim().orEmpty(),
        latestPostAt = latestAt?.posts?.takeIf { it.isNotBlank() }, latestEventAt = latestAt?.events?.takeIf { it.isNotBlank() },
    )
}

/** ★ 2026-12-09 GET /style/chips latestAt — 칸 빨간 점용 최근 글·이벤트 시각. */
@JsonClass(generateAdapter = true)
data class StyleChipsLatestDto(val posts: String? = null, val events: String? = null)

@JsonClass(generateAdapter = true)
data class StyleUserBriefDto(val id: Long? = null, val name: String? = null, val profileImage: String? = null)

@JsonClass(generateAdapter = true)
data class StyleUserPageDto(
    val user: StyleUserBriefDto? = null,
    val postCount: Int? = null,
    val productCount: Int? = null,
    val isMe: Boolean? = null,
    val blockedByMe: Boolean? = null,
) {
    /** [fallbackId] = 주소의 id(user.id 가 비어 와도 화면이 그 사람으로 남게). */
    fun toDomain(fallbackId: Long) = StyleUserPage(
        user = StyleAuthor(user?.id ?: fallbackId, user?.name?.takeIf { it.isNotBlank() }, user?.profileImage?.takeIf { it.isNotBlank() }),
        postCount = (postCount ?: 0).coerceAtLeast(0),
        productCount = (productCount ?: 0).coerceAtLeast(0),
        isMe = isMe == true,
        blockedByMe = blockedByMe == true,
    )
}

@JsonClass(generateAdapter = true)
data class StyleUserProductDto(
    val tagId: Long? = null,
    val postId: Long? = null,
    val brand: String? = null,
    val brandLogo: String? = null,
    val name: String? = null,
    val url: String? = null,
    val productImage: String? = null,
    val price: Long? = null,
    val cover: String? = null,
    // ★ 12-05 종류 · 착용샷 미리보기
    val category: String? = null,
    val categoryCode: String? = null, // ★ 12-10
    val wearImage: String? = null,
    val wearImageWidth: Int? = null,
    val wearImageHeight: Int? = null,
    val x: Double? = null,
    val y: Double? = null,
    val urlAuto: Boolean? = null, // ★ 12-11 쇼핑몰 주소를 안 적은 태그(url 은 옛 앱용 값이라 쓰지 않는다)
    val goUrl: String? = null, // ★ 12-05 나가기 주소·제휴
    val sponsored: Boolean? = null,
) {
    /** 태그 id·글 id·주소가 없으면 버린다(누를 곳이 없다). */
    fun toDomain(): StyleUserProduct? {
        val tid = tagId ?: return null
        val pid = postId ?: return null
        val u = styleShopUrl(url, urlAuto) ?: return null
        return StyleUserProduct(
            tagId = tid,
            postId = pid,
            brand = brand?.takeIf { it.isNotBlank() },
            brandLogo = brandLogo?.takeIf { it.isNotBlank() },
            name = name?.takeIf { it.isNotBlank() },
            url = u,
            productImage = productImage?.takeIf { it.isNotBlank() },
            price = price?.takeIf { it >= 0 }?.coerceAtMost(StyleLimits.PRICE_MAX.toLong())?.toInt(),
            cover = cover?.takeIf { it.isNotBlank() },
            category = StyleCategories.picked(categoryCode, category),
            wearImage = wearImage?.takeIf { it.isNotBlank() },
            wearImageWidth = wearImageWidth?.takeIf { it > 0 },
            wearImageHeight = wearImageHeight?.takeIf { it > 0 },
            x = x?.toFloat()?.takeIf { it in 0f..1f },
            y = y?.toFloat()?.takeIf { it in 0f..1f },
            goUrl = goUrl?.takeIf { it.isNotBlank() },
            sponsored = sponsored == true,
        )
    }
}

/** ★ 12-05 [태그 상품] 종류 한 줄(개수는 화면에 쓰지 않는다). */
@JsonClass(generateAdapter = true)
data class StyleUserProductCategoryDto(val code: String? = null, val label: String? = null, val count: Int? = null)

/** ★ 12-05 [태그 상품] 한 쪽 — 커서 목록 + 첫 쪽의 categories. */
@JsonClass(generateAdapter = true)
data class StyleUserProductsDto(
    val items: List<StyleUserProductDto>? = null,
    val hasMore: Boolean? = null,
    val nextCursor: String? = null,
    val categories: List<StyleUserProductCategoryDto>? = null,
) {
    fun toDomain(): StyleUserProductsPage = StyleUserProductsPage(
        items = items.orEmpty().mapNotNull { it.toDomain() },
        nextCursor = nextCursor?.takeIf { it.isNotBlank() && hasMore != false },
        // 코드 모양이 틀린 것·0개는 버리고, 같은 코드는 한 번만
        categories = categories?.mapNotNull { c ->
            StyleCategories.normalize(c.code)?.takeIf { (c.count ?: 1) > 0 }?.let { StyleCategory(it, c.label?.trim().orEmpty()) }
        }?.distinctBy { it.code },
    )
}

// ── ★ 12-05 3차 무용복 종류 · 인기 검색어 ──

@JsonClass(generateAdapter = true)
data class StyleCategoryDto(val code: String? = null, val label: String? = null)

@JsonClass(generateAdapter = true)
data class StyleCategoryGroupDto(val code: String? = null, val label: String? = null, val children: List<StyleCategoryDto>? = null)

/** ★ 12-10 items(대분류, 예전 앱용) + groups(대분류·소분류). 예전 서버는 items 만. */
@JsonClass(generateAdapter = true)
data class StyleCategoriesDto(val items: List<StyleCategoryDto>? = null, val groups: List<StyleCategoryGroupDto>? = null) {
    fun toDomain(): StyleCategoryTree = StyleCategoryTree.of(
        items.toCategories(),
        groups.orEmpty().map { g -> StyleCategoryGroup(g.code.orEmpty(), g.label.orEmpty(), g.children.toCategories()) },
    )
}

private fun List<StyleCategoryDto>?.toCategories() = orEmpty().map { StyleCategory(it.code.orEmpty(), it.label.orEmpty()) }

@JsonClass(generateAdapter = true)
data class StylePopularSearchDto(val rank: Int? = null, val query: String? = null, val change: Int? = null, val isNew: Boolean? = null)

@JsonClass(generateAdapter = true)
data class StylePopularSearchesDto(val baseAt: String? = null, val items: List<StylePopularSearchDto>? = null) {
    /** 검색어가 없는 줄은 버린다. 순위가 없으면 받은 순서. */
    fun toDomain() = StylePopularSearches(
        baseAt = baseAt?.takeIf { it.isNotBlank() },
        items = items.orEmpty().mapIndexedNotNull { i, d ->
            d.query?.trim()?.takeIf { it.isNotEmpty() }?.let { StylePopularSearch(d.rank ?: (i + 1), it, d.change, d.isNew == true) }
        },
    )
}

/** ★ 2026-12-06 GET /style/has-new — 하단 [스타일] 칸 새 글 점. */
@JsonClass(generateAdapter = true)
data class StyleHasNewDto(val hasNew: Boolean? = null, val latestAt: String? = null) {
    fun toDomain() = com.muyeon.domain.model.style.StyleHasNew(hasNew == true, latestAt?.trim()?.takeIf { it.isNotEmpty() })
}

// ── ★ 2026-12-06 올리기 흐름 — 유형·스타일 목록 · 내 체형 정보 ──

@JsonClass(generateAdapter = true)
data class StyleComposeOptionDto(val code: String? = null, val label: String? = null)

/** GET /style/compose-options → { genres, styles, sections }. 정리(모르는 코드 버리기·빈 목록 기본값)는 [StyleComposeOptions.sanitize]. */
@JsonClass(generateAdapter = true)
data class StyleComposeOptionsDto(
    val genres: List<StyleComposeOptionDto>? = null,
    val styles: List<StyleComposeOptionDto>? = null,
    val sections: List<StyleComposeOptionDto>? = null, // ★ 12-23 code null = 스타일
) {
    fun toDomain() = StyleComposeOptions(
        genres.orEmpty().mapNotNull { o -> o.code?.let { StyleComposeOption(it, o.label.orEmpty()) } },
        styles.orEmpty().mapNotNull { o -> o.code?.let { StyleComposeOption(it, o.label.orEmpty()) } },
        sections.orEmpty().map { o -> StyleComposeOption(o.code.orEmpty(), o.label.orEmpty()) },
    )
}

/** GET·PUT /style/me/body — 받을 때·보낼 때 같은 모양. 범위 밖 값은 null 로 본다. */
@JsonClass(generateAdapter = true)
data class StyleBodyDto(val heightCm: Int? = null, val weightKg: Int? = null, val consent: Boolean? = null) {
    fun toDomain() = StyleBody(
        heightCm?.takeIf { it in StyleBody.HEIGHT_RANGE },
        weightKg?.takeIf { it in StyleBody.WEIGHT_RANGE },
        consent == true,
    )

    companion object {
        fun of(b: StyleBody) = StyleBodyDto(b.heightCm, b.weightKg, b.consent)
    }
}

/** ★ 2026-12-08 스타일 탭 칩 목록 첫 쪽 — 커서 목록 + `firstPostReward: { amount } | null`(이벤트 진행 중이면 금액). */
@JsonClass(generateAdapter = true)
data class StyleFeedPageDto(
    val items: List<StyleCardDto>? = null,
    val hasMore: Boolean? = null,
    val nextCursor: String? = null,
    val firstPostReward: StyleFirstPostRewardDto? = null,
) {
    /** 끝 판단은 CursorPageDto 와 같다(hasMore=false 면 커서가 와도 끝). */
    val next: String? get() = nextCursor?.takeIf { it.isNotBlank() && hasMore != false }
}

@JsonClass(generateAdapter = true)
data class StyleFirstPostRewardDto(val amount: Long? = null)
