package com.muyeon.app.ui.jobposting

import com.muyeon.app.ui.blocks.ContentBlock
import com.muyeon.app.ui.jobposting.form.PostingExitMode
import com.muyeon.app.ui.jobposting.form.aiContext
import com.muyeon.app.ui.jobposting.form.autoTitled
import com.muyeon.app.ui.jobposting.form.jobFormFromLocal
import com.muyeon.app.ui.jobposting.form.moreCount
import com.muyeon.app.ui.jobposting.form.photos
import com.muyeon.app.ui.jobposting.form.postingStatusToSave
import com.muyeon.app.ui.jobposting.form.timeSides
import com.muyeon.app.ui.jobposting.form.timeText
import com.muyeon.app.ui.jobposting.form.withAcademy
import com.muyeon.app.ui.jobposting.form.toLocalJson
import com.muyeon.app.ui.jobposting.form.withAiText
import com.muyeon.app.ui.jobposting.form.withPhotos
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-24 채용공고 한 페이지 규칙 — 자동 제목 · 사진 한 줄 · 상태 · 나가기 · 기기 보관 · AI 재료. */
class JobFormRulesTest {
    private val t = { h: String -> "$h 강사 구해요" }

    @Test fun `자동 제목 — 비었거나 자동 제목일 때만 따라 바뀐다`() {
        val a = JobForm()
        val b = autoTitled(a, a.copy(genre = "발레"), t)
        assertEquals("발레 강사 구해요", b.title)
        val c = autoTitled(b, b.copy(target = "ADULT"), t)
        assertTrue(c.title, c.title.endsWith("발레 강사 구해요") && c.title != b.title)
        assertEquals("장르를 빼면 자동 제목도 빠진다", "", autoTitled(c, c.copy(genre = null), t).title)
        val mine = autoTitled(c, c.copy(title = "내 제목"), t)
        assertEquals("내 제목", mine.title)
        assertEquals("내 제목", autoTitled(mine, mine.copy(genre = "현대무용"), t).title)
        val cleared = autoTitled(c, c.copy(title = ""), t)
        assertEquals("지우는 중에는 다시 채우지 않는다", "", cleared.title)
    }

    @Test fun `사진 한 줄 — 첫 장이 대표, 지우면 다음 장이 대표`() {
        val f = JobForm(imageUrl = "a", images = listOf("b", "a", "c"))
        assertEquals(listOf("a", "b", "c"), f.photos)
        val g = f.withPhotos(f.photos.drop(1))
        assertEquals("b", g.imageUrl); assertEquals(listOf("c"), g.images)
        val none = f.withPhotos(emptyList())
        assertNull(none.imageUrl); assertNull(none.images)
        assertEquals("대표 없이 상세만 있던 예전 공고", listOf("x"), JobForm(images = listOf("x")).photos)
    }

    @Test fun `저장 상태 — 마감 · 보류는 그대로, 임시저장을 등록하면 공개`() {
        assertEquals("OPEN", postingStatusToSave(false, null))
        assertEquals("OPEN", postingStatusToSave(false, "DRAFT"))
        assertEquals("CLOSED", postingStatusToSave(false, "CLOSED"))
        assertEquals("HOLD", postingStatusToSave(false, "HOLD"))
        assertEquals("DRAFT", postingStatusToSave(true, null))
        assertEquals(PostingExitMode.DRAFT, PostingExitMode.of(false, null))
        assertEquals(PostingExitMode.DRAFT, PostingExitMode.of(true, "DRAFT"))
        assertEquals(PostingExitMode.PUBLISHED, PostingExitMode.of(true, "CLOSED"))
    }

    @Test fun `마감 공고를 읽고 그대로 저장하면 마감`() {
        val f = JobForm.from(JSONObject("""{"id":1,"title":"t","status":"CLOSED","genre":"발레"}"""))
        assertEquals("CLOSED", f.status)
        assertEquals("CLOSED", f.toJson(isEdit = true).getString("status"))
    }

    @Test fun `임시저장은 지역이 비어도 빈 글자로 보낸다`() {
        assertEquals("", JobForm(title = "작성 중인 공고", status = "DRAFT").toJson(isEdit = false).getString("region"))
        assertFalse(JobForm(title = "t").toJson(isEdit = false).has("aiRunId"))
        assertEquals(7, JobForm(title = "t", aiRunId = 7).toJson(isEdit = false).getInt("aiRunId"))
    }

    @Test fun `기기에 남긴 내용 — 되살리면 모든 칸이 그대로`() {
        val f = JobForm(
            title = "제목", genre = "발레", target = "ADULT", fields = listOf("HOBBY"), region = "서울 강남구", regionCode = "11680", days = "월·수",
            time = "19:00 ~ 21:00", salary = "W4_5", employment = "PART_TIME", deadline = "-", academy = "학원", address = "주소", addressDetail = "2층",
            subway = "강남역", headcount = 2, pay = "협의", careerText = "3년", applyMethod = "이력서", imageUrl = "a", images = listOf("b"),
            description = "본문",
        ).withBlocks()
        val r = jobFormFromLocal(JSONObject(f.toLocalJson().toString()))
        fun JobForm.flat() = copy(blocks = null, status = null, detailImages = detailImages?.ifEmpty { null })
        assertEquals(f.flat(), r.flat())
        assertEquals("본문", (r.blocks!!.first() as ContentBlock.Text).value)
    }

    @Test fun `AI 글 넣기 — 본문 사진은 남고 직접 쓴 제목은 그대로`() {
        val f = JobForm(title = "내 제목").setBlocks(listOf(ContentBlock.Text("1", "옛 글"), ContentBlock.Image("2", "u", null)))
        val g = f.withAiText("AI 제목", "새 글", ownTitle = true)
        assertEquals("내 제목", g.title); assertEquals("새 글", g.description)
        assertEquals(listOf("u"), g.blocks!!.filterIsInstance<ContentBlock.Image>().map { it.url })
        assertEquals("AI 제목", f.withAiText("AI 제목", "새 글", ownTitle = false).title)
    }

    @Test fun `AI 재료 — 고른 값만, 칩은 대상과 분야로 거른다`() {
        val c = JobForm(genre = "발레", target = "ADULT", fields = listOf("HOBBY"), deadline = "-", days = "월").aiContext()
        assertEquals("발레", c.genre); assertEquals(listOf("ADULT", "HOBBY"), c.codes)
        assertEquals("상시 모집", c.facts.first { it.label == "마감" }.value)
        assertTrue(c.facts.none { it.value.isBlank() })
        assertFalse(c.facts.any { it.label.contains("학원") })
    }

    @Test fun `시간 — 한쪽만 골라도 남고 예전 5분 값도 그대로`() {
        assertEquals("09:35" to "11:05", timeSides("09:35 ~ 11:05"))
        assertEquals("19:00" to null, timeSides(timeText("19:00", null)))
        assertEquals(null to "21:00", timeSides(timeText(null, "21:00")))
        assertNull(timeText(null, null)); assertEquals("19:00 ~ 21:00", timeText("19:00", "21:00"))
    }

    @Test fun `추가 작성 채운 칸 수 — 학원명 · 주소는 필수 칸이라 빼고 센다`() {
        assertEquals(0, JobForm().moreCount())
        assertEquals(2, JobForm(academy = "a", address = "b", headcount = 1, applyMethod = "b").moreCount())
    }

    @Test fun `학원 프로필로 빈 칸만 채운다`() {
        val p = com.muyeon.domain.model.academy.AcademyProfileForm(academyName = "무연 발레", academyAddress = "서울 강남구 1", academyAddressDetail = "3층", academyLat = 1.0, academyLng = 2.0)
        val f = JobForm().withAcademy(p)
        assertEquals(listOf("무연 발레", "서울 강남구 1", "3층", 1.0, 2.0), listOf(f.academy, f.address, f.addressDetail, f.lat, f.lng))
        val mine = JobForm(academy = "내 학원", address = "부산 1")
        assertEquals(mine, mine.withAcademy(p))
        assertEquals(JobForm(), JobForm().withAcademy(com.muyeon.domain.model.academy.AcademyProfileForm()))
    }

    @Test fun `공고 이미지에서 읽은 값대로 버튼이 선택된다`() {
        val d = JSONObject("""{"title":"t","academy":"사진발레","genre":"뮤지컬","workDays":["수","월"],"workTime":"19:00 ~ 21:00","salary":"W4_5","careerLevels":["NEW"],"employment":"PARTTIME","target":"ADULT","fields":["HOBBY","EXAM"],"address":"서울 강남구"}""")
        val f = com.muyeon.app.ui.jobposting.form.applyJobAiDraft(JobForm(), d)
        assertEquals(listOf("뮤지컬", "월·수", "19:00 ~ 21:00", "W4_5", "PARTTIME", "ADULT", "사진발레", "서울 강남구"), listOf(f.genre, f.days, f.time, f.salary, f.employment, f.target, f.academy, f.address))
        assertEquals(listOf("HOBBY", "EXAM"), f.fields); assertEquals(null, f.pref.fields); assertEquals(listOf("NEW"), f.careerLevels)
        // 이미 고른 값은 덮지 않는다.
        val mine = JobForm(genre = "발레", fields = listOf("BASIC"), academy = "내 학원")
        com.muyeon.app.ui.jobposting.form.applyJobAiDraft(mine, d).let { assertEquals(listOf("발레", listOf("BASIC"), "내 학원"), listOf(it.genre, it.fields, it.academy)) }
    }
}
