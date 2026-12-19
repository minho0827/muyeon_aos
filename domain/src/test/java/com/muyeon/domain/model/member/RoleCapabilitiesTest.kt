package com.muyeon.domain.model.member

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-19 capabilities — 옛 서버 되돌림 규칙 · 유형 맞춤 · 관문이 지금 유형을 전환 후보로 내지 않음. */
class RoleCapabilitiesTest {
    @After fun tearDown() = LessonProviders.reset()

    @Test fun fallback_general_and_team_are_not_lesson_providers() {
        assertFalse(RoleCapabilities.fallback(ActiveType.GENERAL).lessonProvider)
        assertFalse(RoleCapabilities.fallback(ActiveType.TEAM).lessonProvider)
        assertFalse(RoleCapabilities.fallback(ActiveType.HOBBY).lessonProvider)
        assertTrue(RoleCapabilities.fallback(ActiveType.TEACHER).lessonProvider)
        assertTrue(RoleCapabilities.fallback(ActiveType.ACADEMY).lessonProvider)
    }

    @Test fun fallback_dancer_follows_provider_roster() {
        assertFalse(RoleCapabilities.fallback(ActiveType.DANCER).lessonProvider)
        LessonProviders.update(listOf("TEACHER", "ACADEMY", "DANCER"))
        assertTrue(RoleCapabilities.fallback(ActiveType.DANCER).lessonProvider)
    }

    @Test fun fallback_profiles() {
        val t = RoleCapabilities.fallback(ActiveType.TEACHER)
        assertTrue(t.teacherProfile); assertFalse(t.dancerProfile); assertTrue(t.qnaReward)
        val g = RoleCapabilities.fallback(null)
        assertEquals(ActiveType.GENERAL, g.activeType)
        assertFalse(g.qnaReward); assertFalse(g.reviewWriter)
    }

    @Test fun isFor_uses_visible_type() {
        val c = RoleCapabilities.fallback(ActiveType.GENERAL)
        assertTrue(c.isFor("HOBBY"))
        assertFalse(c.isFor("TEACHER"))
    }

    @Test fun gate_general_holding_teacher_gets_switch() {
        val d = TypeGateRules.decide(TypeFeature.LESSON_PROVIDE, true, ActiveType.GENERAL, held = listOf("TEACHER"), currentAllowed = false)
        assertEquals(TypeGateDecision.Switch(ActiveType.GENERAL, listOf(ActiveType.TEACHER)), d)
    }

    @Test fun gate_server_says_no_excludes_current_type_from_options() {
        // 명부엔 무용수가 있지만 서버가 지금 무용수는 안 된다고 했다 — 같은 무용수로 "전환" 창이 뜨면 안 된다.
        LessonProviders.update(listOf("TEACHER", "ACADEMY", "DANCER"))
        val d = TypeGateRules.decide(TypeFeature.LESSON_PROVIDE, true, ActiveType.DANCER, held = listOf("DANCER", "TEACHER"), currentAllowed = false)
        assertEquals(TypeGateDecision.Switch(ActiveType.DANCER, listOf(ActiveType.TEACHER)), d)
    }

    @Test fun gate_server_says_yes_allows() {
        assertEquals(TypeGateDecision.Allowed, TypeGateRules.decide(TypeFeature.LESSON_PROVIDE, true, ActiveType.GENERAL, currentAllowed = true))
    }
}
