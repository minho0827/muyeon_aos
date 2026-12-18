package com.muyeon.app.ui.resume

import com.muyeon.app.ui.entitlement.EntitlementStore
import com.muyeon.app.ui.entitlement.PaywallRouter
import com.muyeon.app.ui.entitlement.PaywallSheet
import org.json.JSONObject

/**
 * 학원원장·공연팀이 이번 달 새 강사·무용수에게 먼저 채팅할 수 있는 인원을 다 썼을 때(403 RECRUIT_CHAT_LIMIT) — 본문 그대로 싣는다.
 *  서버: POST /chat/rooms/direct → { code, message, data, entitlement } (서버 공통 에러 모양).
 *  ★ 11-07 채팅방 소켓 send-message ack 도 같은 코드로 거절한다: { ok:false, code, message, data, entitlement } → [fromAck].
 *  ★ 2026-12-16 어떤 안내를 띄울지는 EntitlementStore.paywallFor(→ PaywallRouter)가 정한다(HTTP 403 과 ack 가 같은 길).
 */
class RecruitChatLimitException(
    val serverMessage: String?,
    val data: JSONObject?,
    val entitlement: JSONObject?,
) : Exception(serverMessage ?: CODE) {
    companion object {
        const val CODE = PaywallRouter.RECRUIT_CHAT_LIMIT

        /** HTTP 403 본문. */
        fun from(message: String?, body: JSONObject?) =
            RecruitChatLimitException(message, body?.optJSONObject("data"), body?.optJSONObject("entitlement"))

        /** 소켓 send-message 거절 ack — entitlement 는 ack 바깥에 붙는다. */
        fun fromAck(message: String?, data: JSONObject?, ack: JSONObject? = null) =
            RecruitChatLimitException(message, data, ack?.optJSONObject("entitlement"))
    }
}

/** ★ 2026-12-16 채팅 인원 한도 → 안내 시트(값도 다시 받는다). */
fun EntitlementStore.paywallFor(e: RecruitChatLimitException): PaywallSheet? =
    paywallFor(RecruitChatLimitException.CODE, e.serverMessage, e.data, e.entitlement)
