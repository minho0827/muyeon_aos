package com.muyeon.app.ui.resume

import com.muyeon.app.ui.entitlement.PaywallAction
import com.muyeon.app.ui.entitlement.PaywallKind
import com.muyeon.app.ui.entitlement.PaywallRouter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-16 채팅 인원 한도 — HTTP 403 본문과 소켓 ack 가 같은 시트로. */
class RecruitChatLimitPaywallTest {
    private val ent = JSONObject().put("metric", "RECRUIT_CHAT").put("allowed", false).put("reason", "LIMIT_REACHED")

    private fun route(e: RecruitChatLimitException) = PaywallRouter.fromError(RecruitChatLimitException.CODE, e.serverMessage, e.data, e.entitlement)

    @Test fun `HTTP 403 본문과 ack 가 같은 시트`() {
        val body = JSONObject().put("code", "RECRUIT_CHAT_LIMIT").put("message", "한도").put("data", JSONObject().put("limit", 3)).put("entitlement", ent)
        val ack = JSONObject().put("ok", false).put("code", "RECRUIT_CHAT_LIMIT").put("message", "한도").put("data", JSONObject().put("limit", 3)).put("entitlement", ent)
        val http = route(RecruitChatLimitException.from("한도", body))
        val socket = route(RecruitChatLimitException.fromAck("한도", ack.optJSONObject("data"), ack))
        assertEquals(http, socket)
        assertEquals(PaywallKind.CHAT_LIMIT, http?.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), http?.actions)
    }

    @Test fun `예전 ack(entitlement 없음)도 시트`() {
        val s = route(RecruitChatLimitException.fromAck(null, JSONObject().put("limit", 3), JSONObject().put("ok", false)))
        assertEquals(PaywallKind.CHAT_LIMIT, s?.kind)
        assertEquals(null, s?.message)
    }
}
