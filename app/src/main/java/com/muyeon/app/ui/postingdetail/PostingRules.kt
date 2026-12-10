package com.muyeon.app.ui.postingdetail

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 마감 D-day — 웹 util/date deadlineInfo 결과. [label] 이 null 이면 칩을 그리지 않는다. */
data class DeadlineInfo(val label: String?, val open: Boolean = false, val closed: Boolean = false, val urgent: Boolean = false)

data class Countdown(val days: Long, val hours: Long, val minutes: Long, val seconds: Long) {
    /** `3일 08:00:05` — 0일이면 날을 뺀다. */
    val text: String
        get() = (if (days > 0) "${days}일 " else "") + "%02d:%02d:%02d".format(hours, minutes, seconds)
}

/** 공고 상세 날짜 규칙 — 웹 util/date · constants/subOptions 와 같다(모두 한국 시각). 화면·시계 없는 순수 함수. */
object PostingRules {
    val KST: ZoneId = ZoneId.of("Asia/Seoul")
    private val DATE = Regex("(\\d{4})[.\\-/](\\d{1,2})[.\\-/](\\d{1,2})")
    private val RANGE_END = Regex("[~∼〜–—]\\s*(?:(\\d{4})[.\\-/])?(\\d{1,2})[.\\-/](\\d{1,2})")
    private val START_DATE = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})")
    private val START_TIME = Regex("^(\\d{1,2}):(\\d{2})")
    private const val URGENT_DAYS = 3L

    fun today(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(KST).toLocalDate()

    private fun date(y: String, m: String, d: String): LocalDate? =
        runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull()

    fun parseYmd(text: String?): LocalDate? =
        text?.let { DATE.find(it) }?.destructured?.let { (y, m, d) -> date(y, m, d) }

    /** '-' = 무기한([openLabel]), 빈 값·날짜 아님 = null. */
    fun deadline(text: String?, now: Long, openLabel: String? = OPEN_JOB): DeadlineInfo? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        if (t == "-") return DeadlineInfo(openLabel, open = true)
        return dDay(parseYmd(t) ?: return null, now, "오늘 마감")
    }

    private fun dDay(end: LocalDate, now: Long, todayLabel: String): DeadlineInfo {
        val days = ChronoUnit.DAYS.between(today(now), end)
        return when {
            days < 0 -> DeadlineInfo(CLOSED, closed = true)
            days == 0L -> DeadlineInfo(todayLabel, urgent = true)
            else -> DeadlineInfo("D-$days", urgent = days <= URGENT_DAYS)
        }
    }

    /** 대타 수업 끝나는 날 — `2026-07-10 ~ 07-12` 처럼 기간이면 뒤 날짜(해를 넘기면 다음 해). */
    fun subEnd(classDate: String?): LocalDate? {
        val start = parseYmd(classDate) ?: return null
        val m = RANGE_END.find(classDate.orEmpty()) ?: return start
        val year = m.groupValues[1]
        val end = date(year.ifEmpty { start.year.toString() }, m.groupValues[2], m.groupValues[3]) ?: return start
        return when {
            !end.isBefore(start) -> end
            year.isEmpty() -> end.plusYears(1)
            else -> start
        }
    }

    fun subDeadline(classDate: String?, classStartAt: String?, now: Long): DeadlineInfo? {
        val startAt = parseInstant(classStartAt)
        if (startAt != null && now >= startAt) return DeadlineInfo(CLOSED, closed = true)
        val t = classDate?.trim().orEmpty()
        if (t.isEmpty()) return null
        if (t == "-") return DeadlineInfo(null, open = true)
        return dDay(subEnd(t) ?: return null, now, "오늘 수업")
    }

    /** 대타 첫 수업 시작 시각(ms) — 서버 값이 먼저, 없으면 날짜 + 시간 앞부분. 모르면 null. */
    fun classStart(classDate: String?, classTime: String?, classStartAt: String?): Long? {
        parseInstant(classStartAt)?.let { return it }
        val (y, m, d) = START_DATE.find(classDate?.trim().orEmpty())?.destructured ?: return null
        val day = date(y, m, d) ?: return null
        val time = START_TIME.find(classTime?.trim().orEmpty()) ?: return null
        return runCatching { day.atTime(LocalTime.of(time.groupValues[1].toInt(), time.groupValues[2].toInt())).atZone(KST).toInstant().toEpochMilli() }.getOrNull()
    }

    /** 그날 끝(23:59:59 다음 순간) 까지 남은 시간. 지났으면 null. */
    fun countdown(end: LocalDate, now: Long): Countdown? {
        val left = (end.plusDays(1).atStartOfDay(KST).toInstant().toEpochMilli() - now) / 1000
        if (left <= 0) return null
        return Countdown(left / 86_400, left % 86_400 / 3_600, left % 3_600 / 60, left % 60)
    }

    fun parseInstant(iso: String?): Long? {
        val t = iso?.trim()?.ifEmpty { null } ?: return null
        return runCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(t).toEpochMilli() }.getOrNull()
    }

    /** 등록일 — 서버 ISO 를 한국 날짜 `2026.12.04` 로. */
    fun dotDate(iso: String?): String? = parseInstant(iso)?.let { dot(today(it)) }
    fun dot(d: LocalDate): String = "%04d.%02d.%02d".format(d.year, d.monthValue, d.dayOfMonth)

    /** 마감 글자('-' = 상시). */
    const val OPEN_JOB = "상시 모집"
    const val CLOSED = "마감"
}
