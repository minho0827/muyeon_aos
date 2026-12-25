package com.muyeon.network.dto.reqlist

/**
 * ★ 2026-12-25 강사용 목록의 '남긴 말' — 문의 글(inquiry)과 추가 요청 글(detail)을 둘 다, 줄을 바꿔 잇는다(웹 reqListLogic.memoText 와 같다).
 *   선택지 이름은 남긴 말이 아니라서 글만 본다. 같은 글이면 한 번만.
 */
object ReqMemo {
    private const val INQUIRY = "inquiry"
    private const val DETAIL = "detail"

    /** [texts] = 질문 id 와 글. 둘 다 없으면 null. */
    fun of(texts: List<Pair<String?, String?>>): String? =
        listOf(INQUIRY, DETAIL)
            .mapNotNull { id -> texts.firstOrNull { (q, t) -> q == id && !t.isNullOrBlank() }?.second?.trim() }
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n")
}
