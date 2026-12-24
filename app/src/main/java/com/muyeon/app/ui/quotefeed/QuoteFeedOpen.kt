package com.muyeon.app.ui.quotefeed

import com.muyeon.domain.model.quotefeed.QuoteFeedItem

/**
 * ★ 2026-12-24 일반 회원 · 비회원 — 홈 '레슨을 찾는 회원' 카드 → 전체보기로 가며 넘기는 그 요청(강사 쪽 ReqListOpen 과 같은 자리).
 *   목록 첫 쪽에 그 요청이 없어도 상세 시트를 바로 연다. 한 번 꺼내면 지운다.
 */
object QuoteFeedOpen {
    @Volatile private var pending: QuoteFeedItem? = null

    fun put(item: QuoteFeedItem) { pending = item }

    fun take(id: Long): QuoteFeedItem? = pending?.takeIf { it.id == id }.also { if (it != null) pending = null }
}
