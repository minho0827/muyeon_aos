package com.muyeon.domain.usecase.style

import com.muyeon.domain.model.home.TabUpdateDot
import com.muyeon.domain.model.style.StyleHasNew
import com.muyeon.domain.model.style.StyleNewDotRules
import com.muyeon.domain.model.style.StyleNewDotRules.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-06 하단 [스타일] 칸 새 글 점 규칙. */
class StyleNewDotRulesTest {
    private val t1 = "2026-12-06T05:00:00.000Z"
    private val t2 = "2026-12-06T06:00:00.000Z"
    private val now = "2026-12-06T07:00:00.000Z"

    @Test fun `계정마다 키가 따로, 로그아웃은 한 키`() {
        assertEquals("style.newDot.lastSeen.12", StyleNewDotRules.seenKey("12"))
        assertEquals("style.newDot.lastSeen.guest", StyleNewDotRules.seenKey(null))
        assertEquals("style.newDot.lastSeen.guest", StyleNewDotRules.seenKey(" "))
    }

    @Test fun `처음이면 점 없이 최신 시각, 없으면 지금 시각을 저장`() {
        assertEquals(Decision(false, t2), StyleNewDotRules.decide(StyleHasNew(false, t2), null, onTab = false, now = now))
        assertEquals(Decision(false, now), StyleNewDotRules.decide(StyleHasNew(false, null), null, onTab = false, now = now))
        assertEquals(Decision(false, now), StyleNewDotRules.decide(null, null, onTab = false, now = now))
    }

    @Test fun `실패면 점 없음, 저장 안 함`() {
        assertEquals(Decision(false, null), StyleNewDotRules.decide(null, t1, onTab = false, now = now))
    }

    @Test fun `서버 hasNew 그대로 점`() {
        assertEquals(Decision(true, null), StyleNewDotRules.decide(StyleHasNew(true, t2), t1, onTab = false, now = now))
        assertEquals(Decision(false, null), StyleNewDotRules.decide(StyleHasNew(false, t1), t1, onTab = false, now = now))
    }

    @Test fun `스타일 탭을 보고 있으면 점 없이 본 것으로`() {
        assertEquals(Decision(false, t2), StyleNewDotRules.decide(StyleHasNew(true, t2), t1, onTab = true, now = now))
    }

    @Test fun `본 시각은 되돌리지 않는다`() {
        assertNull(StyleNewDotRules.seenValue(t1, t2, now))
        assertEquals(t2, StyleNewDotRules.seenValue(t2, t1, now))
        // 최신 글이 없거나 깨지면 지금 시각
        assertEquals(now, StyleNewDotRules.seenValue(null, t1, now))
        assertEquals(now, StyleNewDotRules.seenValue("이상한 값", t1, now))
    }

    @Test fun `지금 시각 ISO 는 다시 읽힌다`() {
        val ms = 1_796_000_000_123L
        assertEquals(ms, TabUpdateDot.millis(StyleNewDotRules.iso(ms)))
    }
}
