package com.muyeon.domain.usecase.style

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorPaging
import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommentMentions
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.model.community.LikeResult
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleCategories
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.model.style.StyleUserPage
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StyleQuery

import com.muyeon.domain.repository.StyleRepository

/** ★ 2026-12-05 스타일 목록 — 탭(정렬)·작성자의 다른 스타일·내 스타일·내 관심. */
class GetStyleFeedUseCase(private val repo: StyleRepository) {
    /** ★ 12-05 칩 → 목록 요청(칩 종류별 sort·brand·keyword). */
    suspend fun feed(chip: StyleChip, cursor: String?, sort: String = chip.sort): ApiResult<CursorPage<StyleCard>> =
        repo.posts(sort, cursor, CursorPaging.DEFAULT_LIMIT, brand = chip.brand, keyword = chip.keyword, category = chip.category)

    /** ★ 2026-12-08 [feed] 와 같고 첫 쪽의 첫 스타일 올리기 금액까지(스타일 탭 칩 목록). */
    suspend fun feedPage(chip: StyleChip, cursor: String?, sort: String = chip.sort): ApiResult<com.muyeon.domain.model.style.StyleFeedPage> =
        repo.feedPage(sort, cursor, CursorPaging.DEFAULT_LIMIT, brand = chip.brand, keyword = chip.keyword, category = chip.category)

    /** ★ 12-05 3차 검색 — sort=latest&q=검색어(앞뒤 공백 뺌, [SEARCH_MAX]자까지). 빈 검색어는 부르지 않는다(null). */
    suspend fun search(q: String, cursor: String?): ApiResult<CursorPage<StyleCard>>? {
        val t = q.trim().take(SEARCH_MAX).takeIf { it.isNotEmpty() } ?: return null
        return repo.posts(StyleQuery.SORT_LATEST, cursor, CursorPaging.DEFAULT_LIMIT, q = t)
    }

    /** ★ 12-05 3차 새 글 하나(실시간·내가 올린 글) — 실패하면 null(목록은 그대로). */
    suspend fun one(id: Long): StylePost? = (repo.post(id) as? ApiResult.Success)?.data

    /** ★ 12-05 3차 검색 첫 화면 "지금 뜨는 스타일" — 인기순 [TRENDING_LIMIT]개(sort=popular&limit=5). 실패면 빈 목록. */
    suspend fun trending(): List<StyleCard> =
        (repo.posts(StyleQuery.SORT_POPULAR, null, TRENDING_LIMIT) as? ApiResult.Success)?.data?.items.orEmpty().take(TRENDING_LIMIT)

    /** ★ 12-05 3차 인기 검색어 — 실패면 빈 목록(화면은 "아직 인기 검색어가 없어요"). 순위 순, 빈 검색어는 버린다. */
    suspend fun popularSearches(): com.muyeon.domain.model.style.StylePopularSearches {
        val r = repo.popularSearches() as? ApiResult.Success ?: return com.muyeon.domain.model.style.StylePopularSearches.EMPTY
        return r.data.copy(items = r.data.items.filter { it.query.isNotBlank() }.sortedBy { it.rank }.take(POPULAR_MAX))
    }

    /** ★ 12-05 3차 무용복 종류 — 못 받거나 비면 앱 기본 목록([StyleCategories.DEFAULT]). 모르는 코드는 버린다. */
    suspend fun categories(): List<StyleCategory> = loadStyleCategories(repo)

    /**
     * ★ 12-05 칩 줄 — 못 받거나 비면 최신·인기 두 칩([StyleChips.FALLBACK]).
     *   기본 칩이 목록에 없으면 첫 칩, 같은 key 가 둘이면 앞의 것만.
     */
    suspend fun chips(): StyleChips {
        val r = repo.chips() as? ApiResult.Success ?: return StyleChips.FALLBACK
        val items = r.data.items.distinctBy { it.key }
        if (items.isEmpty()) return StyleChips.FALLBACK
        val def = r.data.defaultKey.takeIf { k -> items.any { it.key == k } } ?: items.first().key
        return StyleChips(items, def)
    }

    /** 상세 아래 "{이름}님의 다른 스타일" — 6개. */
    suspend fun byAuthor(authorId: Long, excludeId: Long?, limit: Int = OTHER_LIMIT): ApiResult<CursorPage<StyleCard>> =
        repo.posts(StyleQuery.SORT_RECENT, null, limit, authorId = authorId, excludeId = excludeId)

    suspend fun mine(authorId: Long, cursor: String?): ApiResult<CursorPage<StyleCard>> =
        repo.posts(StyleQuery.SORT_RECENT, cursor, CursorPaging.DEFAULT_LIMIT, authorId = authorId)

    suspend fun scrapped(cursor: String?): ApiResult<CursorPage<StyleCard>> =
        repo.posts(StyleQuery.SORT_RECENT, cursor, CursorPaging.DEFAULT_LIMIT, scope = StyleQuery.SCOPE_SCRAPPED)

    /** ★ 12-05 보관함. */
    suspend fun archived(cursor: String?): ApiResult<CursorPage<StyleCard>> =
        repo.posts(StyleQuery.SORT_RECENT, cursor, CursorPaging.DEFAULT_LIMIT, scope = StyleQuery.SCOPE_ARCHIVED)

    companion object {
        const val OTHER_LIMIT = 6
        /** 검색어 길이 한도. */
        const val SEARCH_MAX = 40
        const val TRENDING_LIMIT = 5
        /** 인기 검색어 2열 × 5줄. */
        const val POPULAR_MAX = 10
    }
}

/** 상세·좋아요·지우기·칩 클릭. */
class StylePostUseCase(private val repo: StyleRepository) {
    suspend fun get(id: Long): ApiResult<StylePost> = repo.post(id)
    suspend fun like(id: Long): ApiResult<LikeResult> = repo.like(id)
    suspend fun delete(id: Long): ApiResult<Unit> = repo.delete(id)
    suspend fun tagClick(tagId: Long): ApiResult<Unit> = repo.tagClick(tagId)
    /** ★ 12-05 보관·보관 해제(확인창 없이 바로). */
    suspend fun setArchived(id: Long, archived: Boolean): ApiResult<Boolean> = repo.setArchived(id, archived)
}

/**
 * ★ 12-05 상대 스타일 페이지 — 머리(숫자·차단 여부) · 게시물(작성자 글, 최신순) · 태그 상품.
 *   보기는 비회원도 된다(서버가 로그인 없이 돌려준다). 차단·신고·차단 해제는 화면에서 로그인 확인.
 */
class StyleUserPageUseCase(private val repo: StyleRepository) {
    suspend fun page(userId: Long): ApiResult<StyleUserPage> = repo.userPage(userId)

    suspend fun posts(userId: Long, cursor: String?): ApiResult<CursorPage<StyleCard>> =
        repo.posts(StyleQuery.SORT_LATEST, cursor, CursorPaging.DEFAULT_LIMIT, authorId = userId)

    /** ★ 12-05 [category] null = 전체. */
    suspend fun products(userId: Long, category: String?, cursor: String?): ApiResult<com.muyeon.domain.model.style.StyleUserProductsPage> =
        repo.userProducts(userId, category, cursor, CursorPaging.DEFAULT_LIMIT)

    /** 상품 줄 누름 기록 — 기다리지 않는다(실패 무시). */
    suspend fun tagClick(tagId: Long): ApiResult<Unit> = repo.tagClick(tagId)
}

/** 댓글·답글 — 빈 글은 보내지 않는다(커뮤니티와 같다). */
class StyleCommentUseCase(private val repo: StyleRepository) {
    suspend fun list(postId: Long, parentId: Long?, cursor: String?): ApiResult<CursorPage<CommunityComment>> =
        repo.comments(postId, parentId, cursor)

    /** ★ 12-05 댓글 시트 — 만든 댓글(서버 응답)을 돌려준다. 빈 글이면 null(보내지 않음). 서버 한도 [COMMENT_MAX] 로 자른다(iOS 같음). */
    /** ★ 12-05 태그 — [picked] 중 자른 본문에 "@이름" 이 남은 사람만 보낸다([CommentMentions.keep]). */
    suspend fun add(postId: Long, body: String, parentId: Long?, picked: List<CommentMention> = emptyList()): ApiResult<CommunityComment?>? =
        body.trim().take(COMMENT_MAX).takeIf { it.isNotEmpty() }?.let { repo.addComment(postId, it, parentId, CommentMentions.keep(it, picked)) }

    /** ★ 12-05 고친 댓글(서버 응답)을 돌려준다 — 못 읽으면 성공 + null. */
    suspend fun update(commentId: Long, body: String, picked: List<CommentMention> = emptyList()): ApiResult<CommunityComment?>? =
        body.trim().take(COMMENT_MAX).takeIf { it.isNotEmpty() }?.let { repo.updateComment(commentId, it, CommentMentions.keep(it, picked)) }

    /**
     * ★ 12-05 태그 사람 찾기 — 1글자 이상일 때만(빈 글자는 부르지 않고 빈 목록). 실패하면 null(화면은 기존 후보만).
     */
    suspend fun searchMentions(q: String, postId: Long?): List<CommunityAuthor>? {
        val k = q.trim().takeIf { it.isNotEmpty() } ?: return emptyList()
        return when (val r = repo.mentionSearch(k, postId)) {
            is ApiResult.Success -> r.data
            is ApiResult.Error -> null
        }
    }

    suspend fun delete(commentId: Long): ApiResult<Unit> = repo.deleteComment(commentId)
    suspend fun like(commentId: Long): ApiResult<LikeResult> = repo.likeComment(commentId)

    companion object {
        /** ★ 12-05 댓글·답글 길이(서버 StyleCommentDto MaxLength 1000 — iOS StyleLimits.commentMax). */
        const val COMMENT_MAX = 1000
    }
}

/** 글쓰기·고치기 — 검사는 여기서 한 번 더(서버와 같은 한도). */
class WriteStylePostUseCase(private val repo: StyleRepository) {
    sealed interface Invalid {
        data object NoPhoto : Invalid
        data object TooManyTags : Invalid
        data object BodyTooLong : Invalid
    }

    fun validate(draft: StyleDraft): Invalid? = when {
        draft.images.isEmpty() -> Invalid.NoPhoto
        draft.images.any { it.tags.size > StyleLimits.TAGS_PER_PHOTO } -> Invalid.TooManyTags
        draft.body.length > StyleLimits.BODY_MAX -> Invalid.BodyTooLong
        else -> null
    }

    /**
     * ★ 12-05 브랜드 고르기 목록 — 최대 [BRAND_PICK_MAX]개, 대소문자만 다른 이름은 앞의 것 하나만.
     *   실패하면 빈 목록(시트는 글자 칸만 보여 준다).
     */
    suspend fun pickableBrands(): List<com.muyeon.domain.model.style.StyleBrand> =
        when (val r = repo.brands(null, BRAND_PICK_MAX)) {
            is ApiResult.Success -> r.data.filter { it.brand.isNotBlank() }.distinctBy { it.brand.lowercase() }
            is ApiResult.Error -> emptyList()
        }

    /**
     * ★ 12-05 브랜드 고르기 팝업 검색 — 이름 부분 일치(서버), 많이 쓰인 순 최대 [BRAND_PICK_MAX]개.
     *   실패하면 null(화면은 이미 받은 목록을 거른 결과만 보여 준다).
     */
    suspend fun searchBrands(q: String): List<com.muyeon.domain.model.style.StyleBrand>? =
        when (val r = repo.brands(q.trim(), BRAND_PICK_MAX)) {
            is ApiResult.Success -> r.data.filter { it.brand.isNotBlank() }.distinctBy { it.brand.lowercase() }
            is ApiResult.Error -> null
        }

    /**
     * ★ 12-05 쇼핑몰 주소 확인 — 앱 쪽 형식 검사([looksLikeUrl])를 지난 주소만 부른다.
     *   네트워크 실패·서버 오류는 막지 않고 메시지 없이 통과([StyleLinkCheck.PASS]).
     */
    suspend fun checkLink(url: String): StyleLinkCheck = when (val r = repo.linkCheck(url.trim())) {
        is ApiResult.Success -> r.data
        is ApiResult.Error -> StyleLinkCheck.PASS
    }

    /** ★ 12-05 3차 태그 시트 "종류" 줄 — 못 받으면 앱 기본 목록. */
    suspend fun categories(): List<StyleCategory> = loadStyleCategories(repo)

    suspend fun save(editId: Long?, draft: StyleDraft): ApiResult<StylePost> {
        val clean = draft.copy(
            body = draft.body.trim(),
            title = com.muyeon.domain.model.style.cleanStyleTitle(draft.title),
            genre = com.muyeon.domain.model.style.StyleComposeOptions.normalizeGenre(draft.genre),
            styles = com.muyeon.domain.model.style.StyleComposeOptions.normalizeStyles(draft.styles),
        )
        return if (editId == null) repo.create(clean) else repo.update(editId, clean)
    }

    companion object {
        /** ★ 12-05 브랜드 목록 한 번에 받는 수(서버 최대 50). */
        const val BRAND_PICK_MAX = 50

        /** 태그 하나 검사 — 브랜드·상품 이름 중 하나 + 쇼핑몰 주소. */

        fun tagValid(brand: String, name: String, url: String): Boolean =
            (brand.isNotBlank() || name.isNotBlank()) && looksLikeUrl(url)

        /** 서버가 www.a.com → https://www.a.com/ 로 정리한다. 앱은 점 있는 주소인지만 본다(http(s) 아닌 스킴은 막는다). */
        fun looksLikeUrl(url: String): Boolean {
            val u = url.trim()
            if (u.isEmpty() || u.contains(' ')) return false
            val scheme = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):").find(u)?.groupValues?.get(1)?.lowercase()
            if (scheme != null && scheme != "http" && scheme != "https") return false
            val host = u.substringAfter("://").substringBefore('/').substringBefore('?')
            return host.contains('.') && !host.startsWith('.') && !host.endsWith('.')
        }
    }
}

class StyleInsightsUseCase(private val repo: StyleRepository) {
    suspend fun post(id: Long) = repo.postInsights(id)
    suspend fun mine() = repo.myInsights()
}

/** ★ 12-05 3차 무용복 종류 — 못 받거나 비면 앱 기본 목록([StyleCategories.DEFAULT]). 모르는 코드는 버린다. */
internal suspend fun loadStyleCategories(repo: StyleRepository): List<StyleCategory> {
    val r = repo.categories() as? ApiResult.Success ?: return StyleCategories.DEFAULT
    val items = r.data.mapNotNull { c -> StyleCategories.normalize(c.code)?.let { StyleCategory(it, c.label.trim()) } }.distinctBy { it.code }
    return items.ifEmpty { StyleCategories.DEFAULT }
}

/**
 * ★ 2026-12-06 하단 [스타일] 칸 새 글 점 — 서버 `GET /style/has-new` + 기기에 저장한 '마지막으로 본 시각'(계정마다).
 *   실패(옛 서버 404 포함)면 점 없음. 규칙은 [com.muyeon.domain.model.style.StyleNewDotRules].
 */
class StyleNewDotUseCase(
    private val repo: StyleRepository,
    private val store: com.muyeon.domain.common.KeyValueStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private fun key() = com.muyeon.domain.model.style.StyleNewDotRules.seenKey(com.muyeon.domain.common.SessionEvents.state.value.userKey)

    /** @return 점을 켤지. [onTab] 이면 본 것으로 저장하고 false. null = 물어보지 못함(실패·계정 바뀜) — 점은 그대로 둔다. */
    suspend fun check(onTab: Boolean): Boolean? {
        val key = key()
        val seen = store.getString(key)
        val r = repo.hasNew(seen).getOrNull()
        // 응답을 기다리는 사이 계정이 바뀌었으면 버린다(앞 계정 결과로 새 계정 점·저장값을 건드리지 않게).
        if (key != key()) return null
        if (r == null && seen != null) return null
        val now = com.muyeon.domain.model.style.StyleNewDotRules.iso(clock())
        val d = com.muyeon.domain.model.style.StyleNewDotRules.decide(r, seen, onTab, now)
        d.saveSeen?.let { store.putString(key, it) }
        return d.dot
    }

    /** 스타일 탭을 봤다(들어옴·새로고침 끝) — 그때 최신 글 시각(없거나 실패면 지금)을 본 것으로. */
    suspend fun markSeen() {
        val key = key()
        val seen = store.getString(key)
        val latest = repo.hasNew(seen).getOrNull()?.latestAt
        if (key != key()) return
        val now = com.muyeon.domain.model.style.StyleNewDotRules.iso(clock())
        com.muyeon.domain.model.style.StyleNewDotRules.seenValue(latest, store.getString(key), now)?.let { store.putString(key, it) }
    }
}

/**
 * ★ 2026-12-06 스타일 올리기 흐름 — 유형·스타일 목록 · 추천 해시태그 · 내 체형 정보.
 *   옛 서버와도 돌아간다: 목록을 못 받으면 앱 기본 목록, 체형 GET 이 404·실패면 빈 값.
 */
class StyleComposeUseCase(private val repo: StyleRepository) {
    /** 못 받으면 [com.muyeon.domain.model.style.StyleComposeOptions.DEFAULT]. */
    suspend fun options(): com.muyeon.domain.model.style.StyleComposeOptions =
        com.muyeon.domain.model.style.StyleComposeOptions.sanitize(repo.composeOptions().getOrNull())

    /** 추천 해시태그 — 스타일 탭 칩 중 브랜드·키워드·종류(전체·인기는 뺀다). 실패면 빈 목록. 이름이 빈 칩은 화면이 채운다. */
    suspend fun hashtagChips(): List<StyleChip> {
        val r = repo.chips().getOrNull() ?: return emptyList()
        return r.items.filter { it.kind != com.muyeon.domain.model.style.StyleChipKind.LATEST && it.kind != com.muyeon.domain.model.style.StyleChipKind.POPULAR }
            .distinctBy { it.key }
    }

    /** 내 체형 — 404(옛 서버)·실패면 빈 값. */
    suspend fun myBody(): com.muyeon.domain.model.style.StyleBody =
        repo.myBody().getOrNull() ?: com.muyeon.domain.model.style.StyleBody.EMPTY

    suspend fun saveBody(body: com.muyeon.domain.model.style.StyleBody): ApiResult<com.muyeon.domain.model.style.StyleBody> = repo.saveMyBody(body)

    /** ★ 상품 찾기 시트 "내가 태그한 상품" — 내 [태그 상품] 첫 쪽. 비회원·실패면 빈 목록. 같은 상품은 한 줄. */
    suspend fun myProducts(myId: Long?): List<com.muyeon.domain.model.style.StyleUserProduct> {
        val id = myId ?: return emptyList()
        val items = repo.userProducts(id, null, null, MY_PRODUCTS_LIMIT).getOrNull()?.items.orEmpty()
        return items.distinctBy { listOf(it.brand?.lowercase(), it.name?.lowercase(), it.url).joinToString("\n") }
    }

    companion object {
        const val MY_PRODUCTS_LIMIT = 30
    }
}
