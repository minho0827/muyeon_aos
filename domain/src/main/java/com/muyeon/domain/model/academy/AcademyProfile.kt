package com.muyeon.domain.model.academy

/**
 * ★ 2026-11-08 묶음 2 — 학원 정보 관리(웹 pages/muyeon/my/AcademyProfile.js 의 form) — GET·PATCH /auth/me/academy 칸 그대로.
 *   [academyImages] 첫 장이 대표 · [academyKeywords] 는 화면에서 쉼표 글로 고친다(저장 때 최대 8개로 자른다).
 */
data class AcademyProfileForm(
    val academyName: String = "",
    val academyImages: List<String> = emptyList(),
    val academyGenres: List<String> = emptyList(),
    val academyKeywords: List<String> = emptyList(),
    val academyRegion: String = "",
    val academyAddress: String = "",
    val academyBusinessHours: String = "",
    val academyFacilities: List<String> = emptyList(),
    val academyParkingInfo: String = "",
    val academyHomepage: String = "",
    val academyIntro: String = "",
    val wantGenres: List<String> = emptyList(),
    val wantFields: List<String> = emptyList(),
    /** ★ 2026-12-09 나머지 주소(건물명·층·호수) — 학원 주소는 카카오 검색으로 고르고 이건 직접 쓴다. */
    val academyAddressDetail: String = "",
    /** 고른 주소의 좌표. null 이면 보내지 않는다(서버가 저장 때 주소로 한 번 찾는다). */
    val academyLat: Double? = null,
    val academyLng: Double? = null,
) {
    /** 보여 줄 주소 — '도로명 주소 + 나머지 주소'. 주소가 비면 빈 글자. */
    val academyFullAddress: String
        get() = if (academyAddress.isBlank()) "" else listOf(academyAddress.trim(), academyAddressDetail.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

/** 대표원장(본인확인 실명 — 고칠 수 없다) · 내 회원 번호(= 학원 공개 프로필 번호). */
data class AcademyOwner(val id: Long?, val name: String)

/** 미리보기 '수업 안내' 한 칸 — GET /academies/:id 의 lessons. */
data class AcademyLinkedLesson(val id: Long, val title: String?, val image: String?, val genre: String?, val scheduleText: String?)
