package com.muyeon.app.ui.points

import com.muyeon.domain.model.points.PointEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** 한국 시각(KST)으로 바꾼 날짜·시각 칸. */
data class PointsKstTime(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int)

/** 내역 달 묶음 — [year]·[month] 가 0 이면 시각을 읽지 못한 줄(머리 없이 맨 뒤). */
data class PointsMonthGroup(val year: Int, val month: Int, val entries: List<PointEntry>) {
    val key: String get() = "m$year-$month"
}

/**
 * ★ 2026-12-08 포인트 숫자·날짜 규칙 — 모두 순수 함수(단위 시험: PointsFormatTest).
 *   minSdk 24 라 java.time 대신 Calendar 로 ISO(UTC) → 한국 시각을 계산한다.
 */
object PointsFormat {
    val SEOUL: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

    /** 12340 → "12,340". */
    fun number(v: Long): String = NumberFormat.getIntegerInstance(Locale.KOREA).format(v)

    /** 10 → "+10", -500 → "-500", 0 → "0". */
    fun signed(v: Long): String = when {
        v > 0 -> "+" + number(v)
        v < 0 -> "-" + NumberFormat.getIntegerInstance(Locale.KOREA).format(BigDecimal.valueOf(v).abs())
        else -> "0"
    }

    /** 0.3 → "30", 0.125 → "12.5", 0.05 → "5". */
    fun percent(rate: Double): String =
        BigDecimal.valueOf(rate).multiply(BigDecimal(100)).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    private val ISO = Regex("""^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.\d+)?)?)?\s*(Z|[+-]\d{2}:?\d{2})?$""")

    /** ISO 문자열 → 밀리초(UTC). 시간대가 없으면 UTC 로 본다. 못 읽으면 null. */
    fun parseIsoMillis(iso: String?): Long? {
        val m = ISO.matchEntire(iso?.trim() ?: return null) ?: return null
        val g = m.groupValues
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
            clear()
            set(g[1].toInt(), g[2].toInt() - 1, g[3].toInt(), g[4].toIntOrNull() ?: 0, g[5].toIntOrNull() ?: 0, g[6].toIntOrNull() ?: 0)
        }
        val offsetMin = when (val z = g[7]) {
            "", "Z" -> 0
            else -> {
                val digits = z.substring(1).replace(":", "")
                val mins = digits.substring(0, 2).toInt() * 60 + digits.substring(2, 4).toInt()
                if (z[0] == '-') -mins else mins
            }
        }
        return cal.timeInMillis - offsetMin * 60_000L
    }

    fun kst(iso: String?): PointsKstTime? {
        val ms = parseIsoMillis(iso) ?: return null
        val c = Calendar.getInstance(SEOUL, Locale.KOREA).apply { timeInMillis = ms }
        return PointsKstTime(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE),
        )
    }

    /** 내역 줄 날짜 "12.8 09:05"(KST). 못 읽으면 원문 앞 10자. */
    fun rowDate(iso: String): String {
        val t = kst(iso) ?: return iso.take(10)
        return "${t.month}.${t.day} ${pad(t.hour)}:${pad(t.minute)}"
    }

    private fun pad(v: Int) = if (v < 10) "0$v" else v.toString()

    /** ★ 12-17 A안(S9) 소멸일 "27.06.16"(KST). 못 읽으면 null. */
    fun shortDate(iso: String?): String? {
        val t = kst(iso) ?: return null
        return "${pad(t.year % 100)}.${pad(t.month)}.${pad(t.day)}"
    }

    /** ★ 12-17 A안(C32) — 소멸 예정일이 지금부터 7일 안이면 그 포인트, 아니면 0. */
    fun expiringWithinWeek(soon: com.muyeon.domain.model.points.PointsExpiring?, nowMs: Long = System.currentTimeMillis()): Long {
        val ms = parseIsoMillis(soon?.dateIso) ?: return 0
        return if (ms - nowMs <= 7L * 24 * 3600 * 1000) soon!!.amount else 0
    }

    /**
     * 달별 묶음(KST) — 서버 순서(최신 먼저)를 지키고, 같은 달이 떨어져 와도 한 묶음으로 모은다(목록 key 중복 막기).
     */
    fun groupByMonth(items: List<PointEntry>): List<PointsMonthGroup> {
        val groups = LinkedHashMap<Pair<Int, Int>, MutableList<PointEntry>>()
        items.forEach { e ->
            val t = kst(e.createdAtIso)
            groups.getOrPut((t?.year ?: 0) to (t?.month ?: 0)) { ArrayList() }.add(e)
        }
        val out = groups.map { (k, v) -> PointsMonthGroup(k.first, k.second, v) }
        // 시각을 못 읽은 줄은 맨 뒤.
        return out.filter { it.year != 0 } + out.filter { it.year == 0 }
    }
}
