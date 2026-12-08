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
    fun todayRatio(e: BenefitEvent): Float =
        if (e.dailyCap <= 0) 0f else (e.todayTotal.toFloat() / e.dailyCap.toFloat()).coerceIn(0f, 1f)
}
