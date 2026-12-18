package com.muyeon.app.ui.entitlement

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-16 PaywallRouter — reason × metric 표 · 예전 code(entitlement 없음) 호환 · 공고 경로 안전 검사. */
class PaywallRouterTest {
    private fun ent(metric: String, reason: String, allowed: Boolean = false) =
        JSONObject().put("metric", metric).put("allowed", allowed).put("reason", reason).put("limit", 3).put("used", 3).put("remaining", 0)
    private val paths = JSONObject().put("paths", JSONObject().put("JOB", "/jobs/create?prefill=9").put("SUB", "/subs/create?prefill=9"))

    // MARK: 새 서버(entitlement 묶음)

    @Test fun `MEMBERSHIP_ONLY x 여러 강사 요청 = 강사 1대1 · 멤버십`() {
        val s = PaywallRouter.fromError("QUOTE_DIRECT_ONLY", "강사 골라 1:1", null, ent("LESSON_REQUEST_BROADCAST", "MEMBERSHIP_ONLY"))!!
        assertEquals(PaywallKind.DIRECT_ONLY, s.kind)
        assertEquals(listOf(PaywallAction.TEACHERS, PaywallAction.MEMBERSHIP), s.actions)
        assertEquals("서버 문구 그대로", "강사 골라 1:1", s.message)
    }

    @Test fun `LIMIT_REACHED x 1대1 + data paths = 멤버십 · 채용 · 대타`() {
        val s = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", "다 씀", paths, ent("LESSON_REQUEST", "LIMIT_REACHED"))!!
        assertEquals(PaywallKind.LESSON_LIMIT, s.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.POST_JOB, PaywallAction.POST_SUB), s.actions)
        assertEquals("/jobs/create?prefill=9", s.jobPath)
        assertEquals("/subs/create?prefill=9", s.subPath)
    }

    @Test fun `LIMIT_REACHED 에 paths 없으면(일반 회원) 멤버십만`() {
        val s = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", "다 씀", JSONObject().put("audience", "GENERAL"), ent("LESSON_REQUEST", "LIMIT_REACHED"))!!
        assertEquals(listOf(PaywallAction.MEMBERSHIP), s.actions)
    }

    @Test fun `MEMBERSHIP_ONLY x 1대1(일반 한도 0) = 멤버십만`() {
        val s = PaywallRouter.fromError(null, null, null, ent("LESSON_REQUEST", "MEMBERSHIP_ONLY"))!!
        assertEquals(PaywallKind.LESSON_LIMIT, s.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), s.actions)
        assertNull("문구 없으면 화면 기본 문구", s.message)
    }

    @Test fun `그 밖의 항목 — LIMIT_REACHED 는 LIMIT, MEMBERSHIP_ONLY 는 MEMBERSHIP_ONLY`() {
        val limit = PaywallRouter.fromError("POSTING_MEMBERSHIP_REQUIRED", "한도", null, ent("POSTING_JOB", "LIMIT_REACHED"))!!
        assertEquals(PaywallKind.LIMIT, limit.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), limit.actions)
        val only = PaywallRouter.fromError("SUB_DISPATCH_LIMIT", "멤버십", null, ent("SUB_DISPATCH", "MEMBERSHIP_ONLY"))!!
        assertEquals(PaywallKind.MEMBERSHIP_ONLY, only.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), only.actions)
    }

    @Test fun `SIGNUP_REQUIRED = 회원가입 (metric 상관없이)`() {
        for (m in listOf("LESSON_REQUEST", "LESSON_REQUEST_BROADCAST")) {
            val s = PaywallRouter.fromError("QUOTE_DIRECT_ONLY", "가입 먼저", null, ent(m, "SIGNUP_REQUIRED"))!!
            assertEquals(PaywallKind.SIGNUP, s.kind)
            assertEquals(listOf(PaywallAction.SIGNUP), s.actions)
        }
    }

    @Test fun `entitlement 가 있으면 예전 code 보다 우선`() {
        // 예전 code 는 QUOTE_DIRECT_ONLY 지만 묶음은 가입 필요.
        val s = PaywallRouter.fromError("QUOTE_DIRECT_ONLY", null, null, ent("LESSON_REQUEST", "SIGNUP_REQUIRED"))!!
        assertEquals(PaywallKind.SIGNUP, s.kind)
    }

    @Test fun `허용·OK·모르는 reason 은 시트 없음`() {
        assertNull(PaywallRouter.fromError("X", null, null, ent("LESSON_REQUEST", "OK", allowed = true)))
        assertNull(PaywallRouter.fromError("X", null, null, ent("LESSON_REQUEST", "WHATEVER")))
    }

    // MARK: 예전 서버(entitlement 없음)

    @Test fun `예전 QUOTE_DIRECT_ONLY = 1대1 안내`() {
        val s = PaywallRouter.fromError("QUOTE_DIRECT_ONLY", "1:1 로", JSONObject().put("teachersPath", "/teachers"), null)!!
        assertEquals(PaywallKind.DIRECT_ONLY, s.kind)
        assertEquals(listOf(PaywallAction.TEACHERS, PaywallAction.MEMBERSHIP), s.actions)
        assertEquals("1:1 로", s.message)
    }

    @Test fun `예전 LESSON_REQUEST_LIMIT — 원장·공연팀은 paths 없어도 공고 버튼(기본 경로)`() {
        val s = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", "다 씀", JSONObject().put("tier", JSONObject.NULL).put("limit", 3), null)!!
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.POST_JOB, PaywallAction.POST_SUB), s.actions)
        assertEquals(PaywallSheet.JOB_CREATE, s.jobPath)
        assertEquals(PaywallSheet.SUB_CREATE, s.subPath)
        val noData = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", null, null, null)!!
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.POST_JOB, PaywallAction.POST_SUB), noData.actions)
    }

    @Test fun `예전 LESSON_REQUEST_LIMIT — 일반 회원(audience GENERAL)은 멤버십만`() {
        val s = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", "다 씀", JSONObject().put("audience", "GENERAL").put("limit", 2), null)!!
        assertEquals(listOf(PaywallAction.MEMBERSHIP), s.actions)
    }

    @Test fun `예전 LESSON_REQUEST_LIMIT — 서버 paths 를 그대로 쓴다`() {
        val s = PaywallRouter.fromError("LESSON_REQUEST_LIMIT", null, paths, null)!!
        assertEquals("/jobs/create?prefill=9", s.jobPath)
    }

    @Test fun `예전 POSTING_MEMBERSHIP_REQUIRED = 공고 종류별 한도 · 멤버십`() {
        val s = PaywallRouter.fromError("POSTING_MEMBERSHIP_REQUIRED", null, JSONObject().put("kind", "CASTING").put("tier", "BASIC"), null)!!
        assertEquals(PaywallKind.LIMIT, s.kind)
        assertEquals(EntitlementMetric.POSTING_CASTING, s.metric)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), s.actions)
        val noData = PaywallRouter.fromError("POSTING_MEMBERSHIP_REQUIRED", null, null, null)!!
        assertEquals(EntitlementMetric.POSTING_JOB, noData.metric)
    }

    @Test fun `판정과 무관한 code 는 null`() {
        for (c in listOf("RECRUIT_CHECK", "RECRUIT_REDIRECT", "QUOTE_CHAT_EXISTS", "QUOTE_ANSWERS_INVALID", null)) {
            assertNull(c, PaywallRouter.fromError(c, "m", null, null))
        }
    }

    @Test fun `빈 문구는 null(화면 기본 문구)`() {
        assertNull(PaywallRouter.fromError("QUOTE_DIRECT_ONLY", "  ", null, null)!!.message)
    }

    // MARK: 미리 본 판정 · 경로

    @Test fun `fromItem — 막힌 항목만 시트`() {
        val blocked = EntitlementItem("LESSON_REQUEST_BROADCAST", false, "MEMBERSHIP_ONLY", "MONTH", 3, 0, 0)
        assertEquals(PaywallKind.DIRECT_ONLY, PaywallRouter.fromItem(blocked)?.kind)
        assertNull(PaywallRouter.fromItem(blocked.copy(allowed = true, reason = "OK")))
        assertNull(PaywallRouter.fromItem(null))
    }

    @Test fun `safePath — 기대한 화면과 쿼리만 받는다`() {
        assertEquals("/jobs/create?prefill=1", PaywallRouter.safePath(" /jobs/create?prefill=1 ", "/jobs/create"))
        assertEquals("/jobs/create", PaywallRouter.safePath("/jobs/create", "/jobs/create"))
        assertEquals("/jobs/create", PaywallRouter.safePath("/evil", "/jobs/create"))
        assertEquals("/jobs/create", PaywallRouter.safePath("/jobs/create?a='x'", "/jobs/create"))
        assertEquals("/jobs/create", PaywallRouter.safePath("/jobs/create?a=1 b", "/jobs/create"))
        assertEquals("/jobs/create", PaywallRouter.safePath(null, "/jobs/create"))
    }

    // MARK: 채팅 인원 · 레슨 개수(2026-12-16 범위 추가)

    @Test fun `채팅 인원 LIMIT_REACHED = 멤버십만 · RECRUIT_CHAT TEACHER_CHAT 같은 시트`() {
        for (m in listOf("RECRUIT_CHAT", "TEACHER_CHAT")) {
            val s = PaywallRouter.fromError("RECRUIT_CHAT_LIMIT", "이번 달 3명", null, ent(m, "LIMIT_REACHED"))!!
            assertEquals(PaywallKind.CHAT_LIMIT, s.kind)
            assertEquals(listOf(PaywallAction.MEMBERSHIP), s.actions)
            assertEquals("이번 달 3명", s.message)
        }
        val only = PaywallRouter.fromError("RECRUIT_CHAT_LIMIT", null, null, ent("RECRUIT_CHAT", "MEMBERSHIP_ONLY"))!!
        assertEquals(PaywallKind.MEMBERSHIP_ONLY, only.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), only.actions)
    }

    @Test fun `레슨 개수 = 멤버십 · 레슨 관리 (reason 둘 다)`() {
        val limit = PaywallRouter.fromError("LESSON_MEMBERSHIP_REQUIRED", "레슨 1개까지", null, ent("LESSON", "LIMIT_REACHED"))!!
        assertEquals(PaywallKind.LESSON_COUNT, limit.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.LESSON_MANAGE), limit.actions)
        val only = PaywallRouter.fromError("LESSON_MEMBERSHIP_REQUIRED", null, null, ent("LESSON", "MEMBERSHIP_ONLY"))!!
        assertEquals(PaywallKind.MEMBERSHIP_ONLY, only.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.LESSON_MANAGE), only.actions)
    }

    @Test fun `레슨 개수 — data paths 가 와도 공고 버튼 대신 레슨 관리`() {
        val s = PaywallRouter.fromError("LESSON_MEMBERSHIP_REQUIRED", null, paths, ent("LESSON", "LIMIT_REACHED"))!!
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.LESSON_MANAGE), s.actions)
    }

    @Test fun `예전 RECRUIT_CHAT_LIMIT · LESSON_MEMBERSHIP_REQUIRED(entitlement 없음)도 같은 시트`() {
        val chat = PaywallRouter.fromError("RECRUIT_CHAT_LIMIT", null, JSONObject().put("tier", JSONObject.NULL).put("limit", 3).put("used", 3), null)!!
        assertEquals(PaywallKind.CHAT_LIMIT, chat.kind)
        assertEquals(EntitlementMetric.RECRUIT_CHAT, chat.metric)
        assertEquals(listOf(PaywallAction.MEMBERSHIP), chat.actions)
        assertNull("문구 없으면 기본 문구", chat.message)
        val lesson = PaywallRouter.fromError("LESSON_MEMBERSHIP_REQUIRED", "레슨 한도", JSONObject().put("limit", 1), null)!!
        assertEquals(PaywallKind.LESSON_COUNT, lesson.kind)
        assertEquals(listOf(PaywallAction.MEMBERSHIP, PaywallAction.LESSON_MANAGE), lesson.actions)
        assertEquals("레슨 한도", lesson.message)
    }
}
