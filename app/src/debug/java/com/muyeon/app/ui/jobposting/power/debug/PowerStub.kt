package com.muyeon.app.ui.jobposting.power.debug

import com.muyeon.app.ui.benefits.debug.PointsStub
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * ★ 2026-12-18 디버그 전용 가짜 서버(파워 공고) — PointsStub 이 가장 먼저 여기에 묻는다. 모르는 길이면 null.
 *   기획 '서버 확정 API' 모양 그대로. [on] false = 스위치 꺼짐(새 길 404 · 칸 없음).
 */
object PowerStub {
    @Volatile var on = true
    @Volatile var seen = false
    val sent: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    private val active = mutableMapOf<Int, Pair<Instant, JSONObject>>()
    private val NOT_FOUND = 404 to """{"statusCode":404,"message":"Not Found"}"""
    private val POWER = Regex("/me/postings/job/(\\d+)/power")
    private val STYLE = Regex("/me/postings/job/(\\d+)/power-style")

    fun reset(on: Boolean, seen: Boolean) {
        this.on = on; this.seen = seen; sent.clear(); active.clear()
        active[11] = Instant.now().plus(20, ChronoUnit.HOURS) to JSONObject().put("anim", "C").put("color", "sky").put("icon", "crown").put("outline", "yellow").put("text", "cream")
        active[14] = Instant.now().minus(3, ChronoUnit.HOURS) to JSONObject().put("anim", "A").put("color", "coral").put("icon", "bolt")
    }

    fun route(method: String, path: String, body: String): Pair<Int, String>? = when {
        method == "GET" && path == "/me/power-guide" -> if (!on) NOT_FOUND else 200 to """{"seen":$seen}"""
        method == "POST" && path == "/me/power-guide/seen" -> if (!on) NOT_FOUND else { seen = true; 200 to """{"seen":true}""" }
        method == "GET" && path == "/quotes/recruit-prefill/power-demo" -> 200 to JSONObject().put("job", JSONObject()
            .put("form", JSONObject().put("title", "발레 강사 모집 · 강남 성인반").put("genre", "발레").put("region", "서울 강남구").put("regionCode", "11680")
                .put("deadline", "2026-12-30").put("salary", "W4_5").put("workTime", "19:00 ~ 21:00").put("description", "성인 발레 기초반 강사님을 찾습니다."))
            .put("fields", JSONArray().put("HOBBY")).put("workDays", JSONArray().put("월").put("수"))).toString()
        method == "GET" && path == "/jobs/power" -> if (!on) NOT_FOUND else 200 to rail()
        method == "POST" && path == "/jobs" && body.contains("\"power\":true") -> createPower(body)
        method == "GET" && path == "/me/postings/page" -> com.muyeon.app.ui.benefits.debug.Phase3StubAccess.postings()?.let { 200 to decorate(it) }
        method == "PATCH" && STYLE.matches(path) -> if (!on) NOT_FOUND else changeStyle(STYLE.find(path)!!.groupValues[1].toInt(), body)
        method == "POST" && POWER.matches(path) -> if (!on) NOT_FOUND else repost(POWER.find(path)!!.groupValues[1].toInt(), body)
        else -> null
    }

    private fun card(id: Int, title: String, genre: String, salary: String, style: JSONObject) = JSONObject().put("id", id).put("title", title).put("academy", "무용연 발레")
        .put("genre", genre).put("region", "서울 강남구").put("days", "월·수").put("time", "19:00").put("salary", salary).put("fields", JSONArray())
        .put("details", JSONObject().put("deadline", "2026-12-30")).put("createdAt", Instant.now().minus(2, ChronoUnit.DAYS).toString())
        .put("powerUntil", Instant.now().plus(10, ChronoUnit.HOURS).toString()).put("powerStyle", style)

    private fun rail(): String = JSONObject().put("items", JSONArray()
        .put(card(901, "발레 강사 모집 · 강남 성인반", "발레", "W4_5", JSONObject().put("anim", "B").put("color", "orange").put("icon", "mega")))
        .put(card(951, "현대무용 강사 모집 · 주말반", "현대무용", "W3_4", JSONObject().put("anim", "A").put("color", "lavender").put("icon", "star")))
        .put(card(952, "한국무용 입시반 강사", "한국무용", "W5_6", JSONObject().put("anim", "C").put("color", "sky").put("icon", "crown").put("outline", "yellow").put("text", "cream"))),
    ).toString()

    private fun createPower(body: String): Pair<Int, String> {
        if (!on) return 201 to """{"id":960}""" // 꺼짐이면 power 를 버리고 보통 공고만.
        sent += body
        android.util.Log.i("PowerStub", "create power " + (JSONObject(body).optJSONObject("powerStyle")?.toString() ?: "-"))
        val bal = PointsStub.currentBalance()
        if (bal < 500) return 402 to JSONObject().put("statusCode", 402).put("code", "POINTS_SHORT").put("feature", "POSTING_POWER")
            .put("required", 500).put("balance", bal).put("shortfall", 500 - bal).put("label", "파워 공고")
            .put("message", "포인트 부족 · 파워 공고 500P · ${500 - bal}P 더 필요")
            .put("quick", JSONArray().put(JSONObject().put("code", "attendance").put("title", "출석 체크").put("amount", 10))).toString()
        PointsStub.addBalance(-500)
        val style = JSONObject(body).optJSONObject("powerStyle") ?: JSONObject()
        return 201 to JSONObject().put("id", 960).put("powerUntil", Instant.now().plus(24, ChronoUnit.HOURS).toString()).put("powerStyle", style).put("charged", 500).toString()
    }

    private fun decorate(text: String): String {
        val o = JSONObject(text)
        val items = o.optJSONArray("items") ?: return text
        for (i in 0 until items.length()) {
            val it = items.getJSONObject(i)
            if (!on || it.optString("kind") != "JOB") continue
            val id = it.optInt("id")
            val a = active[id]
            val live = a != null && a.first.isAfter(Instant.now())
            it.put("powerUntil", a?.first?.toString() ?: JSONObject.NULL).put("powerStyle", a?.second ?: JSONObject.NULL)
                .put("powerActive", live).put("canPower", !live && it.optString("status") == "OPEN").put("powerCost", 300)
        }
        return o.toString()
    }

    private fun changeStyle(id: Int, body: String): Pair<Int, String> {
        sent += "PATCH $id $body"
        val a = active[id] ?: return NOT_FOUND
        val style = JSONObject(body).optJSONObject("powerStyle") ?: return 400 to """{"statusCode":400,"code":"POWER_STYLE_REQUIRED","message":"모양 필요"}"""
        active[id] = a.first to style
        return 200 to JSONObject().put("powerUntil", a.first.toString()).put("powerStyle", style).put("powerActive", a.first.isAfter(Instant.now())).toString()
    }

    private fun repost(id: Int, body: String): Pair<Int, String> {
        sent += "POST $id $body"
        val a = active[id]
        if (a != null && a.first.isAfter(Instant.now())) return 409 to JSONObject().put("statusCode", 409).put("code", "POWER_ACTIVE").put("message", "이미 파워 공고 중").toString()
        val bal = PointsStub.currentBalance()
        if (bal < 300) return 402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", "POSTING_POWER")
            .put("required", 300).put("balance", bal).put("shortfall", 300 - bal).put("label", "파워 공고").put("message", "포인트 부족")
            .put("quick", JSONArray().put(JSONObject().put("code", "attendance").put("title", "출석 체크").put("amount", 10))).toString()
        PointsStub.addBalance(-300)
        val style = JSONObject(body.ifBlank { "{}" }).optJSONObject("powerStyle") ?: a?.second ?: JSONObject()
        val until = Instant.now().plus(24, ChronoUnit.HOURS)
        active[id] = until to style
        return 200 to JSONObject().put("powerUntil", until.toString()).put("powerStyle", style).put("charged", 300).put("balance", PointsStub.currentBalance()).toString()
    }
}
