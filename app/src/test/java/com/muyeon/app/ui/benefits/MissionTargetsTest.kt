package com.muyeon.app.ui.benefits

import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.domain.model.points.MissionGo
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-18 혜택 미션 [AI로 레슨 만들기] — 일반 개설이 아니라 AI 레슨 화면(openAiLesson)으로. */
class MissionTargetsTest {
    @Test fun lessonTemplatesOpensAiLesson() {
        val path = MissionTargets.pathOf(MissionGo("LessonTemplates", emptyMap(), "/lessons/create"))
        assertEquals("/lessons/create/ai", path)
        assertEquals(NativeRoutes.Target.Action("openAiLesson"), NativeRoutes.resolve(path))
    }

    @Test fun plainCreateStaysPlain() {
        assertEquals(NativeRoutes.Target.Action("openLessonCreate"), NativeRoutes.resolve("/lessons/create"))
    }

    @Test fun unknownNativeFallsBackToWebPath() {
        assertEquals("/x", MissionTargets.pathOf(MissionGo("Nope", emptyMap(), "/x")))
    }

    /** ★ 12-18 스타일 글 올리기 [참여] — 올리기 시트 경로가 아니라 스타일 탭(혜택 화면이 탭 이동으로 연다). */
    @Test fun styleComposeGoesToStyleTab() {
        assertEquals(MissionTargets.STYLE_TAB, MissionTargets.pathOf(MissionGo("StyleCompose", emptyMap(), "/style/write")))
        assertEquals(MissionTargets.STYLE_TAB, MissionTargets.pathOf(MissionGo("StyleFeed", emptyMap(), "/style")))
    }
}
