package com.muyeon.app.ui.ailesson.debug

import android.util.Log
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.ui.common.NativeHttp
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-16 디버그 전용 가짜 서버(AI 레슨 만들기) — BitStub 과 같은 방식: 네이티브 OkHttp 두 개에 끼워 모든 요청에 직접 답한다.
 *   운영 서버로 아무것도 나가지 않는다. 앱 프로세스가 끝나면 풀린다.
 */
object AiLessonStub {
    data class Config(
        /** ok | empty(장르 없음) | off(enabled=false) */
        val templates: String = "ok",
        /** 두 번째 템플릿 요청부터(첫 요청 = 내 레슨 버튼 판단) 실패: none | error(500) | network(연결 끊김) */
        val templatesFail: String = "none",
        val failTimes: Int = 1,
        /** none | error | network — 초안 만들기 실패(failTimes 번) */
        val draftFail: String = "none",
        val draftDelayMs: Long = 0,
        val reward: Boolean = true,
        /** 소개 글 12줄·긴 단어 */
        val longBody: Boolean = false,
        /** ★ 12-17 비트 기본 이미지 GET /default-covers: none(404 = 지금 운영 그대로) | on(9분야 × 5장) | off(enabled:false) */
        val beet: String = "none",
        /** ★ 12-18 강사·무용수 프로필 등록 여부(GET /lesson-templates profileReady) — 기본 true(기존 시험 그대로). */
        val profileReady: Boolean = true,
    )

    @Volatile var config = Config()
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    const val TAG = "AiLessonStub"
    private var installed = false
    private var templateCalls = 0
    private var draftFails = 0
    private var drafts = 0
    private var rewrites = 0
    private var created = false

    @Synchronized fun install() {
        if (installed) return
        val stub = Interceptor(::answer)
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
        installed = true
    }

    @Synchronized fun reset() {
        calls.clear(); templateCalls = 0; draftFails = 0; drafts = 0; rewrites = 0; created = false
    }

    fun count(prefix: String) = calls.count { it.startsWith(prefix) }

    fun lastCreateBody(): JSONObject? =
        calls.lastOrNull { it.startsWith("POST /lesson-products ") }?.removePrefix("POST /lesson-products ")?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path $sent".trim()
        Log.i(TAG, "${req.method} $path ${sent.take(300)}")
        if (path.endsWith("/draft") && config.draftDelayMs > 0) Thread.sleep(config.draftDelayMs)
        val (code, text) = synchronized(this) { route(req.method, path, sent) }
        if (code == -1) throw java.io.IOException("stub offline")
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private fun fail(kind: String): Pair<Int, String> = if (kind == "network") -1 to "" else 500 to """{"message":"서버 점검 중"}"""

    private fun templates(): String {
        if (config.templates == "empty") return """{"enabled":true,"version":1,"profileReady":${config.profileReady},"genres":[]}"""
        val t = { id: Int, title: String, badge: String?, level: String, targets: String, format: String, min: Int, made: Boolean ->
            JSONObject().put("id", id).put("title", title).put("summary", "$title 요약").put("badge", badge ?: JSONObject.NULL)
                .put("level", level).put("targets", JSONArray(targets.split(","))).put("format", format).put("durationMin", min).put("made", made)
        }
        val ballet = JSONArray().put(t(101, "성인 취미 발레 입문", "인기", "입문", "성인", "1:1", 60, false))
            .put(t(102, "바른 자세 발레 스트레칭", null, "입문", "성인", "소그룹", 50, false))
            .put(t(108, "원데이 발레 체험", "새로", "입문", "성인", "그룹", 60, true))
        val modern = JSONArray().put(t(301, "현대무용 입시 기초", null, "입시", "중고등", "1:1", 90, false))
            .put(t(302, "컨템포러리 즉흥 클래스", null, "중급", "성인", "그룹", 60, false))
        return JSONObject().put("enabled", config.templates != "off").put("version", 1).put("profileReady", config.profileReady).put(
            "genres", JSONArray()
                .put(JSONObject().put("code", "ballet").put("name", "발레").put("templates", ballet))
                .put(JSONObject().put("code", "contemporary").put("name", "현대무용").put("templates", modern))
                .put(JSONObject().put("code", "korean").put("name", "한국무용").put("templates", JSONArray())),
        ).toString()
    }

    private val MY_INFO = """{"chips":[
        {"key":"career","label":"경력","value":"국립발레단 10년"},
        {"key":"region","label":"지역","value":"서울 마포구"},
        {"key":"style","label":"수업 스타일","value":"기초를 꼼꼼히"},
        {"key":"photos","label":"사진","value":"프로필 · 스타일 3장"},
        {"key":"availability","label":"수업 가능","value":"화 · 목 저녁 · 토 오전"}],
        "photos":["https://stub.invalid/p1.jpg","https://stub.invalid/p2.jpg","https://stub.invalid/p3.jpg"],
        "schedule":[{"dayOfWeek":2,"startTime":"19:00"},{"dayOfWeek":4,"startTime":"19:00"},{"dayOfWeek":6,"startTime":"10:00"}]}"""

    private fun draft(): String {
        drafts++
        val desc = if (config.longBody) (1..12).joinToString("\n") { "$it 번째 줄 아주아주긴단어슈퍼울트라롱단어플리에턴아웃그랑바뜨망" }
        else "국립발레단 10년 경력 강사와 기본 자세부터 꼼꼼하게 차근차근."
        return JSONObject().put("draftId", "8f2c1a7e-0000-4000-8000-00000000000$drafts").put("redoLeft", 4 - drafts)
            .put("title", if (drafts == 1) "성인 취미 발레 입문" else "성인 취미 발레 입문 $drafts")
            .put("description", desc)
            .put("recommendFor", JSONArray(listOf("처음 배우는 성인", "1:1로 꼼꼼히 배우고 싶은 분")))
            .put("curriculum", JSONArray(listOf("바 기초", "포지션", "센터", "턴 기초")))
            .put("preparation", "레오타드 · 타이즈 · 발레 슈즈")
            .put("promo", JSONObject().put("text", "발레 처음이어도 괜찮아요. 1:1로 기본 자세부터 천천히").put("hashtags", JSONArray(listOf("#성인발레", "#발레입문"))))
            .toString()
    }

    /** ★ 12-18 다른 가짜 서버(PointsStub — 혜택 미션 [AI로 레슨 만들기])가 /lesson-templates 만 이쪽으로 넘긴다. */
    fun routeLessonTemplates(method: String, path: String, sent: String): Pair<Int, String>? =
        if (path.startsWith("/lesson-templates")) synchronized(this) { route(method, path, sent) } else null

    private fun route(method: String, path: String, sent: String): Pair<Int, String> = when {
        method == "GET" && path == "/lesson-templates" -> {
            templateCalls++
            if (templateCalls >= 2 && templateCalls - 1 <= config.failTimes && config.templatesFail != "none") fail(config.templatesFail)
            else 200 to templates()
        }
        method == "GET" && path == "/lesson-templates/my-info" -> 200 to MY_INFO
        method == "GET" && path == "/default-covers" && config.beet != "none" -> {
            com.muyeon.app.ui.cover.debug.CoverStub.on = config.beet == "on"
            com.muyeon.app.ui.cover.debug.CoverStub.route(method, path, sent) ?: (404 to """{"message":"stub"}""")
        }
        method == "POST" && path.endsWith("/draft") -> {
            if (config.draftFail != "none" && draftFails < config.failTimes) { draftFails++; fail(config.draftFail) } else 200 to draft()
        }
        method == "POST" && path.endsWith("/rewrite") -> {
            rewrites++
            val field = JSONObject(sent).optString("field")
            val v: Any = when (field) {
                "recommendFor", "curriculum" -> JSONArray(listOf("다시 쓴 줄 $rewrites", "두 번째 줄"))
                else -> "다시 쓴 $field $rewrites"
            }
            200 to JSONObject().put("value", v).toString()
        }
        method == "POST" && path.endsWith("/feedback") -> 200 to "{}"
        method == "POST" && path == "/lesson-products" -> {
            created = true
            200 to JSONObject().put("id", 99).put("status", "ACTIVE").put("reward", if (config.reward) JSONObject().put("points", 300) else JSONObject.NULL).toString()
        }
        method == "GET" && path == "/lesson-products/mine" -> 200 to (
            if (created) """[{"id":99,"title":"AI로 만든 레슨","genre":"발레","price":50000,"status":"ACTIVE","images":[]}]""" else "[]")
        method == "GET" && path == "/lesson-products/archived" -> 200 to "[]"
        method == "POST" && path == "/uploads/image" -> 200 to """{"url":"https://stub.invalid/up.jpg"}"""
        else -> 404 to """{"message":"stub"}"""
    }
}
