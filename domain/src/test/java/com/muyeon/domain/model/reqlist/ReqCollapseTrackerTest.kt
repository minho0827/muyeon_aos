package com.muyeon.domain.model.reqlist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-18 스크롤 접힘 — 아래로 12 넘게 접고, 위로 12 넘게 펴고, 맨 위는 늘 편다. */
class ReqCollapseTrackerTest {
    @Test fun `아래로 12 넘게 내리면 접힌다`() {
        val t = ReqCollapseTracker()
        t.onScroll(100f, 6f)
        assertFalse(t.collapsed)
        assertTrue(t.onScroll(106f, 7f))
        assertTrue(t.collapsed)
    }

    @Test fun `위로 12 넘게 올려야 펴진다 · 방향이 바뀌면 처음부터 센다`() {
        val t = ReqCollapseTracker()
        t.onScroll(200f, 20f)
        assertTrue(t.collapsed)
        t.onScroll(195f, -5f)
        assertTrue(t.collapsed)
        t.onScroll(200f, 3f)
        t.onScroll(192f, -8f)
        assertTrue(t.collapsed)
        t.onScroll(186f, -6f)
        assertFalse(t.collapsed)
    }

    @Test fun `맨 위 24 안이면 늘 편다`() {
        val t = ReqCollapseTracker()
        t.onScroll(300f, 30f)
        assertTrue(t.collapsed)
        assertTrue(t.onScroll(10f, -2f))
        assertFalse(t.collapsed)
        t.reset()
        assertFalse(t.collapsed)
    }
}
