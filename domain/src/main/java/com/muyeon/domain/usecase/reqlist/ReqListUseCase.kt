package com.muyeon.domain.usecase.reqlist

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.reqlist.ReqHideMode
import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListPage
import com.muyeon.domain.model.reqlist.ReqListQuery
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
}
