package com.muyeon.domain.model.reqlist

/**
 * ★ 2026-12-18 레슨을 찾는 회원(강사가 보는 요청 목록) 새 화면 — GET /quotes/available?v=2 (서버 req-list.logic.ts).
 *   계약: muyeon-backend docs/plans/req-list-api.md. 카드 칸은 서버가 만든 글자(cardTitle · targetSummary · …Labels)를 그대로 쓴다.
 */
data class ReqListItem(
    val id: Long,
    /** 요청한 회원 번호 — [이 회원 요청 모두 숨기기]. 회원 정보는 화면에 적지 않는다. */
    val requesterId: Long?,
    /** ballet · modern · korean · practical · barre · balletfit · pilates · musical … */
    val categoryId: String?,
    val categoryLabel: String?,
    val cardTitle: String?,
    val targetSummary: String?,
    val regionLabel: String?,
    val sidoCodes: List<String>,
    /** visitMe · visitThem · any (없으면 null). */
    val method: String?,
    val methodLabel: String?,
    /** asap · week · negotiable · date · etc (없으면 null). */
    val whenCode: String?,
    val whenLabel: String?,
    val dayCodes: List<String>,
    val dayLabels: List<String>,
    val timeLabels: List<String>,
    val formatLabels: List<String>,
    /** GENERAL 또는 ACADEMY. */
    val requesterKind: String,
    val academyName: String?,
    val employmentLabel: String?,
    val payLabel: String?,
    /** 이미 견적을 보냈다. */
    val mySent: Boolean,
    /** hidden=1 목록에서만 — quote(이 요청만) · requester(회원 숨김). */
    val hiddenBy: String?,
    val expiresAt: String?,
    val createdAt: String?,
    /** 비회원 요청 — 회원 숨기기 불가(서버 400 GUEST_REQUESTER). */
    val guestRequest: Boolean,
    /** 남긴 말(문의 글 + 추가 요청 글, 둘 다면 줄바꿈). 없으면 null. */
    val memo: String?,
    /** 나를 지정한 요청(1:1) — 작성 화면의 정중히 거절. */
    val targetTeacherId: Long?,
    /** MEMBER · TEACHER — 작성 화면 장소 칸. */
    val placeOwner: String?,
    val requesterType: String?,
    val region: String?,
    /** ★ 12-25 보낸 견적을 회원이 열어 봤는지. 방금 보냈거나 모르면 null. */
    val sentState: ReqSentState? = null,
) {
    val isAcademy: Boolean get() = requesterKind == ReqRequesterType.ACADEMY.code
}

/** 보낸 견적을 회원이 확인했는지 — 서버 sentState. */
enum class ReqSentState {
    SEEN, UNSEEN;

    companion object {
        fun of(v: String?): ReqSentState? = entries.firstOrNull { it.name == v }
    }
}

/** 위 탭. */
enum class ReqRequesterType(val code: String) { GENERAL("GENERAL"), ACADEMY("ACADEMY") }

/** 정렬 — 최신순 · 마감 임박순(견적 수 정렬은 없다). */
enum class ReqSort(val code: String) {
    NEW("new"), DEADLINE("deadline");

    companion object {
        fun of(code: String?): ReqSort = entries.firstOrNull { it.code == code } ?: NEW
    }
}

/** 목록 보기 — 2열 그리드(기본) · 압축 줄 · 큰 카드. 고른 보기는 기기에 기억한다. */
enum class ReqViewMode(val key: String) {
    GRID("grid"), COMPACT("compact"), LARGE("large");

    companion object {
        fun of(key: String?): ReqViewMode = entries.firstOrNull { it.key == key } ?: GRID
    }
}

/** 한 쪽(20개). [hiddenCount] 는 hidden=1 일 때 null. */
data class ReqListPage(
    val items: List<ReqListItem>,
    val total: Int,
    val page: Int,
    val hasMore: Boolean,
    val needsGenre: Boolean,
    val myCategoryIds: List<String>,
    val hiddenCount: Int?,
    val sidoCounts: Map<String, Int>,
    /** 서버가 신규로 판정한 요청 번호(직전 방문 뒤 안 본 것). */
    val newIds: Set<Long> = emptySet(),
)

/** 숨기기 시트의 두 갈래. */
enum class ReqHideMode { QUOTE, REQUESTER }
