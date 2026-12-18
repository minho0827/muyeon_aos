package com.muyeon.app.ui.entitlement.debug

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
import org.json.JSONObject

/**
 * ★ 2026-12-16 디버그 전용 가짜 서버(무료 횟수·유료 판정) — BitStub 과 같은 방식: 네이티브 OkHttp 두 개에 끼워 모든 요청에 직접 답한다.
 *   GET /me/entitlements · 레슨 요청 설문(class + detail) · POST /quotes(서버 decide() 와 같은 규칙으로 403 + entitlement 묶음).
 *   운영 서버로 아무것도 나가지 않는다. 앱을 완전히 끄면 풀린다.
 */
object EntitlementStub {
    data class Config(
        /** LIMITED(학원·공연팀) | GENERAL */
        val audience: String = "LIMITED",
        /** null = 무료, BASIC|STANDARD|PRO */
        val tier: String? = null,
        /** 이번 달 이미 보낸 레슨 요청 수. */
        val used: Int = 0,
        /** true = /me/entitlements 실패(502) — 막지 않아야 한다. */
        val fail: Boolean = false,
    )

    @Volatile var config = Config()
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    const val TAG = "EntitlementStub"
    private var installed = false

    @Synchronized fun install() {
        if (installed) return
        val stub = Interceptor(::answer)
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
        installed = true
    }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path"
        Log.i(TAG, "${req.method} ${req.url.encodedPath}${req.url.query?.let { "?$it" } ?: ""} ${sent.take(200)}")
        val (code, text) = synchronized(this) { route(req.method, path, sent) }
        Log.i(TAG, "→ $code ${text.take(300)}")
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    /** 서버 entitlement.rules.ts decide() 와 같은 순서 — 무제한 → 멤버십 전용 → 한도. */
    private fun decide(metric: String): JSONObject {
        val c = config
        val limited = c.audience == "LIMITED"
        val limit = when {
            limited -> if (c.tier == null) 3 else -1
            else -> if (c.tier == null || c.tier == "BASIC") 2 else -1
        }
        val o = JSONObject().put("metric", metric).put("period", "MONTH").put("limit", limit).put("used", c.used)
        return when {
            limit < 0 -> o.put("allowed", true).put("reason", "OK").put("remaining", -1)
            metric == "LESSON_REQUEST_BROADCAST" && limited -> o.put("allowed", false).put("reason", "MEMBERSHIP_ONLY").put("remaining", 0)
            c.used < limit -> o.put("allowed", true).put("reason", "OK").put("remaining", limit - c.used)
            else -> o.put("allowed", false).put("reason", "LIMIT_REACHED").put("remaining", 0)
        }
    }

    private fun me(): String {
        val items = JSONObject()
            .put("LESSON_REQUEST", decide("LESSON_REQUEST"))
            .put("LESSON_REQUEST_BROADCAST", decide("LESSON_REQUEST_BROADCAST"))
            .put("POSTING_JOB", JSONObject().put("metric", "POSTING_JOB").put("allowed", true).put("reason", "OK").put("period", "OPEN").put("limit", -1).put("used", 0).put("remaining", -1))
        return JSONObject().put("tier", config.tier ?: JSONObject.NULL).put("audience", config.audience).put("items", items)
            .put("paths", JSONObject().put("membership", "/myMembership").put("teachers", "/teachers")).toString()
    }

    private fun createQuote(sent: String): Pair<Int, String> {
        val direct = runCatching { JSONObject(sent).opt("targetTeacherId") }.getOrNull().let { it != null && it != JSONObject.NULL && it.toString().isNotEmpty() }
        val d = decide(if (direct) "LESSON_REQUEST" else "LESSON_REQUEST_BROADCAST")
        if (d.optBoolean("allowed")) {
            config = config.copy(used = config.used + 1)
            return 201 to """{"id":${700 + config.used}}"""
        }
        val legacy = if (d.optString("reason") == "MEMBERSHIP_ONLY") "QUOTE_DIRECT_ONLY" else "LESSON_REQUEST_LIMIT"
        val message = if (legacy == "QUOTE_DIRECT_ONLY") "학원 무료 · 강사 1:1 요청만 (가짜 서버 문구)" else "이번 달 무료 3회 소진 (가짜 서버 문구)"
        val data = JSONObject().put("membershipPath", "/myMembership")
        if (legacy == "LESSON_REQUEST_LIMIT" && config.audience == "LIMITED") {
            data.put("paths", JSONObject().put("JOB", "/jobs/create?prefill=42").put("SUB", "/subs/create?prefill=42"))
        }
        return 403 to JSONObject().put("statusCode", 403).put("code", legacy).put("message", message).put("data", data)
            .put("entitlement", JSONObject(d.toString()).put("membershipPath", "/myMembership")).toString()
    }

    private fun route(method: String, path: String, sent: String): Pair<Int, String> = when {
        path == "/me/entitlements" -> if (config.fail) 502 to """{"message":"bad gateway"}""" else 200 to me()
        path == "/quote-questionnaire/entry" -> 200 to """{"skip":true}"""
        path == "/quote-questionnaire" -> 200 to """{"setId":12,"version":1,"requesterType":"GENERAL","questions":[
            {"id":"class","type":"multi","title":"어떤 수업을 원하시나요?","options":[{"id":"adult","label":"성인 발레"},{"id":"kid","label":"유아 발레"}]},
            {"id":"detail","type":"text","title":"추가 요청사항이 있으면 알려주세요.","required":false}]}"""
        path == "/quotes/request-quota" -> 200 to """{"applies":false,"broadcastAllowed":true,"chatRoomId":null}"""
        path == "/dance-consult/home" -> 200 to """{"enabled":false}"""
        path == "/dance-consult/hints" -> 200 to """{"version":"x","pageSize":8,"hints":[]}"""
        method == "POST" && path == "/quotes" -> createQuote(sent)
        else -> 404 to """{"message":"stub"}"""
    }
}
