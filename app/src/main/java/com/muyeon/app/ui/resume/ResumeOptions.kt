package com.muyeon.app.ui.resume

/**
 * 이력서 선택지 상수 — iOS `ResumeOptions.swift` 1:1.
 *  웹(constants/jobOptions.js·timeSlots.js·subOptions.js)과 **값 계약**.
 *  ⚠️ 한쪽만 바꾸면 필터·매칭이 조용히 깨진다. 변경 시 웹·iOS·AOS 세 곳을 함께 수정.
 */
object ResumeOptions {

    val weekDays = listOf("월", "화", "수", "목", "금", "토", "일")

    /** 수업 가능 시간대 — 견적 문진(time)과 동일 키. */
    val timeSlots = listOf(
        "dawn" to "이른오전", "morning" to "오전", "noon" to "오후",
        "afternoon" to "늦은오후", "evening" to "저녁", "night" to "늦은저녁",
    )

    /** 전공/장르 — 웹 GENRES 와 동일. */
    val genres = listOf("발레", "한국무용", "현대무용", "실용무용", "바레", "발레핏", "필라테스", "뮤지컬")

    /** 경력 버킷 — CareerLevel enum. */
    val careerLevels = listOf(
        "NEW" to "신입", "Y1_3" to "1~3년", "Y3_5" to "3~5년",
        "Y5_10" to "5~10년", "Y10" to "10년 이상",
    )

    /** 급여 버킷 — SalaryRange enum(시급). */
    val salaryRanges = listOf(
        "W1_2" to "1만원~2만원 미만", "W2_3" to "2만원~3만원 미만",
        "W3_4" to "3만원~4만원 미만", "W4_5" to "4만원~5만원 미만",
        "W5_6" to "5만원~6만원 미만", "W6_8" to "6만원~8만원 미만", "W8_UP" to "8만원 이상", "NEGOTIABLE" to "추후 협의",
    )

    /**
     * 수업 분야 — 웹 constants/subOptions.js TEACHING_FIELDS·iOS ResumeOptions.teachingFields 와 1:1.
     *  ★ 2026-11-07 옛 목록(유아발레·초등발레…)에 머물러 있어, 웹·iOS·서버가 쓰는 새 코드(BASIC·HOBBY·MAJOR·EXAM·
     *  REPERTOIRE·AUDITION·OTHER)가 강사 프로필 '전문 분야' 등에 영문 그대로 보였다. 옛 코드는 아래 legacyFieldLabels 로 읽기만 한다.
     */
    val teachingFields = listOf(
        "BASIC" to "기초반", "HOBBY" to "취미반", "MAJOR" to "전공반", "EXAM" to "입시반",
        "REPERTOIRE" to "작품지도", "CONCOURS" to "콩쿠르지도", "AUDITION" to "오디션준비",
        "PILATES" to "필라테스", "STRETCH" to "스트레칭", "OTHER" to "기타",
    )

    /** 예전에 저장된 값은 기존 이름으로 계속 읽는다(웹 LEGACY_FIELD_MAP·iOS legacyFieldLabels 와 같다). */
    private val legacyFieldLabels = mapOf(
        "BALLET_KIDS" to "유아반", "BALLET_ELEM" to "초등반", "BALLET_TEEN" to "중등반",
        "BALLET_MAJOR" to "전공반", "BALLET_EXAM" to "입시반", "BALLET_ADULT" to "성인취미",
        "KOREAN" to "한국무용", "MODERN" to "현대무용", "PRACTICAL" to "실용무용",
        "BALLET_FIT" to "발레핏", "BARRE" to "바레",
    )

    /** 수업 대상 — 웹 CLASS_TARGETS 와 1:1. */
    val classTargets = listOf(
        "KIDS" to "유아", "ELEM" to "초등", "TEEN" to "중고등", "ADULT" to "성인",
        "EXAM" to "입시생", "MAJOR" to "전공",
    )

    /** 긴급 대타 알림 — 타임 수 범위(칩 키 → min/max). iOS dispatchClassCounts 동일. */
    val dispatchClassCounts = listOf(
        Triple("1-2", "1~2타임", 1 to 2), Triple("3-4", "3~4타임", 3 to 4), Triple("5+", "5타임 이상", 5 to null),
    )

    /** 긴급 대타 알림 — 타임당 최소 금액(원). 선택 안 함 = 상관없음. */
    val dispatchMinPays = listOf(
        30000 to "3만원 이상", 40000 to "4만원 이상", 50000 to "5만원 이상", 60000 to "6만원 이상",
    )

    /** 공개 프로필 시안 그리드: 6버킷 → 오전/오후/저녁 3행 매핑. */
    val gridRows = listOf(
        "오전" to listOf("dawn", "morning"),
        "오후" to listOf("noon", "afternoon"),
        "저녁" to listOf("evening", "night"),
    )

    fun fieldLabel(v: String) = teachingFields.firstOrNull { it.first == v }?.second ?: legacyFieldLabels[v] ?: composedFieldLabel(v) ?: v

    /**
     * ★ 12-18 목록에 없는 묶음 코드(예: AI 자동 입력이 만든 ADULT_HOBBY) — 영문 코드를 그대로 보이지 않게 조각으로 읽는다.
     *   ADULT_HOBBY → "성인 취미반". 조각 하나라도 모르면 null(원래 값). 대문자 · 밑줄 코드만.
     */
    internal fun composedFieldLabel(v: String): String? {
        if (!Regex("[A-Z]+(_[A-Z]+)+").matches(v)) return null
        val parts = v.split('_').map { p ->
            classTargets.firstOrNull { it.first == p }?.second ?: teachingFields.firstOrNull { it.first == p }?.second ?: return null
        }
        return parts.joinToString(" ")
    }
    fun targetLabel(v: String) = classTargets.firstOrNull { it.first == v }?.second ?: v
    fun careerLabel(v: String?) = careerLevels.firstOrNull { it.first == v }?.second ?: (v ?: "")
    fun salaryLabel(v: String?) = salaryRanges.firstOrNull { it.first == v }?.second ?: (v ?: "")
    fun timeSlotLabel(v: String) = timeSlots.firstOrNull { it.first == v }?.second ?: v
}

/** 이력서 편집/목록 모드 — 강사(기본)와 무용수(간소화+포트폴리오)를 같은 스택으로 처리. */
enum class ResumeMode(val raw: String) {
    TEACHER("teacher"),   // 희망조건·경력·레슨시간 등 전체
    DANCER("dancer");     // 희망조건·경력·레슨시간 제거 + 성별/키/무용단경력/포트폴리오(최대20)

    val navTitle: String get() = if (this == DANCER) "무용수 이력서" else "이력서 작성"
    val listTitle: String get() = if (this == DANCER) "무용수 이력서 관리" else "이력서 관리"
    val defaultResumeTitle: String get() = if (this == DANCER) "무용수 이력서" else "강사 이력서"
    val isDancer: Boolean get() = this == DANCER
    /** 서버 태그(resumes.service.normalizeRole) — 목록 필터/저장 공통. */
    val roleIntent: String get() = if (this == DANCER) "DANCER" else "TEACHER"

    /**
     * ★ 2026-11-16 레슨 항목(수업 대상·경력 구간·레슨 가능 시간·경력+총 경력·자격증·희망 조건)을 보일까 — 한 규칙.
     *  강사는 늘, 무용수는 레슨 제공 유형 명부(LessonProviders)에 무용수가 있을 때만. 무용수 전용 항목은 그대로 둔다.
     */
    val showsLessonFields: Boolean
        get() = this == TEACHER || com.muyeon.domain.model.member.LessonProviders.showsLessonFields(roleIntent)

    /**
     * ★ 2026-12-20 '내 레슨 스타일' 고르기 칸 — 강사 이력서에만. 스타일은 강사 공개 값 하나라
     *  레슨하는 무용수 이력서에서 고르면 강사 값을 덮거나 반영되지 않는다. 무용수 이력서엔 칸 자체를 넣지 않는다.
     */
    val showsLessonStyles: Boolean get() = this == TEACHER

    companion object {
        fun from(s: String?) = if (s == "dancer") DANCER else TEACHER

        /**
         * ★ 2026-11-16 지금 활성유형으로 고르는 이력서 종류 — 무용수면 무용수 이력서, 그 밖은 강사 이력서.
         *  화면마다 `ActiveRole.isDancer(ctx)` 로 고르던 곳(MY·글쓰기 메뉴·공고 보기·웹 브릿지)이 모두 여기를 읽는다.
         */
        fun forActiveType(type: String?): ResumeMode =
            if (com.muyeon.domain.model.member.ActiveType.visible(type) == com.muyeon.domain.model.member.ActiveType.DANCER) DANCER else TEACHER

        /** 웹 링크의 as=dancer|teacher 가 먼저, 없으면 지금 유형. */
        fun forLink(asQuery: String?, activeType: String?): ResumeMode = when (asQuery) {
            "dancer" -> DANCER
            "teacher" -> TEACHER
            else -> forActiveType(activeType)
        }
    }
}
