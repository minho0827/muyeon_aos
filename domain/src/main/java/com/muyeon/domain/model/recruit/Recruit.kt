package com.muyeon.domain.model.recruit

/** 채용 탭 — 구인(채용공고) 카드. 웹 JobBoard hire 카드가 쓰는 값만. */
data class JobCard(
    val id: Long,
    val title: String,
    val academy: String?,
    val image: String?,
    val genre: String?,
    /** 직무(웹 job — 한글). */
    val job: String?,
    val region: String?,
    val days: String?,
    val time: String?,
    val pay: String?,
    /** SalaryRange 코드. */
    val salary: String?,
    /** TEACHING_FIELDS 코드. */
    val fields: List<String>,
    /** 마감일 'YYYY-MM-DD' 또는 '-'(상시). */
    val deadline: String?,
    val createdAt: String?,
    /** ★ 2026-12-17 포인트 3차 — 끌어올린 뒤 24시간 강조('끌어올림' 칩 + 주황 테두리). 스위치 꺼짐이면 서버가 칸을 안 줘 false. */
    val highlighted: Boolean = false,
    /** ★ 2026-12-18 파워 공고 모양 — 파워 중일 때만(GET /jobs/power 는 늘 있음). 없으면 일반 카드. */
    val power: PowerStyle? = null,
    /** 파워 공고 끝나는 시각(ISO). */
    val powerUntil: String? = null,
)

/** 대타공고 줄(웹 SubList 행 — 사진 없음). */
data class SubRow(
    val id: Long,
    val title: String?,
    val academy: String?,
    val region: String?,
    val genre: String?,
    val target: String?,
    val scheduleType: String?,
    val classCount: Int?,
    val classDate: String?,
    val classTime: String?,
    val salary: String?,
    val pay: String?,
    /** 최근 24시간 금액 변경: 1 올림 · -1 내림 · 0 없음(웹 payChangeOf). */
    val payChange: Int,
    /** ★ 2026-12-17 포인트 3차 — 끌어올린 뒤 24시간 강조. */
    val highlighted: Boolean = false,
)

/** 구인 필터(여러 개 고름 — 비면 전체). */
data class JobFilter(val careers: Set<String> = emptySet(), val salaries: Set<String> = emptySet()) {
    val isActive get() = careers.isNotEmpty() || salaries.isNotEmpty()
}

/** 대타 필터(한 개씩 고름 — null 이면 전체). 장르는 위 칩. */
data class SubFilter(
    val genre: String? = null,
    val scheduleType: String? = null,
    val minClassCount: Int? = null,
    val field: String? = null,
    val target: String? = null,
    val salary: String? = null,
) {
    val sheetActive get() = scheduleType != null || minClassCount != null || field != null || target != null || salary != null
}

/**
 * 대타공고 등록 값(설문 답 → POST /subs). 웹 SubCreate buildPayload · 백엔드 CreateSubDto 와 같은 이름·값.
 *   classDate 'YYYY-MM-DD' · classTime 'HH:mm~HH:mm' · salary SalaryRange 코드.
 */
data class SubDraft(
    val title: String,
    val academy: String?,
    val genre: String?,
    val target: String?,
    val fields: List<String>,
    /** ★ 12-24 임시저장은 빈 칸이 있을 수 있다 — 빈 칸은 null(보내지 않는다). */
    val scheduleType: String?,
    val classDate: String?,
    val classTime: String?,
    val classCount: Int?,
    val region: String?,
    val regionCode: String?,
    val salary: String?,
    val pay: String?,
    val description: String?,
    val career: String? = null,
    val image: String? = null,
    /** ★ 12-17 대표 사진 기본 이미지(비트) 번호 — 사진이 없고 스위치 켜짐일 때만. */
    val coverDefaultId: Int? = null,
    /** ★ 12-24 DRAFT(임시저장) | OPEN. */
    val status: String = "OPEN",
    /** ★ 12-24 넣은 AI 공고 글 번호. */
    val aiRunId: Int? = null,
)

/** 레슨 요청 [네, 강사 구해요] → 대타 설문 미리 채움(GET /quotes/recruit-prefill/:id 의 sub 몫). 빈 값은 null. */
data class SubPrefill(
    val title: String?, val genre: String?, val target: String?, val region: String?, val regionCode: String?,
    val classDate: String?, val classTime: String?, val content: String?, val fields: List<String>,
)
