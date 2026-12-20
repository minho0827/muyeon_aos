package com.muyeon.app.ui.points.welcome

import org.json.JSONObject

/**
 * ★ 2026-12-20 B안 가입 축하 시트 — GET /points/signup-welcome { show, amount, balance, quoteCost }.
 *  show 판정(가입 적립 있음 · 아직 안 봄 · 포인트 켜짐)은 서버가 한다. 앱은 show 일 때 한 번 띄우고 POST …/seen.
 */
data class SignupWelcome(val show: Boolean, val amount: Long, val balance: Long, val quoteCost: Long) {
    companion object {
        /** 모양이 다르거나 읽지 못하면 null(띄우지 않는다). */
        fun parse(text: String?): SignupWelcome? {
            val o = runCatching { JSONObject(text.orEmpty()) }.getOrNull() ?: return null
            // 공통 감싸기({ data: {...} })여도 읽는다.
            val d = o.optJSONObject("data")?.takeIf { it.has("show") } ?: o
            if (!d.has("show")) return null
            return SignupWelcome(
                show = d.optBoolean("show", false),
                amount = d.optLong("amount", 0).coerceAtLeast(0),
                balance = d.optLong("balance", 0).coerceAtLeast(0),
                quoteCost = d.optLong("quoteCost", 0).coerceAtLeast(0),
            )
        }

        /** 띄울 값이 있나 — show 이고 받은 포인트가 있을 때만. */
        fun shows(w: SignupWelcome?): Boolean = w != null && w.show && w.amount > 0

        /** "견적 보내기 · nP" 줄 — 견적 값이 있고 견적을 보내는 강사·무용수일 때만. */
        fun showsQuoteRow(quoteCost: Long, activeType: String?): Boolean =
            quoteCost > 0 && activeType in QUOTE_SENDERS

        private val QUOTE_SENDERS = setOf("TEACHER", "DANCER")
    }
}
