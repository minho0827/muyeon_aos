package com.muyeon.app.ui.reqlist

import com.muyeon.domain.model.reqlist.ReqListItem

/**
 * ★ 2026-12-18 홈 '레슨을 찾는 회원' 카드 → 새 목록으로 가며 넘기는 그 요청 카드 칸(웹 navigate state.reqItem 과 같다).
 *   목록 첫 쪽에 그 요청이 없어도 상세 시트를 바로 열 수 있게. 한 번 꺼내면 지운다.
 */
object ReqListOpen {
    @Volatile private var pending: ReqListItem? = null

    fun put(item: ReqListItem) { pending = item }

    fun take(id: Long): ReqListItem? = pending?.takeIf { it.id == id }.also { if (it != null) pending = null }
}
