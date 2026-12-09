package com.muyeon.app.ui.style

import com.muyeon.app.ui.style.feed.StyleChipDots
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind
import com.muyeon.domain.model.style.StyleChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleChipDotsTest {
    private val items = listOf(
        StyleChip("latest", "", StyleChipKind.LATEST),
        StyleChip("popular", "", StyleChipKind.POPULAR),
        StyleChip("event", "", StyleChipKind.EVENT),
    )
    private val chips = StyleChips(items, "latest", latestPostAt = "2026-12-09T08:00:00Z", latestEventAt = "2026-12-09T06:00:00Z")

    @Test fun `처음은 점 없이 기록만`() {
        val r = StyleChipDots.compute(chips, "latest", emptyMap())
        assertTrue(r.dots.isEmpty())
        assertTrue(r.changed)
        assertEquals(setOf("latest", "popular", "event"), r.seen.keys)
    }

    @Test fun `본 뒤 새 소식이면 고르지 않은 칸에 점`() {
        val seen = mapOf("latest" to "2026-12-09T07:00:00Z", "popular" to "2026-12-09T07:00:00Z", "event" to "2026-12-09T05:00:00Z")
        val r = StyleChipDots.compute(chips, "latest", seen)
        assertEquals(setOf("popular", "event"), r.dots)
    }

    @Test fun `새 소식 없으면 점도 기록 변경도 없음`() {
        val seen = mapOf("latest" to "2026-12-09T08:00:00Z", "popular" to "2026-12-09T08:00:00Z", "event" to "2026-12-09T06:00:00Z")
        val r = StyleChipDots.compute(chips, "event", seen)
        assertTrue(r.dots.isEmpty())
        assertFalse(r.changed)
    }

    @Test fun `옛 서버(시각 없음)는 점 없음`() {
        val r = StyleChipDots.compute(StyleChips(items, "latest"), "latest", emptyMap())
        assertTrue(r.dots.isEmpty())
        assertFalse(r.changed)
    }
}
