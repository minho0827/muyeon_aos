package com.muyeon.domain.model.reqlist

/**
 * ★ 2026-12-18 요청 목록 필터 — 고른 값은 서버 쿼리 값 그대로(regionCodes · categories · days · times · formats · classes · method).
 *   지역: 시·도 2자리 또는 구·군 5자리. 시·도 전체를 고르면 그 시·도의 구·군은 빠지고, 구·군을 고르면 그 시·도 전체가 빠진다.
 */
data class ReqListFilter(
    val regionCodes: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val days: Set<String> = emptySet(),
    val times: Set<String> = emptySet(),
    val formats: Set<String> = emptySet(),
    val classes: Set<String> = emptySet(),
    val methods: Set<String> = emptySet(),
    /** 바로 시작(when=asap — 서버는 '최대한 빨리' + '일주일 안'). */
    val asap: Boolean = false,
    /** 안 보낸 요청만. */
    val notSent: Boolean = false,
) {
    /** [필터 n] — 고른 묶음 수(지역은 시·도 · 구·군 합쳐 하나). */
    val count: Int
        get() = listOf(regionCodes, categories, days, times, formats, classes, methods).count { it.isNotEmpty() } +
            (if (asap) 1 else 0) + (if (notSent) 1 else 0)

    val isEmpty: Boolean get() = count == 0

    /** 시·도 전체 켜기/끄기 — 켜면 그 시·도의 구·군 선택은 지운다. */
    fun toggleSido(sido: String): ReqListFilter {
        val on = sido in regionCodes
        val next = if (on) regionCodes - sido else regionCodes.filterNot { it.length > 2 && it.startsWith(sido) }.toSet() + sido
        return copy(regionCodes = next)
    }

    /** 구·군 켜기/끄기 — 켜면 그 시·도 전체 선택은 지운다. */
    fun toggleGu(code: String): ReqListFilter {
        val sido = code.take(2)
        val next = if (code in regionCodes) regionCodes - code else regionCodes - sido + code
        return copy(regionCodes = next)
    }

    /** 이 시·도 안에서 구·군을 하나라도 골랐다(시·도 칸 연한 색). */
    fun hasGuIn(sido: String): Boolean = regionCodes.any { it.length > 2 && it.startsWith(sido) }

    companion object {
        fun toggle(set: Set<String>, v: String): Set<String> = if (v in set) set - v else set + v
    }
}

/**
 * 서버에 보낼 한 번의 물음 — 새 화면은 늘 v=2. 목록은 쉼표로 잇고 순서는 고정(같은 물음 = 같은 주소).
 *   [hiddenOnly] = 숨긴 요청만(hidden=1).
 */
data class ReqListQuery(
    val tab: ReqRequesterType = ReqRequesterType.GENERAL,
    val filter: ReqListFilter = ReqListFilter(),
    val sort: ReqSort = ReqSort.NEW,
    val hiddenOnly: Boolean = false,
    val page: Int = 0,
) {
    fun params(): Map<String, String> {
        val m = linkedMapOf("v" to "2", "page" to page.toString(), "requesterType" to tab.code, "sort" to sort.code)
        fun put(k: String, s: Set<String>) { if (s.isNotEmpty()) m[k] = s.sorted().joinToString(",") }
        put("regionCodes", filter.regionCodes)
        put("categories", filter.categories)
        put("days", filter.days)
        put("times", filter.times)
        put("formats", filter.formats)
        put("classes", filter.classes)
        put("method", filter.methods)
        if (filter.asap) m["when"] = "asap"
        if (filter.notSent) m["notSent"] = "1"
        if (hiddenOnly) m["hidden"] = "1"
        return m
    }
}
