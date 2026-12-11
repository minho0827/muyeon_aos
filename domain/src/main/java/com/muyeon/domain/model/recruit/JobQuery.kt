package com.muyeon.domain.model.recruit

/** ★ 12-11 채용 카테고리 한 칸(서버 `/jobs/categories`). */
data class RecruitCategory(val code: String, val name: String) {
    companion object {
        /** 기기에 마지막 값을 남겨 둘 때의 글(한 줄 = 코드 탭 이름). */
        fun encode(list: List<RecruitCategory>): String = list.joinToString("\n") { "${it.code}\t${it.name}" }

        fun decode(raw: String?): List<RecruitCategory> = raw.orEmpty().lines().mapNotNull { line ->
            val code = line.substringBefore('\t', "").trim()
            val name = line.substringAfter('\t', "").trim()
            if (code.isEmpty() || name.isEmpty()) null else RecruitCategory(code, name)
        }.distinctBy { it.code }
    }
}

/** 고른 지역 — 시군구 5자리 또는 시도 2자리 코드. */
data class RecruitRegion(val code: String, val name: String)

/** 채용 목록 조건 — 카테고리·지역·필터를 함께 건다(null·빈 값 = 전체). */
data class JobQuery(val category: String? = null, val region: RecruitRegion? = null, val filter: JobFilter = JobFilter())
