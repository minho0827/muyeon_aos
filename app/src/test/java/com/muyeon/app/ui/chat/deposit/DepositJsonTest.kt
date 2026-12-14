package com.muyeon.app.ui.chat.deposit

import com.muyeon.domain.model.deposit.DepositCardStatus
import com.muyeon.domain.model.deposit.DepositRole
import com.muyeon.domain.model.deposit.RoomDepositState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DepositJsonTest {
    @Test fun `방 deposit 읽기`() {
        val d = DepositJson.room(JSONObject("""
            {"state":"REQUESTED","depositId":3,"amount":20000,"lessonFee":50000,"remainingAmount":30000,"myRole":"STUDENT",
             "canSet":false,"canPay":true,"canRequest":false,"canCancel":false,"refundPreview":null,"paidAt":null,"scheduleId":null,
             "highlight":true,"hint":"예약금을 결제하면 레슨이 확정되고 휴대폰 번호가 공개돼요.","choices":[]}
        """.trimIndent()))!!
        assertEquals(RoomDepositState.REQUESTED, d.state)
        assertEquals(DepositRole.STUDENT, d.myRole)
        assertEquals(20000, d.amount)
        assertTrue(d.canPay && d.highlight)
        assertNull(d.refundPreview)
    }

    @Test fun `null·역할 모름은 null`() {
        assertNull(DepositJson.room(null))
        assertNull(DepositJson.room(JSONObject("""{"state":"NONE"}""")))
    }

    @Test fun `카드 content 읽기`() {
        val c = DepositJson.card("""{"depositId":3,"amount":20000,"lessonFee":null,"remainingAmount":null,"status":"PAID"}""")!!
        assertEquals(DepositCardStatus.PAID, c.status)
        assertNull(c.lessonFee)
        assertNull(DepositJson.card("예약금 요청"))
        assertNull(DepositJson.card("""{"amount":1}"""))
    }
}
