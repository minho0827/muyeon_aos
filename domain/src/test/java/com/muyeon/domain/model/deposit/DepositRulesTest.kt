package com.muyeon.domain.model.deposit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-14 서버 lesson-deposit.rules.ts(splitFee · validatePayoutAccount)와 같은 결과. */
class DepositRulesTest {
    @Test fun `정산 예정은 수수료를 원 단위 버림한 나머지`() {
        assertEquals(17000, DepositRules.netAmount(20000, 0.15))
        assertEquals(3000, DepositRules.platformFee(20000, 0.15))
        assertEquals(8500, DepositRules.netAmount(10000, 0.15))
        // 1원 단위 버림 — 33333 × 0.15 = 4999.95 → 4999
        assertEquals(4999, DepositRules.platformFee(33333, 0.15))
        assertEquals(10000, DepositRules.netAmount(10000, 0.0))
        assertEquals(0, DepositRules.netAmount(10000, 5.0))
    }

    @Test fun `레슨 날 받을 금액은 레슨비가 있을 때만`() {
        assertEquals(30000, DepositRules.remaining(50000, 20000))
        assertEquals(0, DepositRules.remaining(10000, 20000))
        assertNull(DepositRules.remaining(null, 20000))
    }

    @Test fun `계좌 입력 검사`() {
        val kb = DepositRules.bankOf("004")
        assertTrue(DepositRules.payoutInputValid(kb, "123-456-7890", "홍길동"))
        assertFalse("은행 없음", DepositRules.payoutInputValid(null, "1234567890", "홍길동"))
        assertFalse("짧은 번호", DepositRules.payoutInputValid(kb, "1234567", "홍길동"))
        assertFalse("문자 섞임", DepositRules.payoutInputValid(kb, "12345678a", "홍길동"))
        assertFalse("예금주 없음", DepositRules.payoutInputValid(kb, "1234567890", "  "))
        assertEquals("1234567890", DepositRules.accountDigits("123-456 7890"))
    }

    @Test fun `모르는 상태 값은 안전한 쪽`() {
        assertEquals(RoomDepositState.UNAVAILABLE, RoomDepositState.of("WHAT"))
        assertEquals(DepositCardStatus.UNKNOWN, DepositCardStatus.of(null))
        assertEquals(SettlementStatus.UNKNOWN, SettlementStatus.of("x"))
        assertNull(DepositRole.of("ADMIN"))
    }

    @Test fun `은행 코드는 서버 검사(2~4자리 숫자)에 맞다`() {
        assertTrue(DepositRules.BANKS.all { Regex("^\\d{2,4}$").matches(it.code) && it.name.length <= 30 })
        assertEquals(DepositRules.BANKS.size, DepositRules.BANKS.map { it.code }.toSet().size)
    }
}
