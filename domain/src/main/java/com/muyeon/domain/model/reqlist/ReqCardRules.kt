package com.muyeon.domain.model.reqlist

import java.time.Instant

/**
 * ★ 2026-12-18 요청 카드 · 상세 시트의 계산 — 글자는 화면(strings.xml)이 붙이고 여기서는 값만 낸다(시안 req-list-mock 의 dd · ago · NEW 규칙).
 */
object ReqCardRules {
    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR
    /** 올라온 지 이 시간 안이고 아직 안 보냈으면 NEW. */
    const val NEW_HOURS = 3

    sealed interface Age {
        data class Minutes(val n: Int) : Age
        data class Hours(val n: Int) : Age
        data class Days(val n: Int) : Age
    }

    fun millis(iso: String?): Long? = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    /**
     * ★ 12-18 마감까지 남은 날 — 채용 카드 마감 배지와 같은 규칙(한국 날짜끼리 뺀 날 수). 0 = 오늘 마감 · 음수 = 지남 · 모르면 null.
     *   마감(expiresAt)은 UTC 순간이라 한국 날짜로 바꿔서 센다(UTC 15시 넘으면 한국은 다음 날).
     */
    fun daysLeft(expiresAt: String?, now: Long): Long? {
        val end = millis(expiresAt) ?: return null
        val kst = java.time.ZoneId.of("Asia/Seoul")
        val endDay = Instant.ofEpochMilli(end).atZone(kst).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(kst).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(today, endDay)
    }

    /** ★ 12-18 마감 날짜(한국 날짜) — 상세 시트 '마감' 칸은 날짜만("6/14"). 카드에는 마감 배지를 넣지 않는다(급해 보여서). */
    fun endDate(expiresAt: String?): java.time.LocalDate? =
        millis(expiresAt)?.let { Instant.ofEpochMilli(it).atZone(java.time.ZoneId.of("Asia/Seoul")).toLocalDate() }

    /** 올라온 지 — 1시간 안 분 · 하루 안 시간 · 그 뒤 일(반올림, 최소 1). */
    fun age(createdAt: String?, now: Long): Age? {
        val at = millis(createdAt) ?: return null
        val ms = (now - at).coerceAtLeast(0)
        return when {
            ms < HOUR -> Age.Minutes((ms / 60_000L).toInt().coerceAtLeast(1))
            ms < DAY -> Age.Hours(Math.round(ms.toDouble() / HOUR).toInt().coerceIn(1, 23))
            else -> Age.Days(Math.round(ms.toDouble() / DAY).toInt().coerceAtLeast(1))
        }
    }

    /** NEW 배지 — 서버 newIds 이거나 3시간 안 · 아직 안 보냄(iOS ReqText.isNew 와 같다). */
    fun isNew(item: ReqListItem, now: Long, newIds: Set<Long> = emptySet()): Boolean {
        if (item.mySent) return false
        if (item.id in newIds) return true
        val at = millis(item.createdAt) ?: return false
        return now - at in 0 until NEW_HOURS * HOUR
    }

    /** 바로 시작(asap · 일주일 안). */
    fun startsSoon(item: ReqListItem): Boolean = item.whenCode == "asap" || item.whenCode == "week"

    /** 월~금 다섯 날이 모두면 '평일'로 줄인다. */
    fun isWeekdays(dayCodes: List<String>): Boolean = dayCodes.toSet() == setOf("mon", "tue", "wed", "thu", "fri")

    /** 숨긴 뒤 목록 — 이 요청만 또는 같은 회원의 요청 모두. 빠진 것도 함께 돌려준다(되돌리기). */
    fun hide(items: List<ReqListItem>, target: ReqListItem, mode: ReqHideMode): Pair<List<ReqListItem>, List<ReqListItem>> {
        val gone = items.filter { it.id == target.id || (mode == ReqHideMode.REQUESTER && target.requesterId != null && it.requesterId == target.requesterId) }
        val ids = gone.map { it.id }.toSet()
        return items.filterNot { it.id in ids } to gone
    }

    /** 되돌리기 — 빠졌던 요청을 원래 자리로(앞 목록 순서 그대로). */
    fun restore(current: List<ReqListItem>, before: List<ReqListItem>, gone: List<ReqListItem>): List<ReqListItem> {
        val goneIds = gone.map { it.id }.toSet()
        val keep = current.map { it.id }.toSet() + goneIds
        val ordered = before.filter { it.id in keep }
        val extra = current.filterNot { c -> ordered.any { it.id == c.id } }
        return ordered.map { o -> current.firstOrNull { it.id == o.id } ?: o } + extra
    }

    /** 보낸 뒤 — 그 카드만 보냄으로(목록 다시 부르지 않는다). */
    fun markSent(items: List<ReqListItem>, id: Long): List<ReqListItem> = items.map { if (it.id == id) it.copy(mySent = true) else it }
}

/**
 * ★ 2026-12-18 스크롤 접힘 — 아래로 12px 넘게 내리면 접고, 위로 12px 넘게 올리면 편다. 맨 위(24px 안)는 늘 편다(시안 rl-cmp).
 *   같은 방향으로 움직인 거리만 모은다(방향이 바뀌면 처음부터).
 */
class ReqCollapseTracker(private val threshold: Float = 12f, private val topZone: Float = 24f) {
    var collapsed: Boolean = false
        private set
    private var acc = 0f

    /** @param y 맨 위에서 내려온 거리(모르면 큰 값) · @param dy 이번에 내린 거리(+ 아래로). @return 바뀌었으면 true. */
    fun onScroll(y: Float, dy: Float): Boolean {
        val before = collapsed
        if (y < topZone) {
            collapsed = false; acc = 0f
            return before != collapsed
        }
        if (dy == 0f) return false
        acc = if ((acc > 0) == (dy > 0)) acc + dy else dy
        if (acc > threshold) collapsed = true else if (acc < -threshold) collapsed = false
        return before != collapsed
    }

    fun reset() { collapsed = false; acc = 0f }
}
