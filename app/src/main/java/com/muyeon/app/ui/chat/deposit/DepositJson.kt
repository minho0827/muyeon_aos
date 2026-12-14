package com.muyeon.app.ui.chat.deposit

import com.muyeon.domain.model.deposit.DepositCard
import com.muyeon.domain.model.deposit.DepositCardStatus
import com.muyeon.domain.model.deposit.DepositRefundPreview
import com.muyeon.domain.model.deposit.DepositRole
import com.muyeon.domain.model.deposit.RoomDeposit
import com.muyeon.domain.model.deposit.RoomDepositState
import org.json.JSONObject

/**
 * ★ 2026-12-14 채팅 쪽 JSON → 예약금 모델(채팅 REST 는 org.json — ChatApi 와 같은 방식).
 *  모양이 틀리면 null — 화면은 예약금 없이 예전처럼 그린다.
 */
object DepositJson {
    /** 방 상세 deposit. null·모양 틀림·역할 모름이면 null. */
    fun room(o: JSONObject?): RoomDeposit? {
        if (o == null) return null
        val role = DepositRole.of(o.str("myRole")) ?: return null
        return RoomDeposit(
            state = RoomDepositState.of(o.str("state")),
            depositId = o.int("depositId"),
            amount = o.int("amount"),
            lessonFee = o.int("lessonFee"),
            remainingAmount = o.int("remainingAmount"),
            myRole = role,
            canSet = o.optBoolean("canSet", false),
            canPay = o.optBoolean("canPay", false),
            canRequest = o.optBoolean("canRequest", false),
            canCancel = o.optBoolean("canCancel", false),
            refundPreview = o.optJSONObject("refundPreview")?.let { p ->
                DepositRefundPreview(p.optInt("refundAmount", 0), p.str("reason").orEmpty())
            },
            paidAt = o.str("paidAt"),
            scheduleId = o.int("scheduleId"),
            highlight = o.optBoolean("highlight", false),
            hint = o.str("hint")?.takeIf { it.isNotBlank() },
            choices = o.optJSONArray("choices")?.let { a -> (0 until a.length()).map { a.optInt(it) }.filter { it > 0 } } ?: emptyList(),
        )
    }

    /** DEPOSIT_REQUEST 메시지 content. */
    fun card(content: String?): DepositCard? {
        val o = runCatching { JSONObject(content.orEmpty()) }.getOrNull() ?: return null
        val id = o.int("depositId") ?: return null
        val amount = o.int("amount") ?: return null
        return DepositCard(id, amount, o.int("lessonFee"), o.int("remainingAmount"), DepositCardStatus.of(o.str("status")))
    }

    private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) optString(k) else null
    private fun JSONObject.int(k: String): Int? = if (has(k) && !isNull(k)) optInt(k) else null
}
