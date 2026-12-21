package com.muyeon.app.ui.account

import com.muyeon.domain.model.account.WithdrawalInfo
import com.muyeon.domain.model.account.WithdrawalNotice
import com.muyeon.domain.model.account.WithdrawalPoints
import com.muyeon.domain.usecase.account.WithdrawUseCase
import com.muyeon.network.interceptor.SessionHeadersInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-21 탈퇴 포인트 소멸 동의 — 서버 requiredAgreements 따르기 · 옛 서버 규칙 · 앱 기능 헤더. */
class WithdrawPointsAgreementTest {
    private fun info(required: List<String>?, autoCancel: Boolean = false, points: WithdrawalPoints? = null) = WithdrawalInfo(
        nickname = "회원", requiresPassword = true, confirmText = "", provider = null, retentionMonths = 3, rejoinableFrom = null,
        blockers = emptyList(), warnings = emptyList(),
        autoCancel = if (autoCancel) listOf(WithdrawalNotice("QUOTE", "진행 중인 견적", null, null)) else emptyList(),
        summary = emptyMap(), reasonGroups = emptyList(), points = points, requiredAgreements = required,
    )

    @Test fun `서버가 준 동의 키를 그대로 따른다`() {
        val keys = listOf("dataDeleted", "retention", "rejoinBlocked", "pointsForfeit")
        assertEquals(keys, WithdrawUseCase.agreementKeys(info(keys, points = WithdrawalPoints(1500, 1000, 500))))
    }

    @Test fun `옛 서버는 기본 3개와 자동 취소`() {
        assertEquals(WithdrawUseCase.AGREEMENTS, WithdrawUseCase.agreementKeys(info(null)))
        assertEquals(WithdrawUseCase.AGREEMENTS + "autoCancel", WithdrawUseCase.agreementKeys(info(null, autoCancel = true)))
    }

    @Test fun `포인트 동의가 빠지면 진행 버튼이 잠긴다`() {
        val i = info(listOf("dataDeleted", "retention", "rejoinBlocked", "pointsForfeit"))
        val s = WithdrawUiState(info = i, isLoading = false, checked = setOf("dataDeleted", "retention", "rejoinBlocked"))
        assertFalse(s.canProceed)
        assertTrue(s.copy(checked = s.checked + "pointsForfeit").canProceed)
    }

    @Test fun `포인트 표기는 천 단위 쉼표와 P`() {
        assertEquals("1,500P", formatWithdrawPoints(1500))
        assertEquals("0P", formatWithdrawPoints(0))
    }

    @Test fun `기능 헤더는 있던 값 뒤에 붙이고 겹치지 않는다`() {
        assertEquals("withdraw-points", SessionHeadersInterceptor.mergeCaps(null))
        assertEquals("other,withdraw-points", SessionHeadersInterceptor.mergeCaps("other"))
        assertEquals("withdraw-points,other", SessionHeadersInterceptor.mergeCaps("withdraw-points, other"))
    }
}
