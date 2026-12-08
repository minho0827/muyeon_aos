package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.model.community.CommentMention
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
        /** ★ 12-05 BRAND 칩 — 대소문자 무시 정확히 같은 브랜드. */
        brand: String? = null,
        /** ★ 12-05 KEYWORD 칩 — 본문에 그 단어(1~30자). */
        keyword: String? = null,
        /** ★ 12-05 3차 CATEGORY 칩 — 무용복 종류 코드. */
        category: String? = null,
        /** ★ 12-05 3차 검색 — 본문·상품 이름·브랜드·작성자 이름. */
        q: String? = null,
    ): ApiResult<CursorPage<StyleCard>>

    /**
     * ★ 2026-12-08 스타일 탭 칩 목록 — [posts] 와 같고 첫 쪽의 첫 스타일 올리기 금액(firstPostReward)까지.
     *   기본 구현은 [posts] 로(금액 없음) — 시험용 가짜 저장소가 따로 만들 필요 없게.
     */
    suspend fun feedPage(
        sort: String?,
        cursor: String?,
        limit: Int,
        brand: String? = null,
        keyword: String? = null,
        category: String? = null,
    ): ApiResult<com.muyeon.domain.model.style.StyleFeedPage> =
        posts(sort, cursor, limit, brand = brand, keyword = keyword, category = category)
            .map { com.muyeon.domain.model.style.StyleFeedPage(it, firstPostReward = null) }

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
    /** ★ 12-05 댓글 시트 — 서버가 만든 댓글을 돌려준다(시트가 바로 그 자리에 넣는다). 모양을 못 읽으면 null(iOS 와 같다). */
    /** ★ 12-05 태그 — [mentions] 는 본문에 "@이름" 이 남은 사람만(비면 칸을 보내지 않는다). */
    suspend fun addComment(postId: Long, body: String, parentId: Long?, mentions: List<CommentMention> = emptyList()): ApiResult<CommunityComment?>
    /** ★ 12-05 수정도 고친 댓글을 돌려준다(태그 목록 갱신). 모양을 못 읽으면 성공 + null. */
    suspend fun updateComment(commentId: Long, body: String, mentions: List<CommentMention> = emptyList()): ApiResult<CommunityComment?>
    suspend fun deleteComment(commentId: Long): ApiResult<Unit>
    suspend fun likeComment(commentId: Long): ApiResult<LikeResult>
    /** ★ 12-05 태그 사람 찾기 — GET /style/mention-search(로그인, 최대 20). */
    suspend fun mentionSearch(q: String, postId: Long?): ApiResult<List<com.muyeon.domain.model.community.CommunityAuthor>>

    /** 칩 클릭 기록 — 결과를 기다리지 않는다(실패 무시). */
    suspend fun tagClick(tagId: Long): ApiResult<Unit>
    /** ★ 12-05 브랜드 고르기 목록 — [q] 가 있으면 이름 부분 일치로 찾기(null 이면 많이 쓰인 순 전체). */
    suspend fun brands(q: String?, limit: Int): ApiResult<List<StyleBrand>>

    /** ★ 12-05 3차 무용복 종류 목록 — GET /style/categories. */
    suspend fun categories(): ApiResult<List<com.muyeon.domain.model.style.StyleCategory>>

    /** ★ 12-05 3차 인기 검색어 — GET /style/search/popular. */
    suspend fun popularSearches(): ApiResult<com.muyeon.domain.model.style.StylePopularSearches>

    /** ★ 12-05 스타일 탭 칩 줄(로그인 불필요). */
    suspend fun chips(): ApiResult<com.muyeon.domain.model.style.StyleChips>
    /** ★ 12-05 상대 스타일 페이지 머리 — 404 = 나를 차단·탈퇴·없음. */
    suspend fun userPage(userId: Long): ApiResult<com.muyeon.domain.model.style.StyleUserPage>
    /** ★ 12-05 상대 스타일 페이지 태그 상품(최신 태그 순). */
    /** ★ 12-05 [category] = 종류 코드(null 이면 전체). 첫 쪽엔 categories 가 온다. */
    suspend fun userProducts(userId: Long, category: String?, cursor: String?, limit: Int): ApiResult<com.muyeon.domain.model.style.StyleUserProductsPage>

    /** ★ 2026-12-06 하단 [스타일] 칸 새 글 점 — GET /style/has-new?since=(로그인 선택). */
    suspend fun hasNew(since: String?): ApiResult<com.muyeon.domain.model.style.StyleHasNew>

    /** ★ 12-06 올리기 흐름 — 유형·스타일 목록(GET /style/compose-options). */
    suspend fun composeOptions(): ApiResult<com.muyeon.domain.model.style.StyleComposeOptions>
    /** ★ 12-06 내 체형 정보(GET /style/me/body). 옛 서버는 404. */
    suspend fun myBody(): ApiResult<com.muyeon.domain.model.style.StyleBody>
    /** ★ 12-06 내 체형 정보 저장(PUT /style/me/body) — 범위가 틀리면 400(서버 문구). */
    suspend fun saveMyBody(body: com.muyeon.domain.model.style.StyleBody): ApiResult<com.muyeon.domain.model.style.StyleBody>

    suspend fun postInsights(id: Long): ApiResult<StylePostInsights>
    suspend fun myInsights(): ApiResult<StyleMyInsights>
}
