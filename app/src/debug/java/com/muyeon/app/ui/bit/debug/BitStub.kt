package com.muyeon.app.ui.bit.debug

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
 * ★ 2026-12-15 디버그 전용 가짜 서버(비트 v3) — QuoteGateStub 와 같은 방식: 네이티브 OkHttp 두 개에 끼워 모든 요청에 직접 답한다.
 *   설문(class + detail 두 질문) · 힌트 풀(40개, weight·group) · home · refine(2문항 → DONE) · POST /quotes(본문 기록).
 *   운영 서버로 아무것도 나가지 않는다. 앱을 완전히 끄면 풀린다.
 */
object BitStub {
    data class Config(
        /** ok | fail(502) | limit(429) | disabled(503) | done(바로 DONE) */
        val refine: String = "ok",
        /** 답·compose 응답 지연(ms) — 연타 시험. */
        val delayMs: Long = 0,
        val homeEnabled: Boolean = true,
        /** 정리 글을 길게(12줄·긴 단어, 서버 한도 500자). */
        val longResult: Boolean = false,
        /** ★ 2026-12-25 설문에 나이 · 성별 · 문의까지(class · age · gender · inquiry · inquiryText · detail). */
        val inquiry: Boolean = false,
        /** 칩 응답 지연(ms) — 2.5초 넘으면 예전 문의 화면. */
        val hintDelayMs: Long = 0,
        /** 예전 서버 — 문의 칩 · front · related 없음. */
        val oldHints: Boolean = false,
    )

    @Volatile var config = Config()
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    const val TAG = "BitStub"
    private var installed = false
    private var answered = 0
    private val turns = JSONArray()
    /** 쓰던 내용(서버 초안) — [reset] 에서 keepDraft 가 아니면 비운다. */
    @Volatile var draft: String? = null

    @Synchronized fun install() {
        if (installed) return
        val stub = Interceptor(::answer)
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
        installed = true
    }

    @Synchronized fun reset(keepDraft: Boolean = false) {
        if (!keepDraft) draft = null
        calls.clear(); answered = 0
        while (turns.length() > 0) turns.remove(0)
    }

    /** 마지막 POST /quotes 본문. */
    fun lastQuoteBody(): JSONObject? = calls.lastOrNull { it.startsWith("POST /quotes ") }?.removePrefix("POST /quotes ")?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        val query = req.url.query?.takeIf { path == "/dance-consult/hints" }?.let { " ?$it" }.orEmpty()
        calls += "${req.method} $path$query $sent".trim()
        Log.i(TAG, "${req.method} $path$query ${sent.take(300)}")
        if (path == "/dance-consult/hints" && config.hintDelayMs > 0) Thread.sleep(config.hintDelayMs)
        val (code, text) = synchronized(this) { route(req.method, path, sent) }
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private val Q1 = JSONObject("""{"questionKey":"pain_motion","title":"어느 동작에서 아파요?","allowOther":true,
        "options":[{"id":"plie","label":"플리에"},{"id":"turnout","label":"턴아웃"},{"id":"jump","label":"점프"},{"id":"none","label":"안 아파요"}]}""")
    private val Q2 = JSONObject("""{"questionKey":"goal","title":"이번 레슨 목표는요?","allowOther":false,
        "options":[{"id":"posture","label":"자세 교정"},{"id":"flex","label":"유연성"},{"id":"piece","label":"작품 완성"}]}""")

    private fun result(): String = if (config.longResult)
        ((1..12).joinToString("\n") { "· $it 번째 정리 줄 플리에턴아웃그랑바뜨망데브로페" } + "\n" + "가".repeat(200)).take(500)
    else "· 발레 처음 · 자세 교정 위주\n· 플리에·턴아웃 때 무릎 통증"

    private fun state(): String {
        val o = JSONObject().put("refineId", 9).put("mood", "think").put("turns", JSONArray(turns.toString())).put("safetyNote", JSONObject.NULL)
        val qs = listOf(Q1, Q2)
        return if (config.refine == "done" || answered >= qs.size) {
            o.put("status", "DONE").put("current", JSONObject.NULL).put("result", JSONObject().put("text", result()))
                .put("safetyNote", "통증이 계속되면 진료 먼저").toString()
        } else {
            val q = JSONObject(qs[answered].toString()).put("index", answered + 1).put("max", 3)
            o.put("status", "ASKING").put("current", q).put("result", JSONObject.NULL).toString()
        }
    }

    private fun err(code: Int, c: String) = code to JSONObject().put("statusCode", code).put("code", c).put("message", c).toString()

    internal fun route(method: String, path: String, sent: String): Pair<Int, String> {
        val c = config
        return when {
            path == "/quote-questionnaire/entry" -> 200 to """{"skip":true}"""
            path == "/quote-questionnaire" && c.inquiry -> 200 to """{"setId":12,"version":1,"requesterType":"GENERAL","questions":[
                {"id":"class","type":"multi","title":"어떤 수업을 원하시나요?","options":[{"id":"adult","label":"성인 발레"},{"id":"kid","label":"유아 발레"}]},
                {"id":"age","type":"single","title":"레슨생의 연령대는 어떻게 되나요?","options":[{"id":"20s","label":"20대"},{"id":"40s+","label":"40대 이상"}]},
                {"id":"gender","type":"single","title":"레슨생의 성별은 무엇인가요?","options":[{"id":"male","label":"남자"},{"id":"female","label":"여자"}]},
                {"id":"inquiry","type":"single","title":"수업 관련 문의사항을 알려주세요!","options":[{"id":"later","label":"강사와 상담 시 논의할게요"},{"id":"now","label":"지금 작성할게요"}]},
                {"id":"inquiryText","type":"text","title":"문의 내용을 알려 주세요.","visibleWhen":{"questionId":"inquiry","anyOf":["now"]}},
                {"id":"detail","type":"text","title":"추가 요청사항이 있으면 알려주세요.","required":false}]}"""
            path == "/quote-drafts/lesson" -> {
                if (method == "PUT") draft = sent
                if (method == "DELETE") draft = null
                200 to """{"draft":${draft ?: "null"}}"""
            }
            path == "/quote-questionnaire" -> 200 to """{"setId":12,"version":1,"requesterType":"GENERAL","questions":[
                {"id":"class","type":"multi","title":"어떤 수업을 원하시나요?","options":[{"id":"adult","label":"성인 발레"},{"id":"kid","label":"유아 발레"}]},
                {"id":"detail","type":"text","title":"추가 요청사항이 있으면 알려주세요.","required":false}]}"""
            path == "/quotes/request-quota" -> 200 to """{"applies":false,"broadcastAllowed":true}"""
            path == "/dance-consult/home" -> 200 to JSONObject().put("enabled", c.homeEnabled).put("name", "비트").toString()
            path == "/dance-consult/hints" -> 200 to hints()
            method == "POST" && path == "/dance-consult/refine" -> when (c.refine) {
                "fail" -> err(502, "REFINE_FAILED")
                "limit" -> err(429, "CONSULT_DAILY_LIMIT")
                "disabled" -> err(503, "CONSULT_DISABLED")
                else -> 200 to state()
            }
            method == "GET" && path == "/dance-consult/refine/9" -> 200 to state()
            method == "POST" && path == "/dance-consult/refine/9/answer" -> {
                if (c.delayMs > 0) Thread.sleep(c.delayMs)
                val a = JSONObject(sent)
                val q = listOf(Q1, Q2).getOrNull(answered) ?: return 409 to """{"code":"REFINE_CLOSED","message":"closed"}"""
                turns.put(JSONObject(q.toString()).put("answer", JSONObject().put("optionIds", a.optJSONArray("optionIds") ?: JSONArray()).put("otherText", a.opt("otherText"))))
                answered++
                200 to state()
            }
            method == "POST" && path == "/dance-consult/refine/9/compose" -> {
                if (c.delayMs > 0) Thread.sleep(c.delayMs)
                200 to JSONObject().put("refineId", 9).put("text", "무릎이 좀 아파요\n\n· 아픈 동작: 플리에").toString()
            }
            method == "POST" && path == "/dance-consult/refine/9/discard" -> 204 to ""
            method == "POST" && path == "/quotes" -> 200 to """{"id":555}"""
            else -> 404 to """{"message":"stub"}"""
        }
    }

    private val ASKS = listOf(
        "레슨비가 얼마예요?", "언제부터 시작할 수 있나요?", "처음인데 따라갈 수 있을까요?", "준비물이 있나요?", "주차할 수 있나요?", "한 번에 몇 분인가요?",
        "개인 레슨도 되나요?", "체험 수업이 있나요?", "보강이 되나요?", "요일을 바꿀 수 있나요?", "연습복은 무엇을 입나요?", "토슈즈도 배울 수 있나요?",
    )

    private fun hints(): String {
        val groups = listOf("pain", "goal", "level", "time", "body", "style", "place", "etc")
        val arr = JSONArray()
        for (i in 0 until 40) {
            val more = if (config.oldHints) JSONObject() else JSONObject().put("front", i >= 38).put("related", JSONArray(listOf("ballet.h${(i + 1) % 40}", "ballet.h${(i + 2) % 40}")))
            arr.put(more.put("id", "ballet.h$i").put("group", groups[i % groups.size]).put("label", "힌트 $i")
                .put("text", "힌트 문장 $i.").put("weight", if (i < 4) 4.0 else 1.0))
        }
        val root = JSONObject().put("version", "2026-12-15").put("pageSize", 8).put("hints", arr)
        if (!config.oldHints) {
            root.put("inquiry", JSONObject().put("pageSize", 8).put("hints", JSONArray(ASKS.mapIndexed { i, t -> JSONObject().put("id", "ask.$i").put("group", "g$i").put("label", t).put("text", t) })))
        }
        return root.toString()
    }
}
