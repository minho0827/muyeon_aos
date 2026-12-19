package com.muyeon.app.ui.quote

import org.json.JSONObject

/**
 * ★ 2026-12-19 "강사를 찾고 계신가요?" 안내를 보일지 — 확정 규칙(iOS 와 같다).
 *   - 강사 지정 요청(프로필에서 들어옴)은 늘 안 보임.
 *   - 비로그인: 기기당 한 번(quote_intro_seen_guest).
 *   - 로그인: 서버 quoteIntroDue(기준일 뒤 가입 + 레슨 요청 0건 + 안 봄)를 따른다. 이 기기에서 이 계정으로 닫았으면 안 보임.
 *     읽기 실패면 안 보임(괜히 다시 띄우지 않게). 예전 서버(칸 없음)는 예전 기기 기록.
 */
object QuoteIntroRule {
    const val FLAG_KEY = "quoteIntroSeen"

    enum class Answer { DUE, NOT_DUE, NO_FIELD, FAILED }

    /** GET /auth/me/ui-flags 원문 → 답. */
    fun parse(raw: String?): Answer {
        if (raw == null) return Answer.FAILED
        val o = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrNull() ?: return Answer.FAILED
        if (!o.has("quoteIntroDue") || o.isNull("quoteIntroDue")) return Answer.NO_FIELD
        return if (o.optBoolean("quoteIntroDue", false)) Answer.DUE else Answer.NOT_DUE
    }

    fun shouldShow(
        targeted: Boolean,
        loggedIn: Boolean,
        answer: Answer,
        accountSeenLocal: Boolean,
        guestSeen: Boolean,
        legacySeen: Boolean,
    ): Boolean = when {
        targeted -> false
        !loggedIn -> !(guestSeen || legacySeen)
        accountSeenLocal -> false
        else -> when (answer) {
            Answer.DUE -> true
            Answer.NOT_DUE, Answer.FAILED -> false
            Answer.NO_FIELD -> !legacySeen
        }
    }
}
