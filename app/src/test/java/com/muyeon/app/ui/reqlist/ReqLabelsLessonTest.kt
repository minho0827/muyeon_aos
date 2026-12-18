package com.muyeon.app.ui.reqlist

import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-18 상세 제목·형태 줄에 '레슨 레슨'이 나오지 않는지. */
class ReqLabelsLessonTest {
    private fun lesson(s: String) = ReqLabels.withLesson(s) { "$it 레슨" }

    @Test fun `레슨으로 끝나면 그대로`() {
        assertEquals("개인 레슨", lesson("개인 레슨"))
        assertEquals("개인 레슨 · 그룹 레슨", lesson("개인 레슨 · 그룹 레슨"))
        assertEquals("발레 레슨", lesson("발레 레슨 "))
        assertEquals("레슨", lesson("레슨"))
    }

    @Test fun `레슨이 없으면 한 번만 붙인다`() {
        assertEquals("발레 레슨", lesson("발레"))
        assertEquals("현대무용 레슨", lesson("현대무용"))
    }

    @Test fun `결과에 레슨 레슨이 없다`() {
        listOf("발레", "개인 레슨", "그룹레슨", "발레 레슨", "레슨").forEach {
            assert(!lesson(it).contains("레슨 레슨")) { it }
        }
    }
}
