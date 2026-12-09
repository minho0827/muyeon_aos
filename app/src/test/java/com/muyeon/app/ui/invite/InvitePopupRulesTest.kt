package com.muyeon.app.ui.invite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-09 친구 초대 팝업 순수 규칙 — 영상 고르기 · 사람 칸 · 띄우는 조건. */
class InvitePopupRulesTest {
    @Test fun `영상 장면 — 0·1·2 그대로, 3명 이상은 3, 음수는 0`() {
        assertEquals(0, InvitePopupRules.scene(0))
        assertEquals(1, InvitePopupRules.scene(1))
        assertEquals(2, InvitePopupRules.scene(2))
        assertEquals(3, InvitePopupRules.scene(3))
        assertEquals(3, InvitePopupRules.scene(7))
        assertEquals(0, InvitePopupRules.scene(-1))
    }

    @Test fun `사람 칸 — 목표 수, 1~5 사이, 채운 칸은 도와준 수`() {
        assertEquals(3, InvitePopupRules.slots(3))
        assertEquals(1, InvitePopupRules.slots(0))
        assertEquals(5, InvitePopupRules.slots(10))
        assertEquals(0, InvitePopupRules.filled(0, 3))
        assertEquals(2, InvitePopupRules.filled(2, 3))
        assertEquals(3, InvitePopupRules.filled(5, 3))
        assertEquals(0, InvitePopupRules.filled(-2, 3))
    }

    private val today = "2026-12-09"

    @Test fun `모두 맞으면 띄움`() {
        assertTrue(InvitePopupRules.shows(eventOpen = true, canInvite = true, loggedIn = true, neverShow = false, lastShownDay = null, today = today))
        assertTrue(InvitePopupRules.shows(true, true, true, false, "2026-12-08", today))
    }

    @Test fun `하나라도 틀리면 안 띄움`() {
        assertFalse(InvitePopupRules.shows(false, true, true, false, null, today)) // 이벤트 꺼짐
        assertFalse(InvitePopupRules.shows(true, false, true, false, null, today)) // 초대 못 하는 회원
        assertFalse(InvitePopupRules.shows(true, true, false, false, null, today)) // 비회원
        assertFalse(InvitePopupRules.shows(true, true, true, true, null, today)) // 다시 보지 않기
        assertFalse(InvitePopupRules.shows(true, true, true, false, today, today)) // 오늘 이미 띄움
    }

    @Test fun `서버 부르기 전 확인 — 비회원·다시 보지 않기·오늘 띄움이면 부르지 않음`() {
        assertTrue(InvitePopupRules.mayCheck(true, false, null, today))
        assertFalse(InvitePopupRules.mayCheck(false, false, null, today))
        assertFalse(InvitePopupRules.mayCheck(true, true, null, today))
        assertFalse(InvitePopupRules.mayCheck(true, false, today, today))
    }
}
