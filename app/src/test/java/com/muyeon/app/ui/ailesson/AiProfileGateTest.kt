package com.muyeon.app.ui.ailesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-18 AI 레슨 프로필 게이트 — profileReady 읽기 · [프로필 등록] 이 여는 이력서 종류. */
class AiProfileGateTest {
    @Test fun profileReadyMissingIsFalse() {
        assertFalse(AiLessonJson.catalog("""{"enabled":true,"version":1,"genres":[]}""").profileReady)
        assertFalse(AiLessonJson.catalog("""{"enabled":true,"profileReady":false,"genres":[]}""").profileReady)
        assertTrue(AiLessonJson.catalog("""{"enabled":true,"profileReady":true,"genres":[]}""").profileReady)
    }

    @Test fun dancerOnlyOpensDancer() {
        assertEquals("dancer", AiProfileGate.resumeMode(listOf("DANCER"), "DANCER"))
        assertEquals("teacher", AiProfileGate.resumeMode(listOf("DANCER", "TEACHER"), "DANCER"))
        assertEquals("teacher", AiProfileGate.resumeMode(listOf("GENERAL"), "GENERAL"))
        assertEquals("dancer", AiProfileGate.resumeMode(null, "DANCER"))
        assertEquals("teacher", AiProfileGate.resumeMode(null, "TEACHER"))
        assertEquals("teacher", AiProfileGate.resumeMode(emptyList(), null))
    }
}
