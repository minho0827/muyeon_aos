package com.muyeon.app.ui.quote.gate

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.jStrings
import com.muyeon.app.ui.quote.ApiMessageException
import org.json.JSONObject

/**
 * ★ 2026-12-10 견적을 보내기 전 프로필 확인 결과 — GET /quotes/respond-gate, POST /quotes/:id/responses 403 의 data.
 * @param role 작성할 프로필(TEACHER|DANCER). 모르면 null → 지금 활동 유형.
 * @param missing 남은 항목(희망 근무 지역·학력 …).
 * @param resumeId 이어서 쓸 이력서 — null 이면 새로 작성.
 */
data class QuoteRespondGate(val allowed: Boolean, val role: String?, val missing: List<String>, val resumeId: Int?) {
    companion object {
        const val PROFILE_REQUIRED = "PROFILE_REQUIRED"

        /** 막는 것은 서버가 allowed:false 라고 분명히 말했을 때뿐 — 모양이 다르면 통과(전송 때 서버가 다시 막는다). */
        fun from(text: String): QuoteRespondGate? =
            runCatching { JSONObject(text) }.getOrNull()?.let { of(allowed = it.opt("allowed") != false, o = it) }

        /** 전송이 프로필 미작성으로 막혔으면 그 내용, 다른 실패면 null. */
        fun of(e: Throwable): QuoteRespondGate? = when (e) {
            is ApiMessageError -> blocked(e.code, e.data)
            is ApiMessageException -> blocked(e.code, e.data)
            else -> null
        }

        private fun blocked(code: String?, data: JSONObject?): QuoteRespondGate? =
            if (code == PROFILE_REQUIRED) of(allowed = false, o = data ?: JSONObject()) else null

        private fun of(allowed: Boolean, o: JSONObject) =
            QuoteRespondGate(allowed, o.jStr("role"), o.jStrings("missing"), o.jInt("resumeId")?.takeIf { it > 0 })
    }
}
