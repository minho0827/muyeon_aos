package com.muyeon.app.ui.style.write

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** ★ 2026-12-10 보이는 그대로 자르기 — 사각형·미리보기·손가락 움직임·태그 옮기기·캡슐 자리. */
class StyleCropTest {
    private val sources = listOf(1536 to 2048, 1152 to 2048, 2048 to 1536, 2048 to 2048, 2048 to 600)
    private val states = listOf(StyleCropState.DEFAULT, StyleCropState(2f, 0f, 0f), StyleCropState(2f, 1f, 1f), StyleCropState(3f, 0.3f, 0.8f), StyleCropState(1f, 0f, 1f))
    private val eps = 1e-4f

    private fun all(f: (w: Int, h: Int, r: StyleRatio, s: StyleCropState, msg: String) -> Unit) {
        for ((w, h) in sources) for (r in StyleRatio.entries) for (s in states) f(w, h, r, s, "${w}x$h ${r.label} $s")
    }

    @Test fun 사각형은_사진_안이고_비율이_틀과_같다() = all { w, h, r, s, msg ->
        val c = cropRect(w, h, r.aspect, s)
        assertTrue(msg, c.left >= -eps && c.top >= -eps && c.left + c.width <= 1f + eps && c.top + c.height <= 1f + eps)
        assertEquals(msg, r.aspect, (c.width * w) / (c.height * h), 0.001f)
        // 배율 1 은 한 변이 꽉 찬다
        assertEquals(msg, 1f, maxOf(c.width, c.height) * s.scale, 0.001f)
        // 픽셀로 바꿔도 찌그러지지 않는다(반올림 1픽셀 안)
        val px = c.toPixels(w, h)
        assertTrue(msg, abs(px[2] - px[3] * r.aspect) <= 1.5f)
        assertTrue(msg, px[0] >= 0 && px[1] >= 0 && px[0] + px[2] <= w && px[1] + px[3] <= h)
    }

    @Test fun 기본은_가운데() {
        assertArrayEquals(intArrayOf(0, 0, 1000, 1000), cropRect(1000, 1000, 1f, StyleCropState.DEFAULT).toPixels(1000, 1000))
        assertArrayEquals(intArrayOf(400, 0, 1200, 1600), cropRect(2000, 1600, 0.75f, StyleCropState.DEFAULT).toPixels(2000, 1600))
        assertArrayEquals(intArrayOf(0, 125, 1000, 750), cropRect(1000, 1000, 4f / 3f, StyleCropState.DEFAULT).toPixels(1000, 1000))
        // 3:4 사진을 3:4 로 — 한 픽셀도 잘리지 않는다
        assertArrayEquals(intArrayOf(0, 0, 1536, 2048), cropRect(1536, 2048, 0.75f, StyleCropState.DEFAULT).toPixels(1536, 2048))
    }

    @Test fun 확대하면_가운데가_사진_안으로_밀린다() {
        assertArrayEquals(intArrayOf(0, 0, 500, 500), cropRect(1000, 1000, 1f, StyleCropState(2f, 0f, 0f)).toPixels(1000, 1000))
        assertArrayEquals(intArrayOf(500, 500, 500, 500), cropRect(1000, 1000, 1f, StyleCropState(2f, 1f, 1f)).toPixels(1000, 1000))
        assertEquals(StyleCropState(1f, 0.5f, 0.5f), StyleCropState(0.7f, 0.1f, 0.9f).valid(1000, 1000, 1f))
        assertEquals(3f, StyleCropState(9f).valid(1000, 1000, 1f).scale)
        assertEquals(StyleCropRect.FULL, cropRect(0, 0, 1f, StyleCropState(2f)))
    }

    @Test fun 미리보기에_보이는_곳이_잘리는_곳이다() = all { w, h, r, s, msg ->
        val fw = 1080f * minOf(1f, r.aspect)
        val fh = fw / r.aspect
        val v = s.valid(w, h, r.aspect)
        val p = cropPlacement(w, h, fw, fh, v)
        // 틀 왼쪽 위가 가리키는 사진 안의 비율
        val shownW = p.imageW * p.scale
        val shownH = p.imageH * p.scale
        val left = (shownW / 2f - fw / 2f - p.dx) / shownW
        val top = (shownH / 2f - fh / 2f - p.dy) / shownH
        val c = cropRect(w, h, r.aspect, s)
        assertEquals(msg, c.left, left, 0.001f)
        assertEquals(msg, c.top, top, 0.001f)
        assertEquals(msg, c.width, fw / shownW, 0.001f)
        assertEquals(msg, c.height, fh / shownH, 0.001f)
        assertEquals("$msg 찌그러짐", w.toFloat() / h, p.imageW / p.imageH, 0.001f)
    }

    @Test fun 손가락_아래_사진_점이_따라온다() {
        val s = StyleCropState(1.5f, 0.5f, 0.5f)
        val n = s.moved(1000, 1000, 800f, 800f, zoom = 1.2f, panX = 30f, panY = -20f, gx = 100f, gy = 50f)
        assertEquals(1.8f, n.scale, eps)
        val before = s.cx + 100f / (800f * s.scale)
        val after = n.cx + (100f + 30f) / (800f * n.scale)
        assertEquals(before, after, eps)
        assertEquals(StyleCropState.UNDER_SCALE, s.moved(1000, 1000, 800f, 800f, 0.1f, 0f, 0f, 0f, 0f).scale)
        assertEquals(StyleCropState.MAX_SCALE, s.moved(1000, 1000, 800f, 800f, 9f, 0f, 0f, 0f, 0f).scale)
    }

    @Test fun 누워_있는_원본의_같은_곳() {
        val d = StyleCropRect(0.1f, 0.2f, 0.3f, 0.4f)
        fun near(e: StyleCropRect, a: StyleCropRect) {
            assertEquals(e.left, a.left, eps); assertEquals(e.top, a.top, eps); assertEquals(e.width, a.width, eps); assertEquals(e.height, a.height, eps)
        }
        near(d, d.toRaw(0))
        near(StyleCropRect(0.2f, 0.6f, 0.4f, 0.3f), d.toRaw(90))
        near(StyleCropRect(0.6f, 0.4f, 0.3f, 0.4f), d.toRaw(180))
        near(StyleCropRect(0.4f, 0.1f, 0.4f, 0.3f), d.toRaw(270))
    }

    @Test fun 태그는_사진_속_같은_점으로_옮긴다() {
        val old = cropRect(1000, 1000, 1f, StyleCropState.DEFAULT)
        val new = cropRect(1000, 1000, 1f, StyleCropState(2f, 0.5f, 0.5f))
        val (x, y) = remapTagPoint(0.4f, 0.6f, old, new)
        assertEquals(0.3f, x, eps); assertEquals(0.7f, y, eps)
        // 틀 밖으로 나가면 가장자리로
        assertEquals(0f to 1f, remapTagPoint(0.1f, 0.9f, old, new))
        // 같은 자르기면 그대로
        val (sx, sy) = remapTagPoint(0.25f, 0.75f, new, new)
        assertEquals(0.25f, sx, eps); assertEquals(0.75f, sy, eps)
    }

    @Test fun 고르기와_태그_단계의_틀이_같다() {
        for ((w, h) in sources) for (r in StyleRatio.entries) {
            val px = cropRect(w, h, r.aspect, StyleCropState.DEFAULT).toPixels(w, h)
            val (pw, ph) = styleStageFraction(r.aspect)
            val (tw, th) = styleStageFraction(px[2].toFloat() / px[3])
            assertEquals("${w}x$h ${r.label}", pw * 411f, tw * 411f, 1f)
            assertEquals("${w}x$h ${r.label}", ph * 411f, th * 411f, 1f)
        }
    }

    @Test fun 마지막_줄은_캡슐_위로_다_올라온다() {
        val capsuleTop = StyleRatioCapsuleDefaults.run { BottomMargin + ChipHeight + Inset * 2 }
        assertTrue(StyleRatioCapsuleDefaults.GridClearance > capsuleTop)
        assertTrue(StyleRatioCapsuleDefaults.ChipHeight.value >= 44f)
    }

    @Test fun 캡슐_강조는_한_번만() {
        var done = false
        val g = StyleRatioPopGate({ done }, { done = it })
        assertTrue(g.claim())
        assertFalse(g.claim())
        done = false
        g.cancel()
        assertFalse(g.claim())
    }

    @Test fun 배율_글자() {
        assertEquals("1.0", StyleCropState.DEFAULT.scaleLabel())
        assertEquals("2.5", StyleCropState(2.49f).scaleLabel())
    }
}
