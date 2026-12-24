package com.muyeon.domain.model.write

/**
 * ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정(웹 SubCreate 수정 모드 · CommunityWrite).
 */

/** 대타공고 수정 화면을 채우는 값(GET /subs/:id). 빈 값은 null. 웹 SubCreate 수정 모드가 읽는 칸과 같다. */
data class SubEditForm(
    val title: String,
    val academy: String?,
    val region: String?,
    val regionCode: String?,
    val genre: String?,
    val target: String?,
    val fields: List<String>,
    val scheduleType: String?,
    val classDate: String?,
    /** 'HH:mm~HH:mm'(사이 공백 있을 수 있음). */
    val classTime: String?,
    val classCount: Int?,
    val salary: String?,
    val career: String?,
    val description: String?,
    val image: String?,
    /** 이미 긴급 발송 중인 공고(끌 수 없음) — 급여 칸 대신 타임당 금액(서버가 급여 글자를 채운다). */
    val dispatchEnabled: Boolean,
    /** 확정된 공고 — 급여를 바꿀 수 없다(서버 SUB_PAY_LOCKED). */
    val payLocked: Boolean,
    /** ★ 12-17 서버가 붙인 coverDefault.id(사진 없고 스위치 켜짐일 때만). */
    val coverDefaultId: Int? = null,
    /** ★ 12-24 지금 상태(DRAFT · OPEN · HOLD · CLOSED). */
    val status: String? = null,
)

/**
 * 대타공고 수정 본문(PATCH /subs/:id) — 웹 SubCreate buildPayload(isEdit). null 칸은 보내지 않는다(서버가 기존 값 유지).
 *   급여만 예외: [sendSalary] 면 비운 값도 null 로 보내 지운다(웹 `salary: form.salary || null`). 긴급 공고는 급여를 보내지 않는다.
 */
data class SubUpdate(
    val title: String,
    val academy: String?,
    val genre: String,
    val target: String,
    val fields: List<String>,
    val scheduleType: String?,
    /** 날짜 없는 글이면 null(빈 글자를 보내지 않는다). */
    val classDate: String?,
    val classTime: String?,
    val classCount: Int?,
    val region: String?,
    val regionCode: String?,
    val salary: String?,
    val sendSalary: Boolean,
    val career: String?,
    val description: String?,
    val image: String?,
    /** ★ 12-17 true 면 coverDefaultId 를 보낸다(null = 고른 것 지우기). */
    val sendCover: Boolean = false,
    val coverDefaultId: Int? = null,
    /** ★ 12-24 null 이면 상태를 바꾸지 않는다(올린 공고 수정). 임시저장 → 등록은 OPEN. */
    val status: String? = null,
    val aiRunId: Int? = null,
)

/** 커뮤니티 글(POST·PATCH /community/posts) — 웹 CommunityWrite payload. 사진은 올린 주소(최대 10장). */
data class CommunityDraft(
    val category: String,
    val title: String,
    val body: String,
    val images: List<String>,
)
