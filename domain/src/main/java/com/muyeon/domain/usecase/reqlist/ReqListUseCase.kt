package com.muyeon.domain.usecase.reqlist

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.reqlist.ReqHideMode
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListPage
import com.muyeon.domain.model.reqlist.ReqListQuery
import com.muyeon.domain.model.reqlist.ReqRequesterType
import com.muyeon.domain.model.reqlist.ReqSort
import com.muyeon.domain.repository.ReqListRepository

/** ★ 2026-12-18 요청 목록 · 숨기기 · 다시 보이기 — 어느 길을 부를지 여기서 고른다. */
class ReqListUseCase(private val repo: ReqListRepository) {
    suspend fun page(query: ReqListQuery): ApiResult<ReqListPage> = repo.page(query)

    /** 회원 숨기기는 회원 번호가 있고 비회원 요청이 아닐 때만. */
    fun canHideRequester(item: ReqListItem): Boolean = !item.guestRequest && item.requesterId != null

    suspend fun hide(item: ReqListItem, mode: ReqHideMode): ApiResult<Unit> = when {
        mode == ReqHideMode.REQUESTER && canHideRequester(item) -> repo.hideRequester(item.requesterId!!)
        else -> repo.hideQuote(item.id)
    }

    /** 되돌리기 — 숨긴 그대로 되돌린다. */
    suspend fun undo(item: ReqListItem, mode: ReqHideMode): ApiResult<Unit> = when {
        mode == ReqHideMode.REQUESTER && canHideRequester(item) -> repo.unhideRequester(item.requesterId!!)
        else -> repo.unhideQuote(item.id)
    }

    /** 숨긴 목록 [다시 보이기] — hiddenBy 에 맞는 DELETE. */
    suspend fun unhide(item: ReqListItem): ApiResult<Unit> =
        if (item.hiddenBy == "requester" && item.requesterId != null) repo.unhideRequester(item.requesterId) else repo.unhideQuote(item.id)

    /**
     * ★ 2026-12-19 푸시 · 알림톡 링크(/availableQuotes/:id)로 온 요청 하나 찾기 — 기기 필터 없이 두 탭(일반 · 학원) 최신순 앞 [pages]쪽.
     *   못 찾으면 null(마감 · 삭제 · 숨김 · 오래된 요청). 단건 카드 API 가 없어 목록에서 찾는다.
     */
    suspend fun find(id: Long, pages: Int = LINK_PAGES): ReqListItem? {
        // ★ 12-19 단건 카드 API 먼저(어떤 알림으로 열어도 같은 카드) — 예전 서버 · 실패면 목록에서 찾는다.
        (repo.card(id) as? ApiResult.Success)?.data?.let { return it }
        for (tab in ReqRequesterType.entries) {
            for (page in 0 until pages) {
                val r = repo.page(ReqListQuery(tab = tab, sort = ReqSort.NEW, page = page)) as? ApiResult.Success ?: break
                r.data.items.firstOrNull { it.id == id }?.let { return it }
                if (!r.data.hasMore) break
            }
        }
        return null
    }

    companion object {
        /** 링크로 온 요청을 찾을 때 탭마다 볼 쪽 수. */
        const val LINK_PAGES = 3
    }
}
