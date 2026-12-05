package com.muyeon.app.ui.assistant

import com.muyeon.app.ui.assistant.FloatingPlacement.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

/** 12-05 화면별 플로팅 — 돋보기는 MY 에서만(모두), 종이비행기는 홈·레슨에서만(일반회원·학원원장), 그 밖은 없음. */
class FloatingPlacementTest {
    private fun kind(route: String?, loggedIn: Boolean = true, type: String? = "GENERAL", held: List<String>? = listOf("GENERAL")) =
        FloatingPlacement.kind(route, loggedIn, type, held)

    @Test fun myShowsAssistantForGuest() = assertEquals(Kind.ASSISTANT, kind("/mypage", loggedIn = false, type = null, held = null))
    @Test fun myShowsAssistantForGeneral() = assertEquals(Kind.ASSISTANT, kind("/mypage"))
    @Test fun myShowsAssistantForTeacher() = assertEquals(Kind.ASSISTANT, kind("/mypage", type = "TEACHER", held = listOf("TEACHER")))
    @Test fun myWithQueryAndSlash() = assertEquals(Kind.ASSISTANT, kind("/mypage/?tab=1"))
    @Test fun mySubPageHasNone() = assertEquals(Kind.NONE, kind("/my/credentials"))

    @Test fun homeShowsLessonForGeneral() = assertEquals(Kind.LESSON_REQUEST, kind("/home"))
    @Test fun lessonsShowsLessonForHobby() = assertEquals(Kind.LESSON_REQUEST, kind("/lessons?genre=ballet", type = "HOBBY", held = null))
    @Test fun homeShowsLessonForAcademy() = assertEquals(Kind.LESSON_REQUEST, kind("/home", type = "ACADEMY", held = listOf("GENERAL", "ACADEMY")))
    @Test fun homeNoneForGuest() = assertEquals(Kind.NONE, kind("/home", loggedIn = false, type = null, held = null))
    @Test fun lessonsNoneForTeacher() = assertEquals(Kind.NONE, kind("/lessons", type = "TEACHER", held = listOf("TEACHER")))
    @Test fun lessonDetailNone() = assertEquals(Kind.NONE, kind("/lessons/123"))

    @Test fun otherTabsNone() {
        listOf("/style", "/performance", "/casting", "/jobs", "/subs", "/spaces", "/studio-transfers", "/community", "/", "/login", "/notices")
            .forEach { assertEquals(it, Kind.NONE, kind(it)) }
    }
    @Test fun nativeScreenNone() = assertEquals(Kind.NONE, kind(null))
}
