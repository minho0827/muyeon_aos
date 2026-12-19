package com.muyeon.app.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 12-19 떠 있는 [레슨 / 요청] — 내리면 숨김 · 조금 올리면 보임 · 맨 위 8dp 안은 늘 보임 · 2dp 떨림 무시. */
class FloatScrollTrackerTest {
    @Test fun hidesOnScrollDown() { val t = FloatScrollTracker(); assertFalse(t.onScroll(10f, 200f)) }
    @Test fun showsOnAnyScrollUp() { val t = FloatScrollTracker(); t.onScroll(30f, 300f); assertTrue(t.onScroll(-3f, 297f)) }
    @Test fun ignoresJitter() { val t = FloatScrollTracker(); t.onScroll(30f, 300f); assertFalse(t.onScroll(-1f, 299f)) }
    @Test fun alwaysVisibleNearTop() { val t = FloatScrollTracker(); assertTrue(t.onScroll(6f, 6f)) }
    @Test fun unknownOffsetFollowsDirection() { val t = FloatScrollTracker(); assertFalse(t.onScroll(5f, null)); assertTrue(t.onScroll(-5f, null)) }
}
