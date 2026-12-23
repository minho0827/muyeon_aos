package com.muyeon.domain.model.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortfolioVideoTest {
    private val v = PortfolioVideo(id = "abcd-1234", url = "u", posterUrl = "p", duration = 30.0, width = 480, height = 854)

    @Test fun `처음 구간은 앞에서 60초`() {
        assertEquals(60.0, TrimRange.initial(75.0).end, 0.0)
        assertEquals(18.0, TrimRange.initial(18.0).end, 0.0)
    }

    @Test fun `손잡이는 3초보다 짧거나 60초보다 길게 못 간다`() {
        val r = TrimRange(0.0, 75.0, 0.0, 60.0)
        assertEquals(57.0, r.moveStart(70.0).start, 0.0)
        assertEquals(3.0, r.moveEnd(0.0).end, 0.0)
        assertEquals(60.0, r.moveEnd(75.0).end, 0.0)
        assertEquals(10.0, TrimRange(0.0, 75.0, 30.0, 70.0).moveStart(2.0).start, 0.0)
    }

    @Test fun `가운데를 끌면 길이는 그대로 자리만`() {
        val r = TrimRange(0.0, 75.0, 0.0, 60.0).slide(40.0)
        assertEquals(15.0, r.start, 0.0)
        assertEquals(75.0, r.end, 0.0)
        assertEquals(0.0, r.slide(-5.0).start, 0.0)
    }

    @Test fun `올린 파일이 60초를 조금 넘어도 전체를 쓸 수 있다`() {
        val r = TrimRange(0.0, 60.04, 0.0, 60.04)
        assertEquals(60.04, r.moveEnd(61.0).end, 1e-9)
        assertEquals(0.0, r.moveStart(0.0).start, 1e-9)
    }

    @Test fun `썸네일 채우기는 넘친 만큼 자리대로 민다`() {
        // 16:9 표지를 300x400 칸에 — 높이에 맞춰 711 폭, 넘친 411 의 80퍼센트
        val b = VideoGeometry.cover(16.0 / 9, 300.0, 400.0, 0.8, 0.3)
        assertEquals(711.111, b.width, 0.01)
        assertEquals(400.0, b.height, 0.01)
        assertEquals(-328.89, b.left, 0.01)
        assertEquals(0.0, b.top, 0.01)
        // 확대하면 세로도 넘친다
        assertEquals(-120.0, VideoGeometry.cover(16.0 / 9, 300.0, 400.0, 0.8, 0.3, 2.0).top, 0.01)
    }

    @Test fun `전체 보기와 비율 자르기`() {
        val f = VideoGeometry.fit(16.0 / 9, 300.0, 400.0)
        assertEquals(168.75, f.height, 0.01)
        assertEquals(115.625, f.top, 0.01)
        val c = VideoGeometry.crop(1920.0, 1080.0, 9.0 / 16, 1.0, 0.5)
        assertEquals(607.5, c.width, 0.01)
        assertEquals(1312.5, c.left, 0.01)
        assertEquals(1080.0, c.height, 0.01)
    }

    @Test fun `끌 여유가 없으면 자리는 그대로`() {
        assertEquals(0.5, VideoGeometry.drag(0.5, 100.0, 0.0), 0.0)
        assertEquals(1.0, VideoGeometry.drag(0.5, 100.0, 100.0), 0.0)
        assertEquals(0.75, VideoGeometry.drag(0.5, 25.0, 100.0), 0.0)
    }

    @Test fun `표지는 장면 비율 자리가 바뀔 때만 새로 올린다`() {
        assertFalse(v.coverDiffers(v.copy(title = "새 제목", thumbZoom = 2.0, thumbFit = ThumbFit.FIT, end = 20.0)))
        assertTrue(v.coverDiffers(v.copy(coverAt = 4.0)))
        assertTrue(v.coverDiffers(v.copy(ratio = "1:1")))
        assertTrue(v.coverDiffers(v.copy(cropX = 0.2)))
    }

    @Test fun `저장 전 정리`() {
        val n = v.copy(title = "  가 ".repeat(40), start = 29.0, end = 99.0, thumbZoom = 9.0, ratio = "4:5", cropX = 0.123456).normalized()
        assertEquals(27.0, n.start, 0.0)
        assertEquals(30.0, n.end, 0.0)
        assertEquals(3.0, n.thumbZoom, 0.0)
        assertEquals(null, n.ratio)
        assertEquals(0.123, n.cropX, 0.0)
        assertEquals(30, n.title.length)
    }

    @Test fun `재생 비율은 고른 비율 우선`() {
        assertEquals(480.0 / 854, v.frameAspect, 1e-9)
        assertEquals(1.0, v.copy(ratio = "1:1").frameAspect, 0.0)
    }
}
