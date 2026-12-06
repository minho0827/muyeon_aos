package com.muyeon.app.ui.style.write

import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-06 올리기 흐름 — 사진 고르기 번호 규칙 · 가운데 자르기 · 쓰던 글 JSON · 띠 진행 막대. */
class StyleWriteModelsTest {
    @Test fun 한장_고르기는_누른_사진만() {
        var s = StylePickSelection.EMPTY
        s = s.tap("a", 10).first
        s = s.tap("b", 10).first
        assertEquals(listOf("b"), s.selected)
        assertEquals("b", s.preview)
    }

    @Test fun 여러장_번호_순서_빼기() {
        var s = StylePickSelection(listOf("a"), "a", false).setMulti(true)
        s = s.tap("b", 10).first
        s = s.tap("c", 10).first
        assertEquals(listOf("a", "b", "c"), s.selected)
        assertEquals(3, s.numberOf("c"))
        // 다른 사진을 크게 보기만
        s = s.tap("a", 10).first
        assertEquals("a", s.preview)
        assertEquals(3, s.selected.size)
        // 크게 보는 사진을 다시 누르면 빼고 번호가 당겨진다
        s = s.tap("a", 10).first
        assertEquals(listOf("b", "c"), s.selected)
        assertEquals(1, s.numberOf("b"))
        assertNull(s.numberOf("a"))
    }

    @Test fun 여러장_한도() {
        var s = StylePickSelection(listOf("1", "2"), "2", true)
        val (next, limited) = s.tap("3", 2)
        assertTrue(limited)
        assertEquals(listOf("1", "2"), next.selected)
        s = s.added(listOf("x", "y"), 3)
        assertEquals(listOf("1", "2", "x"), s.selected)
    }

    @Test fun 시스템_고르기로_여러장_오면_여러장_켜기() {
        val s = StylePickSelection.EMPTY.added(listOf("a", "b", "c"), 10)
        assertTrue(s.multi)
        assertEquals(listOf("a", "b", "c"), s.selected)
        assertEquals("a", s.preview)
        val one = StylePickSelection.EMPTY.added(listOf("z"), 10)
        assertFalse(one.multi)
        assertEquals(listOf("z"), one.selected)
    }

    @Test fun 가운데_자르기() {
        assertArrayEquals(intArrayOf(0, 0, 1000, 1000), centerCropRect(1000, 1000, 1f))
        // 세로 사진 → 3:4
        assertArrayEquals(intArrayOf(0, 166, 1000, 1333), centerCropRect(1000, 1666, 0.75f))
        // 가로 사진 → 3:4 는 양옆을 자른다
        assertArrayEquals(intArrayOf(400, 0, 1200, 1600), centerCropRect(2000, 1600, 0.75f))
        // 4:3
        assertArrayEquals(intArrayOf(0, 125, 1000, 750), centerCropRect(1000, 1000, 4f / 3f))
    }

    @Test fun 쓰던_글_JSON_왕복() {
        val tag = StyleTag(id = 3, name = "레오타드", brand = "B", url = "https://a.com", x = 0.25f, y = 0.75f, bubbleSide = StyleTag.SIDE_LEFT, price = 39000, category = "LEOTARD")
        val d = StyleDraftSnapshot(
            StyleWriteStep.COMPOSE, StyleRatio.LANDSCAPE,
            listOf(StylePick("0", "/c/src_0.jpg", 2048, 1536)), StylePickSelection(listOf("0"), "0", true), StyleRatio.LANDSCAPE,
            listOf("0"), listOf(StyleImage(StylePhoto("file:///c/crop_0.jpg", 2048, 1536), listOf(tag))),
            "제목", "#발레 ", "ballet", listOf("practice", "stage"), 172, null,
        )
        val back = StyleDraftCodec.decode(StyleDraftCodec.encode(d))!!
        assertEquals(d, back)
        assertNull(StyleDraftCodec.decode("{oops"))
        assertNull(StyleDraftCodec.decode(null))
        assertEquals(172, back.toDraft().heightCm)
        assertEquals("제목", back.toDraft().title)
    }

    @Test fun 내용_있음() {
        val empty = StyleDraftSnapshot(StyleWriteStep.PICK, StyleRatio.PORTRAIT, emptyList(), StylePickSelection.EMPTY, null, emptyList(), emptyList(), "", " ", null, emptyList(), null, null)
        assertFalse(empty.hasContent)
        assertTrue(empty.copy(title = "a").hasContent)
    }

    @Test fun 기기_사진_구분() {
        assertTrue(isLocalPhoto("file:///data/x.jpg"))
        assertFalse(isLocalPhoto("https://muyeon.co.kr/api/uploads/view?key=a"))
        assertFalse(isLocalPhoto("/api/uploads/view?key=a".removePrefix("/").let { "api/$it" }))
        assertEquals("file:///a/b.jpg", fileUri("/a/b.jpg"))
    }

    @Test fun 띠_진행_막대() {
        val s = StyleUploadState(null, StyleUploadState.Phase.PHOTOS, 0, 3)
        assertEquals(0f, s.progress, 0.001f)
        assertEquals(0.5f, s.copy(done = 2).progress, 0.001f)
        assertEquals(3.5f / 4f, s.copy(done = 3, phase = StyleUploadState.Phase.POSTING).progress, 0.001f)
        assertEquals(1f, s.copy(phase = StyleUploadState.Phase.DONE).progress, 0.001f)
        assertEquals(StyleRatio.PORTRAIT, StyleRatio.nearest(0.8f))
        assertEquals(StyleRatio.LANDSCAPE, StyleRatio.nearest(1.5f))
    }
}
