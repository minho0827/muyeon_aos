package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.model.community.LikeResult
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StyleMyInsights
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StylePostInsights

/** ★ 2026-12-05 스타일 — style.controller.ts. */
interface StyleRepository {
    suspend fun posts(
        sort: String?,
        cursor: String?,
        limit: Int,
        authorId: Long? = null,
        excludeId: Long? = null,
        scope: String? = null,
    ): ApiResult<CursorPage<StyleCard>>

    suspend fun post(id: Long): ApiResult<StylePost>
    suspend fun create(draft: StyleDraft): ApiResult<StylePost>
    suspend fun update(id: Long, draft: StyleDraft): ApiResult<StylePost>
    suspend fun delete(id: Long): ApiResult<Unit>
    suspend fun like(id: Long): ApiResult<LikeResult>
    /** ★ 12-05 보관(true)·보관 해제(false) — 내 글만. 결과는 지금 보관 상태. */
    suspend fun setArchived(id: Long, archived: Boolean): ApiResult<Boolean>
    /** ★ 12-05 쇼핑몰 주소 확인. */
    suspend fun linkCheck(url: String): ApiResult<StyleLinkCheck>

    /** @param parentId null = 최상위 댓글, 있으면 그 댓글의 답글. */
    suspend fun comments(postId: Long, parentId: Long?, cursor: String?): ApiResult<CursorPage<CommunityComment>>
    suspend fun addComment(postId: Long, body: String, parentId: Long?): ApiResult<Unit>
    suspend fun updateComment(commentId: Long, body: String): ApiResult<Unit>
    suspend fun deleteComment(commentId: Long): ApiResult<Unit>
    suspend fun likeComment(commentId: Long): ApiResult<LikeResult>

    /** 칩 클릭 기록 — 결과를 기다리지 않는다(실패 무시). */
    suspend fun tagClick(tagId: Long): ApiResult<Unit>
    /** ★ 12-05 브랜드 고르기 목록 — [q] 가 있으면 이름 부분 일치로 찾기(null 이면 많이 쓰인 순 전체). */
    suspend fun brands(q: String?, limit: Int): ApiResult<List<StyleBrand>>

    suspend fun postInsights(id: Long): ApiResult<StylePostInsights>
    suspend fun myInsights(): ApiResult<StyleMyInsights>
}
