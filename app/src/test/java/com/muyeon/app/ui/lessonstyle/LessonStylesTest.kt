package com.muyeon.app.ui.lessonstyle

import com.muyeon.app.ui.quote.QuoteResponseItem
import com.muyeon.app.ui.quote.respond.QuoteRespondDetail
import com.muyeon.app.ui.resume.PublicProfile
import com.muyeon.app.ui.resume.ResumeData
import com.muyeon.app.ui.resume.ResumeDetail
import com.muyeon.app.ui.resume.ResumeMode
import com.muyeon.app.ui.resume.profileLessonStylesBody
import com.muyeon.app.ui.resume.resumeSaveBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-20 내 레슨 스타일 — 3개 제한 · 저장 body(이력서엔 없음) · 프로필 PATCH 판정 · 응답 파싱. */
class LessonStylesTest {

    // ── 3개 제한 ──

    @Test fun `코드와 글자는 리뷰 칩 8개 그대로`() {
        assertEquals(listOf("KIND", "IMPROVE", "BASIC", "COMFY", "PUNCTUAL", "CUSTOM", "PASSION", "CLEAN"), LessonStyles.codes)
        assertEquals("😊 친절해요", LessonStyles.label("KIND"))
        assertEquals("📈 실력이 늘어요", LessonStyles.label("IMPROVE"))
        assertEquals("📝 기초부터 꼼꼼해요", LessonStyles.label("BASIC"))
        assertEquals("☺️ 분위기가 편해요", LessonStyles.label("COMFY"))
        assertEquals("⏰ 시간 약속을 잘 지켜요", LessonStyles.label("PUNCTUAL"))
        assertEquals("☑️ 눈높이 맞춤 지도", LessonStyles.label("CUSTOM"))
        assertEquals("🔥 열정적이에요", LessonStyles.label("PASSION"))
        assertEquals("✨ 공간이 깔끔해요", LessonStyles.label("CLEAN"))
        // 리뷰 칩 글자는 그대로(이모지 없음).
        assertEquals("친절해요", com.muyeon.app.ui.review.ReviewOptions.tagLabel("KIND"))
    }

    @Test fun `3개까지 고르고 넷째는 더해지지 않는다`() {
        var s = emptyList<String>()
        s = LessonStyles.toggle(s, "KIND")
        s = LessonStyles.toggle(s, "BASIC")
        s = LessonStyles.toggle(s, "CLEAN")
        assertEquals(listOf("KIND", "BASIC", "CLEAN"), s)
        assertEquals(s, LessonStyles.toggle(s, "PASSION"))
        assertTrue(LessonStyles.isLocked(s, "PASSION"))
        assertFalse(LessonStyles.isLocked(s, "KIND"))
    }

    @Test fun `고른 칩을 다시 누르면 빠지고 다시 고를 수 있다`() {
        val s = LessonStyles.toggle(listOf("KIND", "BASIC", "CLEAN"), "BASIC")
        assertEquals(listOf("KIND", "CLEAN"), s)
        assertFalse(LessonStyles.isLocked(s, "PASSION"))
        assertEquals(listOf("KIND", "CLEAN", "PASSION"), LessonStyles.toggle(s, "PASSION"))
    }

    @Test fun `모르는 코드는 고를 수 없다`() {
        assertEquals(emptyList<String>(), LessonStyles.toggle(emptyList(), "UNKNOWN"))
    }

    @Test fun `서버 값 정리 - 모르는 코드·겹침 빼고 최대 3개`() {
        assertEquals(listOf("KIND", "BASIC", "CLEAN"), LessonStyles.normalize(listOf("KIND", "X", "KIND", "BASIC", "CLEAN", "PASSION")))
        assertEquals(emptyList<String>(), LessonStyles.normalize(null))
    }

    // ── 저장 body ──

    @Test fun `이력서 저장 body 에는 lessonStyles 를 싣지 않는다`() {
        val body = resumeSaveBody("강사 이력서", ResumeData(lessonStyles = listOf("KIND", "CUSTOM")), ResumeMode.TEACHER, true)
        assertFalse(body.getJSONObject("data").has("lessonStyles"))
        assertFalse(body.has("lessonStyles"))
        assertEquals("TEACHER", body.getString("roleIntent"))
    }

    @Test fun `예전 이력서 raw 에 있던 lessonStyles 도 빼고 보낸다`() {
        val old = ResumeData.from(JSONObject("""{"intro":"안녕","lessonStyles":["KIND"]}"""))
        val data = resumeSaveBody("강사 이력서", old, ResumeMode.TEACHER, true).getJSONObject("data")
        assertFalse(data.has("lessonStyles"))
        assertEquals("안녕", data.getString("intro"))
    }

    @Test fun `무용수 이력서 저장 body 에도 없다`() {
        val body = resumeSaveBody("무용수 이력서", ResumeData(), ResumeMode.DANCER, true)
        assertFalse(body.getJSONObject("data").has("lessonStyles"))
    }

    // ── 프로필 PATCH 는 바뀔 때만 ──

    @Test fun `처음 값과 같으면 PATCH 하지 않는다`() {
        assertFalse(LessonStyles.needsProfilePatch(listOf("KIND", "BASIC"), listOf("KIND", "BASIC")))
        assertFalse(LessonStyles.needsProfilePatch(emptyList(), emptyList()))
        // 서버가 준 모르는 코드는 정리한 뒤 비교한다.
        assertFalse(LessonStyles.needsProfilePatch(listOf("KIND", "X"), listOf("KIND")))
    }

    @Test fun `바꾸면 PATCH 한다 - 더하기·빼기·모두 지우기`() {
        assertTrue(LessonStyles.needsProfilePatch(emptyList(), listOf("KIND")))
        assertTrue(LessonStyles.needsProfilePatch(listOf("KIND", "BASIC"), listOf("KIND")))
        assertTrue(LessonStyles.needsProfilePatch(listOf("KIND"), emptyList()))
    }

    // ── 고르기 칸은 강사 이력서만 ──

    @Test fun `고르기 칸은 강사 이력서에만 있고 무용수 이력서엔 없다`() {
        assertTrue(ResumeMode.TEACHER.showsLessonStyles)
        assertFalse(ResumeMode.DANCER.showsLessonStyles)
    }

    @Test fun `프로필 직접 저장 body - 정리해서 최대 3개`() {
        val body = profileLessonStylesBody(listOf("KIND", "X", "KIND", "BASIC", "CLEAN", "PASSION"))
        assertEquals(listOf("KIND", "BASIC", "CLEAN"), body.getJSONArray("lessonStyles").toList())
        assertEquals(1, body.length())
    }

    // ── 응답 파싱 ──

    @Test fun `이력서 상세 - 맨 위 값이 먼저, 없으면 data 안 값`() {
        val top = JSONObject("""{"id":1,"title":"t","lessonStyles":["PASSION"],"data":{"lessonStyles":["KIND"]}}""")
        assertEquals(listOf("PASSION"), ResumeDetail.from(top).data.lessonStyles)
        val inData = JSONObject("""{"id":1,"title":"t","data":{"lessonStyles":["KIND","BASIC"]}}""")
        assertEquals(listOf("KIND", "BASIC"), ResumeDetail.from(inData).data.lessonStyles)
        val none = JSONObject("""{"id":1,"title":"t","data":{}}""")
        assertEquals(null, ResumeDetail.from(none).data.lessonStyles)
    }

    @Test fun `공개 강사 상세 lessonStyles - 없으면 빈 목록`() {
        assertEquals(listOf("KIND", "CLEAN"), PublicProfile.from(JSONObject("""{"id":3,"lessonStyles":["KIND","CLEAN"]}""")).lessonStyles)
        assertEquals(emptyList<String>(), PublicProfile.from(JSONObject("""{"id":3}""")).lessonStyles)
        assertEquals(emptyList<String>(), PublicProfile.from(JSONObject("""{"id":3,"lessonStyles":null}""")).lessonStyles)
    }

    @Test fun `받은 견적 teacherLessonStyles - 없으면 빈 목록`() {
        assertEquals(listOf("COMFY"), QuoteResponseItem.from(JSONObject("""{"id":9,"teacherLessonStyles":["COMFY"]}""")).teacherLessonStyles)
        assertEquals(emptyList<String>(), QuoteResponseItem.from(JSONObject("""{"id":9}""")).teacherLessonStyles)
    }

    @Test fun `강사 GET quotes id 맨 위 myLessonStyles`() {
        val d = QuoteRespondDetail.from(JSONObject("""{"quote":{"id":5,"status":"OPEN"},"responses":[],"myLessonStyles":["IMPROVE","BASIC"]}"""), 1)
        assertEquals(listOf("IMPROVE", "BASIC"), d?.myLessonStyles)
        val none = QuoteRespondDetail.from(JSONObject("""{"quote":{"id":5},"responses":[]}"""), 1)
        assertEquals(emptyList<String>(), none?.myLessonStyles)
    }

    private fun JSONArray.toList(): List<String> = (0 until length()).map { getString(it) }
}
