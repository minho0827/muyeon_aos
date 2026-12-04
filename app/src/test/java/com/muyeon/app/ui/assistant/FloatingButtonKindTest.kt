package com.muyeon.app.ui.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 12-04 플로팅 종류 — 일반회원·학원원장 = 레슨 요청(종이비행기), 나머지·비회원 = 빠른 메뉴(iOS FloatingButtonMode 와 같은 규칙). */
class FloatingButtonKindTest {
    @Test fun guestIsAssistant() = assertFalse(FloatingButtonKind.isLessonRequester(false, "GENERAL", null))
    @Test fun generalIsLessonRequester() = assertTrue(FloatingButtonKind.isLessonRequester(true, "GENERAL", listOf("GENERAL")))
    @Test fun hobbyIsLessonRequester() = assertTrue(FloatingButtonKind.isLessonRequester(true, "hobby", null))
    @Test fun academyOwnerIsLessonRequester() = assertTrue(FloatingButtonKind.isLessonRequester(true, "ACADEMY", listOf("GENERAL", "ACADEMY")))
    @Test fun academyWithoutHeldIsAssistant() = assertFalse(FloatingButtonKind.isLessonRequester(true, "ACADEMY", listOf("GENERAL")))
    @Test fun teacherIsAssistant() = assertFalse(FloatingButtonKind.isLessonRequester(true, "TEACHER", listOf("GENERAL", "TEACHER")))
    @Test fun dancerIsAssistant() = assertFalse(FloatingButtonKind.isLessonRequester(true, "DANCER", null))
    @Test fun teamIsAssistant() = assertFalse(FloatingButtonKind.isLessonRequester(true, "TEAM", listOf("ACADEMY")))
}
