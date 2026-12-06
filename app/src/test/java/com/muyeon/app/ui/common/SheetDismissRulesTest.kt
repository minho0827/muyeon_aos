package com.muyeon.app.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-06 바깥 누르기로 시트가 안 닫히던 문제 — 제자리 요청은 닫고, 조금 끌다 놓은 것은 되돌린다. */
class SheetDismissRulesTest {
    private val d = 3f

    @Test
    fun `제자리 요청(바깥 누르기)은 닫는다`() {
        assertTrue(SheetDismissRules.isAtRest(0f, d))
        assertTrue(SheetDismissRules.isAtRest(2.9f, d))
    }

    @Test
    fun `조금 끌다 놓으면 제자리 아님 - 30% 기준으로 되돌린다`() {
        assertFalse(SheetDismissRules.isAtRest(30f, d))
        assertFalse(SheetDismissRules.shouldDismiss(moved = 100f, height = 1000f, velocityDp = 100f))
        assertTrue(SheetDismissRules.shouldDismiss(moved = 301f, height = 1000f, velocityDp = 0f))
        assertTrue(SheetDismissRules.shouldDismiss(moved = 10f, height = 1000f, velocityDp = 701f))
    }
}
