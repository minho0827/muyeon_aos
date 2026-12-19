package com.muyeon.domain.model.performance

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ★ 2026-12-19 공연 칸 날짜 · 지역 거르기 — [날짜] [지역] | [오늘] [이번 주말] [이번 달].
 *   날짜는 한국 날짜(KST)로 from · to 를 보낸다(기간이 겹치는 공연). 빠른 칩과 [날짜]는 하나만.
 *   지역은 시 · 도 하나 + 구 · 시 하나까지(서버 sidos · gu). "내 주변"은 없음(좌표 칸 없음).
 */
data class PerformanceRangeFilter(
    val quick: Quick? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val sido: String? = null,
    val sidoName: String? = null,
    val gu: String? = null,
) {
    enum class Quick(val key: String) { TODAY("today"), WEEKEND("weekend"), MONTH("month") }

    val isEmpty: Boolean get() = quick == null && from == null && to == null && sido == null
    val hasDate: Boolean get() = quick == null && (from != null || to != null)

    /** 보낼 기간 — 빠른 칩은 그날 기준으로 다시 계산한다(기억해 둔 날이 지나도 맞게). */
    fun range(today: LocalDate): Pair<LocalDate, LocalDate>? = when (quick) {
        Quick.TODAY -> today to today
        Quick.WEEKEND -> weekend(today)
        Quick.MONTH -> today to today.withDayOfMonth(today.lengthOfMonth())
        null -> if (from == null && to == null) null else (from ?: to!!) to (to ?: from!!)
    }

    companion object {
        /** 이번 주말 — 그 주 토 · 일, 일요일이면 그날만. */
        fun weekend(today: LocalDate): Pair<LocalDate, LocalDate> = when (today.dayOfWeek) {
            DayOfWeek.SUNDAY -> today to today
            DayOfWeek.SATURDAY -> today to today.plusDays(1)
            else -> {
                val sat = today.plusDays((DayOfWeek.SATURDAY.value - today.dayOfWeek.value).toLong())
                sat to sat.plusDays(1)
            }
        }
    }
}

/** 지역 시트 — 시 · 도와 그 안 구 · 시(공연 수). GET /performances/regions. */
data class PerformanceRegion(val sido: String, val name: String, val count: Int, val gus: List<Pair<String, Int>>)
