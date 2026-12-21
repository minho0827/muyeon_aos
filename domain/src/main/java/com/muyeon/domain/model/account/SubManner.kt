package com.muyeon.domain.model.account

/*
 * ★ 2026-12-21 대타 매너 온도 · 대타 끝난 뒤 서로 평가 — 서버 subs/rating(sub-rating.service.ts · sub-manner.util.ts).
 *   웹 pages/muyeon/my/SubManner.js · subs/SubRating.js 와 같은 값.
 */

/** 많이 받은 좋은 점 한 칸 — 「시간 약속을 잘 지켜요 3」. */
data class SubMannerTag(val code: String, val label: String, val count: Int)

/**
 * 매너 온도 — [shown] 은 받은 평가 3개 이상(그 전에는 서버가 36.5 를 준다).
 *   [doneCount] 확정된 대타 수업 횟수(첫 온도 줄 '대타 n회').
 */
data class SubManner(
    val temperature: Double,
    val shown: Boolean,
    val ratingCount: Int,
    val doneCount: Int,
    val topTags: List<SubMannerTag>,
) {
    /** 보여 줄 온도 — 아직 안 보이면 36.5. */
    val displayTemperature: Double get() = if (shown) temperature else BASE

    companion object {
        const val MIN = 30.0
        const val MAX = 45.0
        const val BASE = 36.5
        val EMPTY = SubManner(BASE, false, 0, 0, emptyList())
    }
}

/** 남길 평가 한 줄 — [side] 내 쪽(AUTHOR 공고 올린 분 · APPLICANT 대타 강사). [closesAt] 평가 마감. */
data class SubRatingPending(
    val applicationId: Long,
    val postingId: Long?,
    val postingTitle: String?,
    val classDate: String?,
    val classTime: String?,
    val side: String,
    val partnerName: String?,
    val closesAt: String?,
)

/** 받은 평가 한 줄(공개된 것만 · 아쉬운 점은 오지 않는다). */
data class SubRatingReceived(
    val applicationId: Long,
    val postingTitle: String?,
    val moodLabel: String,
    val tags: List<String>,
    val createdAt: String?,
)

/** MY 대타 매너 온도(GET /subs/ratings/me). [waitingCount] 공개를 기다리는 받은 평가 수. */
data class MySubManner(
    val manner: SubManner,
    val pending: List<SubRatingPending>,
    val received: List<SubRatingReceived>,
    val waitingCount: Int,
)

data class SubRatingOption(val code: String, val label: String)

/** 내가 남긴 평가 — [paid] YES · NOT_YET · null(대타 강사만 묻는다). */
data class SubRatingMine(val mood: String, val goodTags: List<String>, val badTags: List<String>, val paid: String?)

/** 공개된 상대 평가 — [labels] 좋았던 점 글자(비공개 태그는 오지 않는다). */
data class SubRatingTheirs(val mood: String, val labels: List<String>)

/**
 * 평가 화면(GET·POST /subs/applications/:id/rating).
 *   [canRate] 지금 남기거나 고칠 수 있다 · [locked] 상대 평가가 공개돼 고칠 수 없다 · [notYet] 수업 전 · [closed] 7일 지남.
 *   [canEditPaid] 평가 기간이 지나도 페이 답만 30일까지 고칠 수 있다(대타 강사).
 */
data class SubRatingForm(
    val applicationId: Long,
    val postingTitle: String?,
    val classDate: String?,
    val classTime: String?,
    val side: String,
    val partnerName: String?,
    val canRate: Boolean,
    val locked: Boolean,
    val notYet: Boolean,
    val closed: Boolean,
    val canEditPaid: Boolean,
    val moods: List<SubRatingOption>,
    val goodTags: List<SubRatingOption>,
    val badTags: List<SubRatingOption>,
    val mine: SubRatingMine?,
    val partnerRated: Boolean,
    val theirs: SubRatingTheirs?,
    /** ★ 12-21 확정 때 두 사람이 정한 금액(타임당 원) — 있으면 페이 질문에 넣는다. 예전 서버·안 정함은 null. */
    val agreedPay: Int? = null,
) {
    /** 대타 강사(공고 올린 분을 평가) — 페이 질문이 붙는다. */
    val isTeacher: Boolean get() = side == SIDE_APPLICANT

    companion object {
        const val SIDE_AUTHOR = "AUTHOR"
        const val SIDE_APPLICANT = "APPLICANT"
        const val MOOD_GOOD = "GOOD"
        const val MOOD_OK = "OK"
        const val MOOD_BAD = "BAD"
        const val PAID_YES = "YES"
        const val PAID_NOT_YET = "NOT_YET"
    }
}
