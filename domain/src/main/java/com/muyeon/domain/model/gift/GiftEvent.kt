package com.muyeon.domain.model.gift

/**
 * ★ 2026-12-08 스타일탭 오픈 이벤트(code `style_open`) — 기간 안에 올린 스타일 글 1개가 좋아요 [goal]개(작성자 본인 빼고)면 기프티콘.
 * @param open 켜짐 + 지금 기간 안.
 * @param best 이 회원 기간 안 글 중 좋아요가 가장 많은 글(진행 표시용). 비회원·글 없음 null.
 * @param phoneMasked 본인인증 번호(가린 것) — 010-****-1234.
 * @param popup 달성했고 팝업을 아직 안 봄.
 */
data class GiftEventStatus(
    val code: String,
    val title: String,
    val goal: Int,
    val startsAtIso: String?,
    val endsAtIso: String?,
    val open: Boolean,
    val state: GiftEventState,
    val ineligibleReason: GiftIneligibleReason?,
    val best: GiftEventBest?,
    val phoneMasked: String?,
    val popup: Boolean,
) {
    companion object {
        const val CODE_STYLE_OPEN = "style_open"
        const val DEFAULT_GOAL = 10
    }
}

data class GiftEventBest(val postId: Long, val likes: Int)

enum class GiftEventState(val code: String) {
    PROGRESS("progress"), REACHED("reached"), REQUESTED("requested"), SENT("sent"),
    UNAVAILABLE("unavailable"), ENDED("ended"), OFF("off");

    companion object {
        /** 모르는 값은 OFF(카드·팝업을 숨긴다 — 모르는 상태에서 잘못 보이는 것보다 안전). */
        fun from(code: String?): GiftEventState = entries.firstOrNull { it.code == code } ?: OFF
    }
}

/** 참여 못 하는 까닭 — 포인트 이벤트와 같은 값. 모르는 값은 EXCLUDED. */
enum class GiftIneligibleReason(val code: String) {
    IDENTITY("identity"), AGE("age"), STATUS("status"), EXCLUDED("excluded");

    companion object {
        fun from(code: String?): GiftIneligibleReason? =
            if (code.isNullOrBlank()) null else entries.firstOrNull { it.code == code } ?: EXCLUDED
    }
}

/** 기프티콘 요청 결과 — 서버 400 코드는 실패가 아니라 결과로 돌려준다. */
sealed interface GiftRequestResult {
    data object Requested : GiftRequestResult
    /** GIFT_PHONE_REQUIRED — 본인인증 번호 없음. */
    data object PhoneRequired : GiftRequestResult
    /** GIFT_NOT_REACHED. */
    data object NotReached : GiftRequestResult
    /** GIFT_EVENT_CLOSED. */
    data object Closed : GiftRequestResult
}

/** ★ 12-08 실시간(/style 소켓, 작성자에게만) — gift:like-progress · gift:goal-reached. */
data class GiftGoalSignal(val code: String, val postId: Long, val likes: Int, val goal: Int)

/**
 * ★ 2026-12-09 스타일 탭 '이벤트' 칩 카드 한 장(GET /gift-events/list). 꺼진 이벤트도 [GiftEventCardState.OFF](준비 중)로 온다.
 * @param path 앱 안 주소(예: /events/style-open) — 누르면 그 화면(앱 경로표 또는 웹 창).
 * @param imageUrl 사이트 안 주소(/images/...) 또는 https. 없으면 null.
 */
data class GiftEventCard(
    val code: String,
    val title: String,
    val startsAtIso: String?,
    val endsAtIso: String?,
    val state: GiftEventCardState,
    val path: String,
    val imageUrl: String?,
)

/** 카드 상태 — 진행 중 · 준비 중(꺼짐·시작 전) · 종료. 모르는 값은 준비 중. */
enum class GiftEventCardState(val code: String) {
    PROGRESS("progress"), OFF("off"), ENDED("ended");

    companion object {
        fun from(code: String?): GiftEventCardState = entries.firstOrNull { it.code == code } ?: OFF
    }
}
