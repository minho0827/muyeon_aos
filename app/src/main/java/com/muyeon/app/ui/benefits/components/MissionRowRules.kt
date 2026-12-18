package com.muyeon.app.ui.benefits.components

import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.MissionGroup
import com.muyeon.domain.model.points.MissionState

/**
 * ★ 2026-12-18 미션 줄 오른쪽 모양 · 보조 글 — 순수 함수(단위 시험: MissionRowRulesTest).
 *   SNS 인증(1안): 확인 중 = "관리자 확인 중" 칩(누를 수 없음) · 반려 = [다시 올리기] + "반려 · 까닭".
 */
object MissionRowRules {
    enum class Action {
        /** [참여] */
        GO,
        /** [다시 올리기] — SNS 반려 */
        RETRY,
        /** [nP 받기] */
        CLAIM,
        /** "12.23 적립 예정" */
        WAITING_DATE,
        /** "확인 중" */
        WAITING,
        /** "관리자 확인 중" — SNS 인증 확인 중 */
        REVIEWING,
        DONE,
        UNAVAILABLE,
    }

    /** [hasDate] = waitingUntil 을 읽을 수 있나. */
    fun action(m: BenefitMission, hasDate: Boolean): Action = when (m.state) {
        MissionState.GO -> if (m.isRejected) Action.RETRY else Action.GO
        MissionState.CLAIM -> Action.CLAIM
        MissionState.WAITING -> when {
            m.isSns -> Action.REVIEWING
            // 레슨 미션은 등록 즉시 적립(12-16 결정)이라 날짜 대신 "확인 중".
            hasDate && m.group != MissionGroup.LESSON -> Action.WAITING_DATE
            else -> Action.WAITING
        }
        MissionState.DONE -> Action.DONE
        MissionState.UNAVAILABLE -> Action.UNAVAILABLE
    }

    /** 둘째 줄 보조 글 — 반려면 "반려 · 까닭"(까닭 없으면 "반려"), 아니면 서버 subtitle. */
    fun subtitle(m: BenefitMission, rejectedLabel: String): String? =
        if (m.isRejected) m.rejectedNote?.let { "$rejectedLabel · $it" } ?: rejectedLabel else m.subtitle
}
