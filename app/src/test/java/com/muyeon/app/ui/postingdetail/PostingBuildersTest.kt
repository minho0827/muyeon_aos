package com.muyeon.app.ui.postingdetail

import com.muyeon.app.R
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime

class PostingBuildersTest {
    private val now = OffsetDateTime.parse("2026-12-10T16:00:00+09:00").toInstant().toEpochMilli()
    private fun List<PostingItem>.values() = filterIsInstance<PostingItem.Field>().associate { it.label to it.value }
    private fun List<PostingItem>.areas() = filterIsInstance<PostingItem.Area>().associate { it.label to it.value }

    // ── 채용 ──
    private val job = JSONObject(
        """{"id":63,"title":"발레 강사","genre":"발레","job":"강사","region":"경기 용인시","academy":"윤미혜","authorId":9,"representativeLabel":"대표원장 윤미혜",
        "careerLevels":["NEW","Y1_3"],"salary":"W3_4","pay":"협의","days":"월·수","time":"19:20 ~ 21:50","conditions":["친절"],"status":"OPEN",
        "createdAt":"2026-12-04T03:00:00Z","location":{"name":"무용연 학원","address":"기흥구 12","lat":37.1,"lng":127.1},"description":"긴 글","headcount":2,
        "details":{"deadline":"2026-12-31","employment":"FULLTIME","target":"ADULT","applyMethod":"문자","address":"기흥구 12","preferences":{"artHigh":true,"university":true,"universityName":"한예종","fields":["HOBBY","BASIC"],"note":"성실한 분"}}}""",
    )
    private fun jobModel(edit: JSONObject.() -> Unit = {}) = JobDetailBuilder.build(JSONObject(job.toString()).apply(edit), now, false)

    @Test fun 채용_머리와_본문() {
        val m = jobModel()
        assertEquals(listOf("D-21", "발레", "강사", "경기 용인시"), m.chips.map { it.text })
        assertEquals("강사 · 경기 용인시 · 신입, 1년이상~3년미만", m.summary)
        val items = (m.body as JobBody.Fields).items
        val v = items.values()
        assertEquals("3만원~4만원 미만 (협의)", v[R.string.posting_f_pay])
        assertEquals("월·수 19:20 ~ 21:50", v[R.string.posting_f_worktime])
        assertEquals("정규", v[R.string.posting_f_employment]); assertEquals("성인", v[R.string.posting_f_target])
        assertEquals("2명", v[R.string.posting_f_headcount]); assertEquals("2026-12-31", v[R.string.posting_f_deadline])
        assertNull("빈 값은 숨긴다", v[R.string.posting_f_subway])
        assertEquals("예고 출신 우대\n대학 졸업 우대 (한예종)\n지도분야: 취미반, 기초반\n성실한 분", items.areas()[R.string.posting_f_preference])
        assertEquals(PostingLocation("무용연 학원", "기흥구 12", 37.1, 127.1), m.location)
        assertEquals(DeadlineState.Counting(LocalDate.of(2026, 12, 31), false), m.deadline.state)
        assertEquals("2026.12.04", m.deadline.start)
    }

    @Test fun 채용_마감_하단버튼() {
        assertEquals(BarAction.APPLY, JobDetailBuilder.button(jobModel(), false).action)
        assertEquals(R.string.posting_applied, JobDetailBuilder.button(jobModel(), true).label)
        val closed = jobModel { put("status", "CLOSED") }
        assertEquals("마감", closed.chips.first().text); assertEquals(DeadlineState.Closed, closed.deadline.state)
        assertEquals(R.string.posting_closed, JobDetailBuilder.button(closed, true).label)
        val past = jobModel { getJSONObject("details").put("deadline", "2026-12-01") }
        assertTrue(past.closed); assertEquals(DeadlineState.Closed, past.deadline.state)
        val demo = jobModel { getJSONObject("details").put("viewOnly", true) }
        assertEquals(R.string.posting_demo, JobDetailBuilder.button(demo, false).label)
        assertTrue(demo.chips.any { it.text == "공고 예시" })
    }

    @Test fun 채용_마감일_없음과_상시() {
        assertEquals(DeadlineState.Empty(R.string.posting_deadline_unknown), jobModel { getJSONObject("details").remove("deadline") }.deadline.state)
        val open = jobModel { getJSONObject("details").put("deadline", "-") }
        assertEquals(DeadlineState.Open(R.string.posting_deadline_open), open.deadline.state)
        assertEquals(R.string.posting_deadline_open, open.deadline.endRes)
        assertEquals("상시 모집", (open.body as JobBody.Fields).items.values()[R.string.posting_f_deadline])
    }

    @Test fun 채용_이미지형과_멤버십형() {
        val images = jobModel { put("profileMembershipActive", true); put("detailType", "IMAGE"); put("detailImages", org.json.JSONArray(listOf("/a.png"))) }
        assertEquals(JobBody.Images(listOf("/a.png")), images.body)
        // ★ 2026-12-21 멤버십 정리 — 사진형 상세컷은 멤버십 표시가 없어도 상세컷이 있으면 보인다.
        assertEquals(JobBody.Images(listOf("/a.png")), jobModel { put("detailType", "IMAGE"); put("detailImages", org.json.JSONArray(listOf("/a.png"))) }.body)
        assertTrue("상세컷이 없으면 글", jobModel { put("profileMembershipActive", true); put("detailType", "IMAGE") }.body is JobBody.Membership)
        assertTrue(jobModel { put("profileMembershipActive", true) }.body is JobBody.Membership)
    }

    @Test fun 채용_주소가_없으면_지역_둘다_없으면_지도_없음() {
        assertEquals("경기 용인시", jobModel { remove("location"); getJSONObject("details").remove("address") }.location!!.address)
        assertNull(jobModel { remove("location"); remove("region"); getJSONObject("details").remove("address") }.location)
    }

    @Test fun 학원_요약은_지금_공고를_빼고_셋까지() {
        val a = JSONObject("""{"academyName":null,"representativeLabel":"대표원장 윤","academyGenres":["발레"],"region":"서울","openJobs":[{"id":63},{"id":1,"title":"A","genre":"발레","region":"서울"},{"id":2},{"id":3},{"id":4}]}""")
        val s = JobDetailBuilder.academy(a, 9, 63, "윤미혜")
        assertEquals("윤미혜", s.name); assertEquals("대표원장 윤 · 발레", s.sub); assertEquals("서울", s.address)
        assertEquals(listOf(1, 2, 3), s.jobs.map { it.id }); assertEquals("발레 · 서울", s.jobs[0].meta); assertEquals("강사 모집", s.jobs[1].title)
    }

    @Test fun 비슷한_공고_줄() {
        val j = JobDetailBuilder.mini(JSONObject("""{"id":1,"title":null,"academy":"A","region":"서울","salary":"W4_5","details":{"deadline":"-"}}"""), now)
        assertEquals(MiniPosting(1, "강사 모집", DeadlineInfo("상시 모집", open = true), "A · 서울 · 4만원~5만원 미만"), j)
        val c = CastingDetailBuilder.mini(JSONObject("""{"id":2,"title":"오디션","team":"T","role":"무용수","genre":"발레","details":{"deadline":"-"}}"""), now)
        assertNull(c.deadline!!.label); assertEquals("T · 무용수 · 발레", c.meta)
        val s = SubDetailBuilder.mini(JSONObject("""{"id":3,"academy":"B","region":"부산","classDate":"-","classTime":"14:00"}"""), now)
        assertEquals("B", s.title); assertEquals("B · 부산 · 미정 14:00", s.meta)
    }

    // ── 대타 ──
    private val sub = JSONObject("""{"id":46,"title":"유아 발레 대타","academy":"스튜디오","address":"올림픽로 300","region":"서울 송파구","genre":"발레","scheduleType":"ONE_DAY","classCount":2,
        "classDate":"2026-12-19","classTime":"14:00 ~ 16:00","target":"KIDS","salary":"W5_6","pay":"타임당 50,000원","fields":["BASIC"],"careerLevels":["Y1_3"],"materials":"슈즈","status":"OPEN"}""")
    private fun subModel(applied: Boolean = false, owner: Boolean = false, edit: JSONObject.() -> Unit = {}) =
        SubDetailBuilder.build(JSONObject(sub.toString()).apply(edit), now, owner, false, applied)
    private fun JSONObject.offer(status: String, vararg more: Pair<String, Any>) { put("myOffer", JSONObject().put("status", status).apply { more.forEach { (k, v) -> put(k, v) } }) }
    private fun JSONObject.dispatch() { put("dispatchEnabled", true); put("currentPay", 50000) }

    @Test fun 대타_머리와_본문() {
        val m = subModel()
        assertEquals(listOf("D-9", "발레", "하루 · 2타임", "유아"), m.chips.map { it.text })
        assertEquals("스튜디오 · 올림픽로 300", m.place)
        val v = m.items.values()
        assertEquals("5만원~6만원 미만 · 타임당 50,000원", v[R.string.posting_f_pay]); assertEquals("기초반", v[R.string.posting_f_class_sub_field])
        assertEquals("1년이상~3년미만", v[R.string.posting_f_need_career]); assertEquals("슈즈", v[R.string.posting_f_materials])
        assertNull(m.hint)
        assertTrue("준비 · 안내가 비면 제목도 없다", subModel { remove("materials") }.items.none { it == PostingItem.Section(R.string.posting_sec_guide) })
    }

    @Test fun 대타_버튼_우선순위() {
        fun label(applied: Boolean = false, edit: JSONObject.() -> Unit) = subModel(applied, edit = edit).button.label
        assertEquals(R.string.posting_apply_resume, label {})
        assertEquals(R.string.posting_applied, label(applied = true) {})
        assertEquals(R.string.posting_demo, label { put("creatorRole", "DEMO"); offer("ACCEPTED") })
        assertEquals(BarAction.CANCEL_CONFIRMED, subModel { offer("ACCEPTED"); put("confirmedApplicationId", 5) }.button.action)
        assertEquals(R.string.posting_confirmed, label { offer("HIRED"); put("classDate", "2026-12-10") })
        assertEquals(R.string.posting_confirmed_other, label { put("confirmedApplicationId", 5); offer("REJECTED", "resultReason" to "CONFIRMED_OTHER") })
        assertEquals(R.string.posting_archived, label { put("status", "ARCHIVED") })
        assertEquals(R.string.posting_hold, label { put("status", "HOLD") })
        assertEquals(R.string.posting_closed, label(applied = true) { put("status", "CLOSED") })
        assertEquals(R.string.posting_canceled, label { offer("CANCELED", "canceledBy" to "POSTER") })
    }

    @Test fun 대타_긴급_발송() {
        assertEquals(BarButton(R.string.posting_apply_pay, BarAction.APPLY, "50,000원"), subModel { dispatch() }.button)
        assertEquals(BarAction.WITHDRAW, subModel { dispatch(); offer("APPLIED") }.button.action)
        assertEquals("일반 대타는 지원함", R.string.posting_applied, subModel { offer("APPLIED") }.button.label)
        assertEquals(R.string.posting_restricted, subModel { dispatch(); put("myRestriction", JSONObject().put("restrictedUntil", "2026-12-20T00:00:00Z")) }.button.label)
        assertEquals(R.string.posting_reapply_pay, subModel { dispatch(); offer("CANCELED", "canceledBy" to "WITHDRAW") }.button.label)
        assertEquals(R.string.posting_reapply, subModel(applied = true) { offer("REJECTED", "resultReason" to "CLOSED") }.button.label)
        assertEquals(R.string.posting_applied, subModel { offer("REJECTED", "resultReason" to "EXPIRED") }.button.label)
    }

    @Test fun 대타_안내_줄() {
        assertEquals(SubHint(R.string.posting_hint_dispatch, help = true), subModel { dispatch() }.hint)
        assertEquals(SubHint(R.string.posting_hint_pending_up, listOf("40,000원", "50,000원"), help = true), subModel { dispatch(); offer("APPLIED", "acceptedPay" to 40000) }.hint)
        assertEquals(SubHint(R.string.posting_hint_pending_down, listOf("60,000원"), help = true), subModel { dispatch(); offer("APPLIED", "acceptedPay" to 60000) }.hint)
        assertEquals(SubHint(R.string.posting_hint_hold), subModel { put("status", "HOLD") }.hint)
        assertEquals("버튼과 같은 말은 빼고 도움말만", SubHint(R.string.posting_hint_dispatch, help = true), subModel { dispatch(); put("confirmedApplicationId", 1) }.hint)
    }

    @Test fun 대타_급여_변경() {
        val p = subModel { dispatch(); put("payChangedAt", "2026-12-09T00:00:00Z"); put("prevPay", 40000) }.items.filterIsInstance<PostingItem.PayChange>().single()
        assertEquals("타임당 40,000원", p.before); assertEquals(" → 타임당 50,000원 · 올렸어요", p.after)
        assertTrue(subModel().items.none { it is PostingItem.PayChange })
    }

    @Test fun 대타_접수_기간은_기간의_마지막_날() {
        val b = subModel { put("classDate", "2026-12-11 ~ 12-12") }.deadline
        assertEquals("2026.12.12", b.end); assertEquals(DeadlineState.Counting(LocalDate.of(2026, 12, 12), true), b.state)
        assertNull(subModel(owner = true) { put("applicantStat", JSONObject().put("few", true)) }.deadline.applicants)
        assertEquals(ApplicantStat.Count(7), subModel { put("applicantStat", JSONObject().put("count", 7)) }.deadline.applicants)
    }

    // ── 공연 ──
    private val casting = JSONObject("""{"id":54,"title":"오디션","team":"지플롯","role":"무용수","schedule":"-","gender":"무관","height":"","headcount":0,"videoRequired":true,"awardPreferred":false,"status":"OPEN","images":null,"imageUrl":"/p.png",
        "details":{"deadline":"2026-12-31","source":"WEB","sourceName":"캐스틱","sourceUrl":"https://a.kr/1","age":"20~39세","fee":"협의","summary":"요약","collectedAt":"2026-12-10"}}""")
    private fun castingModel(edit: JSONObject.() -> Unit = {}) = JSONObject(casting.toString()).apply(edit).let { it to CastingDetailBuilder.build(it, now, false) }

    @Test fun 공연_머리와_본문() {
        val (_, m) = castingModel()
        assertEquals(listOf("D-21", "무용수", "영상 필수"), m.chips.map { it.text }); assertEquals(listOf("/p.png"), m.images)
        val v = m.items.values()
        assertEquals("미정", v[R.string.posting_f_show_date]); assertEquals("무용수 · 인원 미정", v[R.string.posting_f_role])
        assertEquals("무관 · 20~39세", v[R.string.posting_f_body]); assertEquals("아니오", v[R.string.posting_f_award]); assertEquals("필수", v[R.string.posting_f_video])
        assertEquals("협의", v[R.string.posting_f_fee]); assertEquals("캐스틱", v[R.string.posting_f_source])
        assertEquals("https://a.kr/1", m.items.filterIsInstance<PostingItem.Link>().single().url)
        assertTrue(m.items.last() is PostingItem.Note)
    }

    @Test fun 공연_버튼() {
        fun label(applied: Boolean = false, edit: JSONObject.() -> Unit = {}) = castingModel(edit).let { (c, m) -> CastingDetailBuilder.button(c, m, applied) }
        assertEquals(BarButton(R.string.posting_open_source, BarAction.OPEN_LINK), label())
        assertEquals(R.string.posting_apply_source, label { getJSONObject("details").put("applyUrl", "https://b.kr") }.label)
        assertEquals(BarButton(R.string.posting_no_source), label { getJSONObject("details").remove("sourceUrl") })
        assertEquals(R.string.posting_closed, label { put("status", "CLOSED") }.label)
        assertEquals(R.string.posting_applied, label(true) { getJSONObject("details").remove("source") }.label)
        assertEquals(BarAction.APPLY, label { getJSONObject("details").remove("source") }.action)
    }

    @Test fun 공연_마감일_없음() {
        val (_, m) = castingModel { getJSONObject("details").put("deadline", "-") }
        assertEquals("마감일 없음", m.items.values()[R.string.posting_f_deadline])
        assertEquals(DeadlineState.Open(R.string.posting_deadline_none), m.deadline.state)
        assertTrue("무기한이면 칩이 없다", m.chips.none { it.text == "마감일 없음" || it.text == "상시 모집" })
    }
}
