package com.muyeon.app.ui.ailesson

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 레슨 시간 · 반복 계산(화면 요약 줄 · 서버 payload 공용). 안드로이드 API 없이 단위 시험한다.
 *   날짜는 "yyyy-MM-dd" 글자, 계산은 UTC 달력(시간대 영향 없음). today 는 부르는 쪽이 KST 오늘로 넘긴다.
 *
 *   서버 매핑(계획 §3)
 *     반복 안 함        → lessonKind ONEDAY + schedule 에 이번 주(오늘~6일 뒤) 날짜 항목
 *     매주 + 4·8·12주  → lessonKind REGULAR + 요일 항목 + repeatWeeks
 *     매주 + 날짜 지정  → REGULAR + 요일 항목 + endDate
 *     매주 + 종료 없음  → REGULAR + 요일 항목 + repeatWeeks 0(종료일 없음) + weeksAhead 8
 */
object AiLessonSchedule {
    val DAY_ORDER = listOf(1, 2, 3, 4, 5, 6, 0)
    /** 휠 시각 — 06~23시, 5분 단위. */
    val HOURS: List<String> = (6..23).map { "%02d".format(Locale.US, it) }
    val MINUTES: List<String> = (0 until 60 step 5).map { "%02d".format(Locale.US, it) }
    /** 날짜 지정 휠 — 1주 뒤부터 26주(오늘 + 7n - 1). */
    const val DATE_WHEEL_WEEKS = 26

    private val UTC = TimeZone.getTimeZone("UTC")

    fun minutes(hhmm: String): Int {
        val p = hhmm.split(":")
        return (p.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    fun hhmm(totalMin: Int): String {
        val t = totalMin.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(Locale.US, t / 60, t % 60)
    }

    fun addMinutes(start: String, mins: Int): String = hhmm(minutes(start) + mins)

    /** 휠 확인 가능 — 종료가 시작보다 뒤. */
    fun validRange(start: String, end: String): Boolean = minutes(end) > minutes(start)

    /** 휠에 맞춘 값 — 5분 단위로 내리고 06:00~23:55 안으로. */
    fun snap(hhmm: String): String {
        val m = minutes(hhmm).coerceIn(6 * 60, 23 * 60 + 55)
        return hhmm(m - m % 5)
    }

    /** 시작 시각 → 시간대 이름 키(이른오전·오전·오후·늦은오후·저녁·늦은저녁). */
    fun band(start: String): String {
        val h = minutes(start) / 60
        return when {
            h < 9 -> "dawn"
            h < 12 -> "morning"
            h < 15 -> "noon"
            h < 18 -> "afternoon"
            h < 21 -> "evening"
            else -> "night"
        }
    }

    fun sortRows(rows: List<TimeRow>): List<TimeRow> =
        rows.sortedWith(compareBy<TimeRow> { DAY_ORDER.indexOf(it.day) }.thenBy { minutes(it.start) })

    // ── 날짜 ──

    private fun cal(ymd: String): Calendar {
        val p = ymd.split("-").map { it.toInt() }
        return Calendar.getInstance(UTC).apply { clear(); set(p[0], p[1] - 1, p[2]) }
    }

    private fun ymd(c: Calendar) = "%04d-%02d-%02d".format(Locale.US, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    fun addDays(ymd: String, n: Int): String = ymd(cal(ymd).apply { add(Calendar.DAY_OF_MONTH, n) })

    /** 0=일 ~ 6=토 */
    fun weekday(ymd: String): Int = cal(ymd).get(Calendar.DAY_OF_WEEK) - 1

    fun daysBetween(from: String, to: String): Int = ((cal(to).timeInMillis - cal(from).timeInMillis) / 86_400_000L).toInt()

    /** KST 오늘. */
    fun todayKst(nowMillis: Long = System.currentTimeMillis()): String {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul")).apply { timeInMillis = nowMillis }
        return "%04d-%02d-%02d".format(Locale.US, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** "12.17(수)" */
    fun shortDate(ymd: String, dayNames: List<String>): String {
        val c = cal(ymd)
        return "${c.get(Calendar.MONTH) + 1}.${c.get(Calendar.DAY_OF_MONTH)}(${dayNames[weekday(ymd)]})"
    }

    /** 끝 날짜 — 반복 안 함은 이번 주(오늘+6), 종료 없음은 null. */
    fun endDate(spec: RepeatSpec, today: String): String? = when {
        spec.mode == RepeatMode.NONE -> addDays(today, 6)
        else -> when (val e = spec.end) {
            is RepeatEnd.Weeks -> addDays(today, e.weeks * 7 - 1)
            is RepeatEnd.OnDate -> e.ymd
            RepeatEnd.Never -> null
        }
    }

    /** 날짜 지정 휠 값. */
    fun dateChoices(today: String): List<String> = (1..DATE_WHEEL_WEEKS).map { addDays(today, it * 7 - 1) }

    /** 예약 칸 — (날짜, 줄) 목록. 종료 없음은 8주(56일) 앞까지. */
    fun slots(rows: List<TimeRow>, spec: RepeatSpec, today: String): List<Pair<String, TimeRow>> {
        if (rows.isEmpty()) return emptyList()
        val end = endDate(spec, today)
        val days = if (end != null) daysBetween(today, end) + 1 else AiLessonLimits.NEVER_WEEKS_AHEAD * 7
        val out = mutableListOf<Pair<String, TimeRow>>()
        for (i in 0 until days.coerceAtLeast(0)) {
            val d = addDays(today, i)
            val wd = weekday(d)
            sortRows(rows).filter { it.day == wd }.forEach { out += d to it }
        }
        return out
    }

    /** 반복 안 함 — 이번 주 날짜 항목(오늘 포함 7일 안, 요일이 같은 날). */
    fun datedItems(rows: List<TimeRow>, today: String): List<Pair<String, TimeRow>> =
        slots(rows, RepeatSpec(RepeatMode.NONE), today)

    /** 서버 payload 의 일정 칸들(lessonKind · schedule · repeatWeeks · endDate · weeksAhead · duration). */
    fun applyTo(o: JSONObject, rows: List<TimeRow>, spec: RepeatSpec, today: String) {
        val sorted = sortRows(rows)
        val schedule = JSONArray()
        if (spec.mode == RepeatMode.NONE) {
            o.put("lessonKind", "ONEDAY")
            datedItems(sorted, today).forEach { (date, r) ->
                schedule.put(JSONObject().put("date", date).put("startTime", r.start).put("endTime", r.end))
            }
        } else {
            o.put("lessonKind", "REGULAR")
            sorted.forEach { r -> schedule.put(JSONObject().put("dayOfWeek", r.day).put("startTime", r.start).put("endTime", r.end)) }
            when (val e = spec.end) {
                is RepeatEnd.Weeks -> o.put("repeatWeeks", e.weeks)
                is RepeatEnd.OnDate -> o.put("endDate", e.ymd)
                RepeatEnd.Never -> {
                    o.put("repeatWeeks", 0)
                    o.put("weeksAhead", AiLessonLimits.NEVER_WEEKS_AHEAD)
                }
            }
        }
        o.put("schedule", schedule)
        sorted.firstOrNull()?.let { o.put("duration", (minutes(it.end) - minutes(it.start)).coerceAtLeast(5)) }
    }
}

/** 1회 가격 검사 — 1만~100만원, 1,000원 단위. */
object AiLessonPrice {
    sealed interface Check {
        data object Empty : Check
        data class Ok(val won: Int) : Check
        data object Step : Check
        data object Range : Check
    }

    fun digits(raw: String): String = raw.filter { it.isDigit() }.trimStart('0').take(9)

    fun check(raw: String): Check {
        val d = digits(raw)
        if (d.isEmpty()) return Check.Empty
        val n = d.toLong()
        if (n < AiLessonLimits.PRICE_MIN || n > AiLessonLimits.PRICE_MAX) return Check.Range
        if (n % AiLessonLimits.PRICE_STEP != 0L) return Check.Step
        return Check.Ok(n.toInt())
    }

    /** "45000" → "45,000" */
    fun comma(raw: String): String {
        val d = digits(raw)
        return if (d.isEmpty()) "" else String.format(Locale.KOREA, "%,d", d.toLong())
    }

    /** 올릴 수 있는 값(원) — 건너뛰기·없음·잘못된 직접 입력은 null. */
    fun value(p: PriceChoice): Int? = when (p) {
        is PriceChoice.Preset -> p.won
        is PriceChoice.Custom -> (check(p.raw) as? Check.Ok)?.won
        else -> null
    }

    /** 다음 단계로 갈 수 있는 선택(건너뛰기 포함). */
    fun decided(p: PriceChoice): Boolean = p == PriceChoice.Skip || value(p) != null

    fun label(won: Int): String = String.format(Locale.KOREA, "%,d원", won)
}
