package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.data.common.safeUnitCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorPaging
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.UserFacingError
import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.model.community.LikeResult
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StyleMyInsights
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StylePostInsights
import com.muyeon.domain.repository.StyleRepository
import com.muyeon.network.api.StyleApi
import com.muyeon.network.dto.style.StyleCommentBody
import com.muyeon.network.dto.style.StyleCommentDto
import com.muyeon.network.dto.style.StyleCommentEditBody
import com.muyeon.network.dto.style.StyleLinkCheckBody
import com.muyeon.network.dto.style.StyleMentionDto
import com.muyeon.network.dto.style.StylePostBody
import com.muyeon.network.dto.style.StylePostDto
import com.squareup.moshi.Moshi
import retrofit2.Response

/** ★ 2026-12-05 스타일 저장소 — CommunityRepositoryImpl 과 같은 모양(safeApiCall). */
class StyleRepositoryImpl(
    private val api: StyleApi,
    private val moshi: Moshi,
    @Suppress("unused") private val tokens: TokenStore,
) : StyleRepository {
    override suspend fun posts(
        sort: String?, cursor: String?, limit: Int, authorId: Long?, excludeId: Long?, scope: String?, brand: String?, keyword: String?,
        category: String?, q: String?,
    ): ApiResult<CursorPage<StyleCard>> =
        safeApiCall(moshi) {
            api.posts(
                sort, cursor, limit, authorId, excludeId, scope, brand?.trim()?.takeIf { it.isNotEmpty() }, keyword?.trim()?.takeIf { it.isNotEmpty() },
                category?.trim()?.takeIf { it.isNotEmpty() }, q?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
            .map { CursorPage(it.items.orEmpty().mapNotNull { d -> d.toDomain() }, it.next) }

    /** ★ 2026-12-08 칩 목록 — firstPostReward 금액(0 이하는 없음으로). */
    override suspend fun feedPage(
        sort: String?, cursor: String?, limit: Int, brand: String?, keyword: String?, category: String?,
    ): ApiResult<com.muyeon.domain.model.style.StyleFeedPage> =
        safeApiCall(moshi) {
            api.feed(
                sort, cursor, limit, brand?.trim()?.takeIf { it.isNotEmpty() }, keyword?.trim()?.takeIf { it.isNotEmpty() },
                category?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.map {
            com.muyeon.domain.model.style.StyleFeedPage(
                CursorPage(it.items.orEmpty().mapNotNull { d -> d.toDomain() }, it.next),
                firstPostReward = it.firstPostReward?.amount?.takeIf { a -> a > 0 },
            )
        }

    override suspend fun post(id: Long): ApiResult<StylePost> = detail { api.post(id) }
    override suspend fun create(draft: StyleDraft): ApiResult<StylePost> = detail { api.create(StylePostBody.of(draft)) }
    override suspend fun update(id: Long, draft: StyleDraft): ApiResult<StylePost> = detail { api.update(id, StylePostBody.of(draft)) }

    private suspend fun detail(call: suspend () -> Response<StylePostDto>): ApiResult<StylePost> =
        when (val r = safeApiCall(moshi, call)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> r.data.toDomain()?.let { ApiResult.Success(it) }
                ?: ApiResult.Error(IllegalStateException("no id"), UserFacingError.server, kind = ErrorKind.SERVER)
        }

    override suspend fun delete(id: Long): ApiResult<Unit> = safeUnitCall(moshi) { api.delete(id) }
    override suspend fun like(id: Long): ApiResult<LikeResult> = safeApiCall(moshi) { api.like(id) }.map { it.toDomain() }

    override suspend fun setArchived(id: Long, archived: Boolean): ApiResult<Boolean> =
        safeApiCall(moshi) { if (archived) api.archive(id) else api.unarchive(id) }.map { it.archived ?: archived }

    override suspend fun linkCheck(url: String): ApiResult<StyleLinkCheck> =
        safeApiCall(moshi) { api.linkCheck(StyleLinkCheckBody(url)) }.map { it.toDomain() }

    override suspend fun comments(postId: Long, parentId: Long?, cursor: String?): ApiResult<CursorPage<CommunityComment>> =
        safeApiCall(moshi) {
            if (parentId == null) api.comments(postId, cursor, COMMENT_LIMIT) else api.replies(postId, parentId, cursor)
        }.map { CursorPage(it.items.orEmpty().mapNotNull { d -> d.toDomain() }, it.next) }

    /** ★ 12-05 응답 몸(만든 댓글)을 읽는다. 비었거나 모양이 다르면 성공 + null — 시트가 첫 쪽을 다시 받는다. */
    override suspend fun addComment(postId: Long, body: String, parentId: Long?, mentions: List<CommentMention>): ApiResult<CommunityComment?> {
        var raw: String? = null
        val r = safeUnitCall(moshi) { api.addComment(postId, StyleCommentBody(body, parentId, StyleMentionDto.of(mentions))).also { raw = it.body()?.string() } }
        return r.map { parseComment(raw) }
    }

    /** ★ 12-05 수정 — mentions 는 비어도 [] 로 보낸다(태그를 다 지우면 서버도 비운다). 고친 댓글(태그 포함)을 읽는다. 못 읽으면 성공 + null(시트는 글만 바꾼다). */
    override suspend fun updateComment(commentId: Long, body: String, mentions: List<CommentMention>): ApiResult<CommunityComment?> {
        var raw: String? = null
        val r = safeUnitCall(moshi) { api.updateComment(commentId, StyleCommentEditBody(body, mentions.map { StyleMentionDto(it.id, it.name) })).also { raw = it.body()?.string() } }
        return r.map { parseComment(raw) }
    }

    private fun parseComment(raw: String?): CommunityComment? =
        raw?.takeIf { it.isNotBlank() }?.let { s -> runCatching { moshi.adapter(StyleCommentDto::class.java).fromJson(s)?.toDomain() }.getOrNull() }

    override suspend fun mentionSearch(q: String, postId: Long?): ApiResult<List<com.muyeon.domain.model.community.CommunityAuthor>> =
        safeApiCall(moshi) { api.mentionSearch(q, postId) }.map { it.toDomain() }

    override suspend fun deleteComment(commentId: Long): ApiResult<Unit> = safeUnitCall(moshi) { api.deleteComment(commentId) }

    override suspend fun likeComment(commentId: Long): ApiResult<LikeResult> = safeApiCall(moshi) { api.likeComment(commentId) }.map { it.toDomain() }

    override suspend fun tagClick(tagId: Long): ApiResult<Unit> = safeUnitCall(moshi) { api.tagClick(tagId) }

    override suspend fun brands(q: String?, limit: Int): ApiResult<List<com.muyeon.domain.model.style.StyleBrand>> =
        safeApiCall(moshi) { api.brands(q?.trim()?.takeIf { it.isNotEmpty() }, limit) }.map { it.toDomain() }

    override suspend fun categories(): ApiResult<List<com.muyeon.domain.model.style.StyleCategory>> =
        safeApiCall(moshi) { api.categories() }.map { it.toDomain() }

    override suspend fun popularSearches(): ApiResult<com.muyeon.domain.model.style.StylePopularSearches> =
        safeApiCall(moshi) { api.popularSearches() }.map { it.toDomain() }

    override suspend fun chips(): ApiResult<com.muyeon.domain.model.style.StyleChips> = safeApiCall(moshi) { api.chips() }.map { it.toDomain() }
    override suspend fun hasNew(since: String?): ApiResult<com.muyeon.domain.model.style.StyleHasNew> =
        safeApiCall(moshi) { api.hasNew(since?.trim()?.takeIf { it.isNotEmpty() }) }.map { it.toDomain() }

    override suspend fun userPage(userId: Long): ApiResult<com.muyeon.domain.model.style.StyleUserPage> =
        safeApiCall(moshi) { api.user(userId) }.map { it.toDomain(userId) }

    override suspend fun userProducts(userId: Long, category: String?, cursor: String?, limit: Int): ApiResult<com.muyeon.domain.model.style.StyleUserProductsPage> =
        safeApiCall(moshi) { api.userProducts(userId, cursor, limit, com.muyeon.domain.model.style.StyleCategories.normalize(category)) }.map { it.toDomain() }

    override suspend fun composeOptions(): ApiResult<com.muyeon.domain.model.style.StyleComposeOptions> =
        safeApiCall(moshi) { api.composeOptions() }.map { it.toDomain() }

    override suspend fun myBody(): ApiResult<com.muyeon.domain.model.style.StyleBody> =
        safeApiCall(moshi) { api.myBody() }.map { it.toDomain() }

    override suspend fun saveMyBody(body: com.muyeon.domain.model.style.StyleBody): ApiResult<com.muyeon.domain.model.style.StyleBody> =
        safeApiCall(moshi) { api.saveMyBody(com.muyeon.network.dto.style.StyleBodyDto.of(body)) }.map { it.toDomain() }

    override suspend fun postInsights(id: Long): ApiResult<StylePostInsights> = safeApiCall(moshi) { api.postInsights(id) }.map { it.toDomain(id) }

    override suspend fun myInsights(): ApiResult<StyleMyInsights> = safeApiCall(moshi) { api.myInsights() }.map { it.toDomain() }

    private companion object {
        /** 댓글 한 번에 20개(iOS·웹 같음). 목록은 30, 작성자의 다른 스타일은 6. */
        const val COMMENT_LIMIT = 20
    }
}
