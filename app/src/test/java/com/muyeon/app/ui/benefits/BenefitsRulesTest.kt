package com.muyeon.app.ui.benefits

import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 혜택 규칙 · 진입점 값(BenefitsAccess). 포인트는 늘 켜짐 — 칩은 스타일 이벤트 줄로만 정한다. */
class BenefitsRulesTest {
    @Test fun style_chip_needs_only_style_event() {
        assertNull(BenefitsRules.styleChip(null))
        assertNull(BenefitsRules.styleChip(BenefitsInfo(balance = 1240)))
        assertNull(BenefitsRules.styleChip(BenefitsInfo(events = listOf(event(code = "other")))))
        assertEquals(BenefitsChip(0, 1240), BenefitsRules.styleChip(BenefitsInfo(balance = 1240, events = listOf(event()))))
        assertEquals(
            BenefitsChip(30, 1240),
            BenefitsRules.styleChip(BenefitsInfo(balance = 1240, events = listOf(event(state = BenefitState.CLAIM, claimable = 30)))),
        )
    }

    @Test fun today_ratio_is_clamped() {
        assertEquals(0.3f, BenefitsRules.todayRatio(event()), 0.0001f)
        assertEquals(0f, BenefitsRules.todayRatio(event().copy(dailyCap = 0)), 0f)
        assertEquals(1f, BenefitsRules.todayRatio(event().copy(todayTotal = 500)), 0f)
    }

    @Test fun logged_out_clears_and_never_calls() = runTest {
        val repo = FakeBenefitsRepo()
        val tokens = FakeTokens()
        val access = BenefitsAccess(repo, tokens)
        access.refreshBenefits()
        assertTrue(access.benefits.value != null)
        assertEquals(1, repo.benefitsCalls)
        tokens.token = null
        access.refreshBenefits()
        assertNull(access.benefits.value)
        assertEquals(1, repo.benefitsCalls)
    }

    @Test fun other_account_drops_value() = runTest {
        val tokens = FakeTokens()
        val access = BenefitsAccess(FakeBenefitsRepo(), tokens)
        access.refreshBenefits()
        assertEquals(1240L, access.benefits.value?.balance)
        tokens.id = 8
        access.putBalance(10)
        assertNull(access.benefits.value)
    }
}
