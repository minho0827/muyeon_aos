package com.muyeon.app.ui.resume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 12-19 프로필 넘기기 — 목록 맡기기 · 처음 3번만 살짝 보여 주기(왼쪽만이라 다음 장이 있어야). */
class ProfilePagerTest {
    private val pages = listOf(ProfilePage(1, "가"), ProfilePage(2, "나"), ProfilePage(3, "다"))

    @Test fun takeOnceForSameUser() {
        ProfilePagerList.offer(pages, 2)
        assertEquals(3, ProfilePagerList.take(2)?.size)
        assertNull(ProfilePagerList.take(2))
    }
    @Test fun otherUserNoPager() { ProfilePagerList.offer(pages, 2); assertNull(ProfilePagerList.take(9)) }
    @Test fun singleNoPager() { ProfilePagerList.offer(pages.take(1), 1); assertNull(ProfilePagerList.take(1)) }
    @Test fun staleDropped() { ProfilePagerList.offer(pages, 1); assertNull(ProfilePagerList.take(1, now = System.currentTimeMillis() + 5_000)) }

    @Test fun peekRules() {
        assertTrue(ProfilePeekRules.shouldPeek(0, swiped = false, pages = 3, index = 1))
        assertFalse(ProfilePeekRules.shouldPeek(3, swiped = false, pages = 3, index = 1))
        assertFalse(ProfilePeekRules.shouldPeek(0, swiped = true, pages = 3, index = 1))
        assertFalse(ProfilePeekRules.shouldPeek(0, swiped = false, pages = 3, index = 2)) // 마지막 장 — 왼쪽으로 밀면 빈 곳
        assertFalse(ProfilePeekRules.shouldPeek(0, swiped = false, pages = 1, index = 0))
    }
}
