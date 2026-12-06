package com.muyeon.app.ui.style

import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleUserPage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-07 스타일 페이지 버튼 줄 — 머리를 받기 전후로 "내 페이지인가"가 같아야 [프로필 공유]가 움직이지 않는다. */
class StyleUserIsMeTest {
    private fun page(isMe: Boolean) = StyleUserPage(StyleAuthor(7, "무연", null), 1, 4, isMe, false)

    @Test fun 받기_전에도_내_번호면_내_페이지() {
        assertTrue(styleUserIsMe(null, userId = 7, myUserId = 7))
        // 받은 뒤와 같다 → 버튼 줄 모양이 바뀌지 않는다
        assertTrue(styleUserIsMe(page(true), 7, 7))
    }

    @Test fun 남의_페이지_비회원은_받기_전후_모두_아님() {
        assertFalse(styleUserIsMe(null, 7, 9))
        assertFalse(styleUserIsMe(page(false), 7, 9))
        assertFalse(styleUserIsMe(null, 7, null))
        assertFalse(styleUserIsMe(page(false), 7, null))
        assertFalse(styleUserIsMe(null, 0, 0))
    }

    @Test fun 받은_뒤에는_서버_값() {
        assertTrue(styleUserIsMe(page(true), 7, null))
        assertFalse(styleUserIsMe(page(false), 7, 7))
    }
}
