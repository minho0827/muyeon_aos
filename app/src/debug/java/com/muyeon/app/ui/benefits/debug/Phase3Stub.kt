package com.muyeon.app.ui.benefits.debug

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * ★ 2026-12-17 디버그 전용 가짜 서버(포인트 3차) — PointsStub 이 먼저 여기에 묻는다. 모르는 길이면 null(→ 2차 표).
 *   내 공고(끌어올리기 · 반려) · 공개 목록(대타 · 캐스팅 · 채용 강조) · 내 레슨 요청 201(재알림 · 다시 보내기).
 *   서버 계약(docs/plans/points-phase3-plan.md 1~3장) 모양 그대로. 스위치 꺼짐(config.phase3=false)이면 새 칸 없음 · 새 길 404.
 */
internal object Phase3Stub {
    private val SEOUL = ZoneId.of("Asia/Seoul")
    private fun now() = Instant.now()
    private fun midnight(): Instant = now().atZone(SEOUL).toLocalDate().plusDays(1).atStartOfDay(SEOUL).toInstant()
    private fun ago(h: Long) = now().minus(h, ChronoUnit.HOURS).toString()
    private val NOT_FOUND = 404 to """{"statusCode":404,"message":"Not Found"}"""

    fun route(method: String, path: String, query: String, sent: String): Pair<Int, String>? {
        val on = PointsStub.phase3
        return when {
            method == "GET" && path == "/me/postings/page" -> 200 to myPostings(on)
            method == "GET" && path == "/me/postings/archived/page" ->
                200 to """{"items":[],"hasMore":false,"nextCursor":null,"counts":{},"archivedCount":0,"totalApplicants":0}"""
            method == "POST" && BUMP.matches(path) -> if (!on) NOT_FOUND else bump(BUMP.find(path)!!.groupValues)
            method == "GET" && path == "/subs" -> 200 to subs(on)
            method == "GET" && path == "/casting/page" -> 200 to castings(on)
            method == "GET" && path == "/jobs/page" -> 200 to jobs(on)
            method == "GET" && path == "/jobs/categories" -> 200 to """{"items":[]}"""
            method == "GET" && path == "/quotes/201" -> 200 to quote(on)
            method == "GET" && path == "/quotes/201/recommendations" -> 200 to """{"teachers":[]}"""
            method == "POST" && path == "/quotes/201/remind" -> if (!on) NOT_FOUND else remind()
            method == "GET" && path == "/quotes/201/resend/preview" -> if (!on) NOT_FOUND else preview(query)
            method == "POST" && path == "/quotes/201/resend" -> if (!on) NOT_FOUND else resend(sent)
            else -> null
        }
    }

    private val BUMP = Regex("/me/postings/(job|sub|casting)/(\\d+)/bump")

    // ───────────── 내 공고 ─────────────

    private data class P(val kind: String, val id: Int, val title: String, val status: String, val region: String, val bumpedToday: Boolean = false, val reject: String? = null)

    private val POSTINGS = listOf(
        P("JOB", 11, "발레 강사 모집 · 강남 성인반", "OPEN", "서울 강남구"),
        P("SUB", 12, "토요일 오전 대타 · 마포 2타임", "OPEN", "서울 마포구", bumpedToday = true),
        P("CASTING", 13, "겨울 정기공연 무용수 모집", "CLOSED", "서울 종로구", reject = "공고 본문에 개인 연락처 포함"),
    ) + (14..22).map { P("JOB", it, "현대무용 강사 모집 $it", "OPEN", "경기 성남시 분당구") }

    private fun myPostings(on: Boolean): String {
        val items = JSONArray()
        POSTINGS.forEach { p ->
            val o = JSONObject().put("kind", p.kind).put("id", p.id).put("title", p.title).put("status", p.status).put("region", p.region)
                .put("genre", "발레").put("applicants", 3).put("views", 41).put("createdAt", ago(48)).put("updatedAt", ago(2)).put("deadline", "2026-12-31")
            if (on) {
                val uid = "${p.kind}-${p.id}"
                val done = p.bumpedToday || uid in PointsStub.stubBumped
                o.put("bumpCost", PointsStub.costOf("POSTING_BUMP", 300)).put("canBump", !done && p.status == "OPEN")
                    .put("bumpedAt", if (done) ago(1) else JSONObject.NULL)
                    .put("highlightUntil", if (done) now().plus(23, ChronoUnit.HOURS).toString() else JSONObject.NULL)
                    .put("nextBumpAt", if (done) midnight().toString() else JSONObject.NULL)
                o.put("highlighted", done)
            }
            // 반려는 스위치와 상관없이 늘 온다.
            if (p.reject != null) o.put("rejectedAt", ago(5)).put("rejectReason", p.reject).put("refunded", 200).put("refundedPoints", 200)
            items.put(o)
        }
        return JSONObject().put("items", items).put("hasMore", false).put("nextCursor", JSONObject.NULL)
            .put("counts", JSONObject().put("ALL", POSTINGS.size).put("OPEN", POSTINGS.count { it.status == "OPEN" }).put("HOLD", 0).put("CLOSED", 1))
            .put("archivedCount", 0).put("totalApplicants", 0).toString()
    }

    private fun bump(g: List<String>): Pair<Int, String> {
        val uid = g[1].uppercase() + "-" + g[2]
        val p = POSTINGS.firstOrNull { "${it.kind}-${it.id}" == uid } ?: return NOT_FOUND
        if (p.status != "OPEN") return 409 to """{"statusCode":409,"code":"BUMP_NOT_OPEN","message":"공개 중인 공고만 끌어올리기 가능"}"""
        if (p.bumpedToday || uid in PointsStub.stubBumped)
            return 409 to JSONObject().put("statusCode", 409).put("code", "BUMP_TODAY").put("message", "오늘 끌어올리기 완료 · 내일 다시")
                .put("nextBumpAt", midnight().toString()).toString()
        val bal = PointsStub.stubBalance
        val cost = PointsStub.costOf("POSTING_BUMP", 300)
        if (bal < cost) return short("POSTING_BUMP", "공고 끌어올리기", cost, bal)
        PointsStub.stubBalance = bal - cost
        PointsStub.stubBumped += uid
        return 201 to JSONObject().put("bumpedAt", now().toString()).put("highlightUntil", now().plus(24, ChronoUnit.HOURS).toString())
            .put("nextBumpAt", midnight().toString()).put("charged", cost).put("balance", bal - cost).toString()
    }

    private fun short(feature: String, label: String, need: Long, bal: Long): Pair<Int, String> =
        402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", feature)
            .put("required", need).put("balance", bal).put("shortfall", need - bal).put("label", label)
            .put("message", "포인트 부족 · $label ${need}P · ${need - bal}P 더 필요")
            .put("quick", JSONArray().put(q("comment", "스타일 댓글 쓰기", 100)).put(q("attendance", "출석 체크", 10)).put(q("draw", "오늘의 포인트 뽑기", 50)))
            .toString()

    private fun q(code: String, title: String, amount: Int) = JSONObject().put("code", code).put("title", title).put("amount", amount)

    // ───────────── 공개 목록 ─────────────

    private fun subs(on: Boolean): String {
        val a = JSONArray()
        (1..8).forEach { i ->
            val o = JSONObject().put("id", 500 + i).put("title", if (i == 1) "토요일 오전 대타 · 마포 2타임" else "평일 저녁 대타 $i").put("academy", "무용연 발레 $i")
                .put("region", "서울 마포구").put("genre", "발레").put("target", "ADULT").put("scheduleType", "ONCE").put("classCount", 2)
                .put("classDate", "2026-12-20").put("classTime", "10:00~12:00").put("salary", "W4_5")
            if (on) o.put("highlighted", i == 1)
            a.put(o)
        }
        return a.toString()
    }

    private fun castings(on: Boolean): String {
        val a = JSONArray()
        (1..6).forEach { i ->
            val o = JSONObject().put("id", 700 + i).put("title", if (i == 1) "겨울 정기공연 무용수 모집" else "창작 공연 캐스팅 $i").put("team", "무용연 컴퍼니")
                .put("genre", "현대무용").put("details", JSONObject().put("deadline", "2026-12-28"))
            if (on) o.put("highlighted", i == 1)
            com.muyeon.app.ui.cover.debug.CoverStub.decorate(o, "현대무용")
            com.muyeon.app.ui.cover.debug.CoverStub.decorate(o, "발레")
            a.put(o)
        }
        return JSONObject().put("items", a).put("hasMore", false).put("nextCursor", JSONObject.NULL).toString()
    }

    private fun jobs(on: Boolean): String {
        val a = JSONArray()
        (1..8).forEach { i ->
            val o = JSONObject().put("id", 900 + i).put("title", if (i == 1) "발레 강사 모집 · 강남 성인반" else "필라테스 강사 모집 $i").put("academy", "무용연 발레")
                .put("genre", "발레").put("region", "서울 강남구").put("days", "월 · 수").put("time", "19:00~21:00").put("salary", "W4_5")
                .put("fields", JSONArray()).put("details", JSONObject().put("deadline", "2026-12-30")).put("createdAt", ago(24 * 10))
            if (on) o.put("highlighted", i == 1)
            com.muyeon.app.ui.cover.debug.CoverStub.decorate(o, "발레")
            a.put(o)
        }
        return JSONObject().put("items", a).put("hasMore", false).put("nextCursor", JSONObject.NULL).toString()
    }

    // ───────────── 내 레슨 요청 201 ─────────────

    private fun quote(on: Boolean): String {
        val q = JSONObject().put("id", 201).put("categoryId", "ballet").put("region", "서울 강남구").put("status", "OPEN")
            .put("createdAt", ago(20)).put("expiresAt", now().plus(29, ChronoUnit.DAYS).toString())
            .put("describedAnswers", JSONArray().put(JSONObject().put("questionId", "goal").put("label", "수업 목적").put("value", "성인 취미 발레")))
        val o = JSONObject().put("quote", q).put("responses", JSONArray())
        if (on) o.put("stats", JSONObject().put("notifiedCount", 34).put("seenCount", 12))
        return o.toString()
    }

    private fun remind(): Pair<Int, String> {
        if (PointsStub.stubRemindDone) return 409 to """{"statusCode":409,"code":"REMIND_DONE_TODAY","message":"오늘 재알림 완료 · 내일 다시"}"""
        val bal = PointsStub.stubBalance
        if (bal < 100) return short("REMIND", "재알림", 100, bal)
        PointsStub.stubBalance = bal - 100
        PointsStub.stubRemindDone = true
        return 200 to JSONObject().put("sent", 5).put("charged", PointsStub.costOf("REMIND", 100)).toString()
    }

    private fun countOf(regions: List<String>, nationwide: Boolean, gender: Boolean, similar: Boolean): Int {
        if (PointsStub.config.resendZero) return 0
        return (if (nationwide) 42 else regions.size * 6) + (if (gender) 3 else 0) + (if (similar) 5 else 0)
    }

    private fun preview(query: String): Pair<Int, String> {
        if (PointsStub.stubBoostFails < PointsStub.config.boostFail) {
            PointsStub.stubBoostFails += 1
            return 500 to """{"statusCode":500,"message":"서버 점검 중"}"""
        }
        val m = query.split("&").filter { it.contains("=") }.associate { it.substringBefore("=") to java.net.URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        val regions = m["regions"]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        val n = countOf(regions, m["nationwide"] == "true", m["genderAny"] == "true", m["similarGenres"] == "true")
        return 200 to JSONObject().put("newRecipients", n).put("cost", PointsStub.costOf("LESSON_REQUEST_BROADCAST", 500)).put("left", PointsStub.stubResendLeft)
            .put("nextAt", if (PointsStub.stubResendToday) midnight().toString() else JSONObject.NULL)
            .put("stats", JSONObject().put("notifiedCount", 34).put("seenCount", 12).put("quoteCount", 0)).toString()
    }

    private fun resend(sent: String): Pair<Int, String> {
        if (PointsStub.stubResendLeft <= 0) return 409 to """{"statusCode":409,"code":"RESEND_LIMIT","message":"다시 보내기 3번 모두 사용","left":0}"""
        if (PointsStub.stubResendToday) return 409 to JSONObject().put("statusCode", 409).put("code", "RESEND_TODAY").put("message", "오늘 다시 보내기 완료 · 내일 다시").put("nextAt", midnight().toString()).toString()
        val b = runCatching { JSONObject(sent) }.getOrDefault(JSONObject())
        val regions = b.optJSONArray("regions")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val n = countOf(regions, b.optBoolean("nationwide"), b.optBoolean("genderAny"), b.optBoolean("similarGenres"))
        val bal = PointsStub.stubBalance
        if (n <= 0) return 201 to JSONObject().put("sent", 0).put("charged", 0).put("message", "조건에 맞는 새 강사님 없음").toString()
        val cost = PointsStub.costOf("LESSON_REQUEST_BROADCAST", 500)
        if (bal < cost) return short("LESSON_REQUEST_BROADCAST", "구인 알림", cost, bal)
        PointsStub.stubBalance = bal - cost
        PointsStub.stubResendLeft -= 1
        PointsStub.stubResendToday = true
        return 200 to JSONObject().put("sent", n).put("charged", cost).put("balance", bal - cost).put("left", PointsStub.stubResendLeft).toString()
    }
}

/** ★ 12-18 파워 가짜 서버(PowerStub)가 내 공고 목록에 파워 칸을 덧붙일 때 쓴다. */
internal object Phase3StubAccess {
    fun postings(): String? = Phase3Stub.route("GET", "/me/postings/page", "", "")?.second
}
