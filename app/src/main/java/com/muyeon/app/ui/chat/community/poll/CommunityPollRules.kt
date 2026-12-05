package com.muyeon.app.ui.chat.community.poll

/**
 * ★ 2026-12-05 투표 순수 계산(PACERA ChatPollLogic) — 비율·남은 시간·주 버튼·고르기·방송 합치기. 화면은 결과만 그린다(시험 대상).
 */
object CommunityPollRules {
    const val QUESTION_MAX = 100
    const val OPTIONS_MIN = 2
    const val OPTIONS_MAX = 20
    const val OPTION_TEXT_MAX = 100
    /** 카드에 보일 항목 수(나머지는 "외 N개"). */
    const val CARD_SHOWN = 5

    /** 전체 표 수(복수 선택이면 투표한 사람 수보다 많을 수 있다). */
    fun totalVotes(p: CommunityPoll): Int = p.options.sumOf { it.voteCount }

    /** 항목 비율(%) — 분모는 전체 표 수. */
    fun percent(count: Int, totalVotes: Int): Int =
        if (totalVotes <= 0) 0 else Math.round(count * 100.0 / totalVotes).toInt()

    enum class Primary { VOTE, REVOTE, CLOSED }

    /** 아래 큰 버튼 — 마감 = 꺼짐, 이미 투표했고 고치는 중이 아니면 [다시 투표하기], 그 밖은 [투표하기]. */
    fun primary(p: CommunityPoll, editing: Boolean): Primary = when {
        p.closed -> Primary.CLOSED
        p.hasVoted && !editing -> Primary.REVOTE
        else -> Primary.VOTE
    }

    /** 고를 수 있나 — 마감 전이고 (아직 안 했거나 고치는 중). */
    fun canPick(p: CommunityPoll, editing: Boolean): Boolean = !p.closed && (!p.hasVoted || editing)

    /** 결과(비율 막대)를 보일까 — 투표했거나 마감. */
    fun showsResult(p: CommunityPoll): Boolean = p.hasVoted || p.closed

    /** 항목 누름 — 여러 개면 켜고 끄기, 하나면 그것만(다시 누르면 비움). */
    fun toggle(picked: Set<Int>, id: Int, multiple: Boolean): Set<Int> = when {
        multiple -> if (id in picked) picked - id else picked + id
        picked == setOf(id) -> emptySet()
        else -> setOf(id)
    }

    /** 항목 추가 가능 — 허용 + 마감 전. */
    fun canAddOption(p: CommunityPoll): Boolean = p.allowAdd && !p.closed

    /**
     * 방송(poll-updated)으로 온 새 집계에 내 표를 지켜 붙인다 — 방송은 myOptionIds 가 비어 온다.
     *  없어진 항목의 표는 뺀다.
     */
    fun mergeBroadcast(current: CommunityPoll?, incoming: CommunityPoll): CommunityPoll {
        val keep = current?.myOptionIds.orEmpty().filter { id -> incoming.options.any { it.id == id } }
        return incoming.copy(
            myOptionIds = keep,
            // 방송에는 보는 사람 기준 값이 없을 수 있다 — 가진 값을 지킨다.
            canClose = current?.canClose ?: incoming.canClose,
        )
    }

    sealed interface Remaining {
        data class Days(val n: Int) : Remaining
        data class Hours(val n: Int) : Remaining
        data class Minutes(val n: Int) : Remaining
    }

    /** 남은 시간 → N일 / N시간 / N분(올림). 지났으면 null. */
    fun remaining(endMs: Long, nowMs: Long): Remaining? {
        val s = (endMs - nowMs) / 1000.0
        if (s <= 0) return null
        if (s >= 86_400) return Remaining.Days((s / 86_400).toInt())
        if (s >= 3_600) return Remaining.Hours((s / 3_600).toInt())
        return Remaining.Minutes(maxOf(1, Math.ceil(s / 60).toInt()))
    }

    /** 마감 고르기 범위 — 지금부터 31일 뒤까지(서버 한도). */
    const val END_MAX_DAYS = 31
}

/** 날짜 글 ↔ 날(현지 자정). minSdk 24 라 java.time 대신 Calendar. */
object CommunityPollDates {
    /** "YYYY-MM-DD" → 그날 0시. 틀린 글이면 null. */
    fun parseDay(key: String?): java.util.Date? {
        val p = key?.takeIf { it.length == 10 }?.split('-')?.mapNotNull { it.toIntOrNull() } ?: return null
        if (p.size != 3 || p[1] !in 1..12 || p[2] !in 1..31) return null
        return java.util.Calendar.getInstance().apply { clear(); set(p[0], p[1] - 1, p[2]) }.time
    }

    fun dayKey(ms: Long): String {
        val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
    }

    /** ISO(UTC, 밀리초) — 서버 endsAt. */
    fun iso(ms: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(ms))

    /** 기본 마감 — 이틀 뒤 오후 6시 30분(PACERA 기본값). */
    fun defaultEnd(nowMs: Long): Long = java.util.Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(java.util.Calendar.DAY_OF_MONTH, 2)
        set(java.util.Calendar.HOUR_OF_DAY, 18); set(java.util.Calendar.MINUTE, 30); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
}
