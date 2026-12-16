package com.muyeon.app.ui.benefits

import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitsInfo

/** 스타일 탭 위 바 포인트 칩 — [claimable] > 0 이면 "{claimable}P 받기", 아니면 "{balance}P". */
data class BenefitsChip(val claimable: Long, val balance: Long)

/**
 * ★ 2026-12-08 혜택 규칙 — 모두 순수 함수(단위 시험: BenefitsRulesTest).
 */
object BenefitsRules {
    /** 스타일 글 보기 이벤트 줄. */
    fun styleEvent(info: BenefitsInfo?): BenefitEvent? = info?.events?.firstOrNull { it.code == BenefitEvent.CODE_STYLE_VIEW }

    /** 위 바 칩 — 켜짐 · 적립 켜짐 · 스타일 이벤트 줄이 있을 때만. */
    fun styleChip(info: BenefitsInfo?): BenefitsChip? {
        if (info == null || !info.enabled || !info.earn) return null
        val e = styleEvent(info) ?: return null
        return BenefitsChip(e.claimable, info.balance)
    }

    /** 오늘 진행 막대 0~1 — 하루 한도가 없으면 0. */
    /** ★ 12-16 출석 도장 7칸. */
    const val STAMP_DAYS = 7

    /** 찍힌 도장 수 — 연속 일수를 7일 단위로(7일 다음 날은 1칸부터). */
    fun stampsFilled(a: com.muyeon.domain.model.points.BenefitAttendance): Int =
        if (a.streak <= 0) 0 else ((a.streak - 1) % STAMP_DAYS) + 1

    /** 연속 주기마다 배수(지금 3일마다 2배 — 3·6일째). 주기 · 배수는 관리자 값(GET /points/costs settings). */
    fun isDoubleDay(day: Int, every: Int = com.muyeon.app.ui.points.PointCosts.now.streakDays): Boolean = every > 0 && day > 0 && day % every == 0

    /** 미션 묶음 화면 순서대로 — 비어 있는 묶음은 뺀다. */
    fun groups(info: BenefitsInfo): List<Pair<com.muyeon.domain.model.points.MissionGroup, List<com.muyeon.domain.model.points.BenefitMission>>> {
        // 출석·뽑기는 위 카드로 따로 그린다(카드가 있을 때 목록에서 뺀다).
        val hidden = buildSet {
            if (info.attendance != null) add(CODE_ATTENDANCE)
            if (info.draw != null) add(CODE_DRAW)
        }
        val list = info.missions.filter { it.code !in hidden }
        return com.muyeon.domain.model.points.MissionGroup.entries.mapNotNull { g -> list.filter { it.group == g }.takeIf { it.isNotEmpty() }?.let { g to it } }
    }

    const val CODE_ATTENDANCE = "attendance"
    const val CODE_DRAW = "draw"

    /**
     * ★ 12-17 이동 팝업 제목용 — 하던 일 이름(기능 이름) → 쓰던 것 이름. "견적 보내기" → "견적서".
     *   모르는 이름은 그대로.
     */
    fun docNoun(label: String): String = when (label.trim()) {
        "견적 보내기" -> "견적서"
        "공고 올리기", "공고 끌어올리기" -> "공고"
        "레슨 요청", "구인 알림", "재알림" -> "레슨 요청"
        "이력서 열람" -> "이력서"
        "대타 긴급 발송" -> "대타 공고"
        "AI 글 만들기" -> "AI 글"
        "AI 이미지 만들기" -> "AI 이미지"
        else -> label.trim()
    }

    /** ★ 12-17 출석 기본 포인트(3일 연속 날은 2배라 반으로) — "3일 연속 20P" 표시용. */
    fun attendBase(a: com.muyeon.domain.model.points.BenefitAttendance): Long {
        val day = if (a.checkedToday) stampsFilled(a) else (stampsFilled(a) % STAMP_DAYS) + 1
        val t = com.muyeon.app.ui.points.PointCosts.now
        return if (isDoubleDay(day, t.streakDays) && t.streakBonus > 1) a.todayAmount / t.streakBonus else a.todayAmount
    }

    /** 한국어 조사 '로/으로' — 받침이 없거나 ㄹ 받침이면 '로'. */
    fun withRo(word: String): String {
        val last = word.trim().lastOrNull() ?: return word
        if (last !in '가'..'힣') return word + "로"
        val jong = (last - '가') % 28
        return word.trim() + if (jong == 0 || jong == 8) "로" else "으로"
    }

    fun todayRatio(e: BenefitEvent): Float =
        if (e.dailyCap <= 0) 0f else (e.todayTotal.toFloat() / e.dailyCap.toFloat()).coerceIn(0f, 1f)
}
