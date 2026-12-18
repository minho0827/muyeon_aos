package com.muyeon.domain.model.my

/** 인증 전이라 비공개인 내 공고(일반 회원) — `GET /me/pending-postings/summary`. */
data class PendingPostings(val total: Int, val roles: List<PendingRole>) {
    /** 모든 유형이 심사 중(PENDING) — '인증 확인 중' 안내. */
    val reviewing: Boolean get() = roles.isNotEmpty() && roles.all { it.status == "PENDING" }
}

data class PendingRole(val role: String, val status: String?)

/** MY 화면이 한 번에 읽는 값(실패한 칸은 기본값 — 부가 정보라 화면을 막지 않는다). */
data class MyPageInfo(
    val name: String?,
    val notiUnread: Int,
    val quoteUnread: Int,
    val pending: PendingPostings?,
    val castingMaterialAllowed: Boolean,
    val supportChatEligible: Boolean,
)
