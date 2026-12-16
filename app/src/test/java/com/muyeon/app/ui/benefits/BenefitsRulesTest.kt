package com.muyeon.app.ui.benefits

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.PointsSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 혜택 규칙 · 진입점 값(BenefitsAccess). */
class BenefitsRulesTest {
    @Test fun style_chip_needs_enabled_earn_and_style_event() {
        assertNull(BenefitsRules.styleChip(null))
        assertNull(BenefitsRules.styleChip(BenefitsInfo(false, earn = true, events = listOf(event()))))
        assertNull(BenefitsRules.styleChip(BenefitsInfo(true, earn = false, events = listOf(event()))))
        assertNull(BenefitsRules.styleChip(BenefitsInfo(true, earn = true, events = listOf(event(code = "other")))))
        assertEquals(BenefitsChip(0, 1240), BenefitsRules.styleChip(BenefitsInfo(true, earn = true, balance = 1240, events = listOf(event()))))
        assertEquals(
            BenefitsChip(30, 1240),
            BenefitsRules.styleChip(BenefitsInfo(true, earn = true, balance = 1240, events = listOf(event(state = BenefitState.CLAIM, claimable = 30)))),
        )
    }

    @Test fun today_ratio_is_clamped() {
        assertEquals(0.3f, BenefitsRules.todayRatio(event()), 0.0001f)
        assertEquals(0f, BenefitsRules.todayRatio(event().copy(dailyCap = 0)), 0f)
        assertEquals(1f, BenefitsRules.todayRatio(event().copy(todayTotal = 500)), 0f)
    }

    @Test fun earn_on_fetches_me_once_per_account() = runTest {
        val points = FakePointsRepo(ApiResult.Error(RuntimeException()))
        val tokens = FakeTokens()
        val access = BenefitsAccess(points, FakeBenefitsRepo(), tokens)
        assertFalse(access.earnOn())
        assertFalse(access.earnOn())
        assertEquals(1, points.meCalls)
        // 다른 계정이면 다시 한 번
        tokens.id = 8
        points.summary = ApiResult.Success(PointsSummary(true, earn = true))
        assertTrue(access.earnOn())
        assertTrue(access.earnOn())
        assertEquals(2, points.meCalls)
    }

    @Test fun logged_out_clears_and_never_calls() = runTest {
        val points = FakePointsRepo()
        val tokens = FakeTokens()
        val access = BenefitsAccess(points, FakeBenefitsRepo(), tokens)
        access.refreshBenefits()
        assertTrue(access.benefits.value != null)
        tokens.token = null
        access.refreshBenefits()
        assertNull(access.benefits.value)
        assertFalse(access.earnOn())
        assertEquals(0, points.meCalls)
    }

    @Test fun earn_on_uses_benefits_value_without_fetch() = runTest {
        val points = FakePointsRepo()
        val access = BenefitsAccess(points, FakeBenefitsRepo(), FakeTokens())
        access.refreshBenefits()
        assertTrue(access.earnOn())
        assertEquals(0, points.meCalls)
    }
}

/** ★ 12-17 A안 — 이동 팝업 이름 · 출석 기본 포인트 · 7일 안 소멸. */
class BenefitsRulesATest {
    @org.junit.Test fun docNoun_기능이름을_쓰던것이름으로() {
        org.junit.Assert.assertEquals("견적서", com.muyeon.app.ui.benefits.BenefitsRules.docNoun("견적 보내기"))
        org.junit.Assert.assertEquals("공고", com.muyeon.app.ui.benefits.BenefitsRules.docNoun("공고 끌어올리기"))
        org.junit.Assert.assertEquals("모르는 일", com.muyeon.app.ui.benefits.BenefitsRules.docNoun("모르는 일"))
    }

    @org.junit.Test fun attendBase_2배날은_반() {
        val r = com.muyeon.app.ui.benefits.BenefitsRules
        org.junit.Assert.assertEquals(10L, r.attendBase(com.muyeon.domain.model.points.BenefitAttendance(false, 2, 20)))
        org.junit.Assert.assertEquals(10L, r.attendBase(com.muyeon.domain.model.points.BenefitAttendance(false, 0, 10)))
        org.junit.Assert.assertEquals(10L, r.attendBase(com.muyeon.domain.model.points.BenefitAttendance(true, 3, 20)))
    }

    @org.junit.Test fun expiringWithinWeek() {
        val now = java.time.Instant.parse("2026-12-17T00:00:00Z").toEpochMilli()
        val f = com.muyeon.app.ui.points.PointsFormat
        org.junit.Assert.assertEquals(300L, f.expiringWithinWeek(com.muyeon.domain.model.points.PointsExpiring(300, "2026-12-20T00:00:00Z"), now))
        org.junit.Assert.assertEquals(0L, f.expiringWithinWeek(com.muyeon.domain.model.points.PointsExpiring(300, "2027-01-20T00:00:00Z"), now))
        org.junit.Assert.assertEquals(0L, f.expiringWithinWeek(null, now))
    }
}
