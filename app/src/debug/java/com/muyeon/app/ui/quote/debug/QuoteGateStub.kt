package com.muyeon.app.ui.quote.debug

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
 * 디버그 전용 가짜 서버 — 네이티브 화면이 쓰는 두 OkHttp 에 끼워 넣어 모든 요청에 직접 답한다(운영 서버로 아무것도 나가지 않는다).
 *  한 번 끼우면 앱을 완전히 끌 때까지 유지된다.
 */
object QuoteGateStub {
    data class Config(
        val gate: String = "blocked",        // blocked | pass | fail | slow
        val role: String = "TEACHER",
        val missing: List<String> = listOf("희망 근무 지역", "학력"),
        val resumeId: Int? = 7,
        val send: String = "ok",             // ok | blocked
        val direct: Boolean = true,
        val outside: Boolean = false,        // 전공 외 요청
        val requester: String = "ACADEMY",   // ACADEMY | GENERAL(일반 요청 — 회당 수업 길이 필수)
    )

    @Volatile var config = Config()

    /** 들어온 요청 "METHOD /path 본문". */
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    const val TAG = "QuoteGateStub"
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
        calls += "${req.method} $path $sent".trim()
        Log.i(TAG, "${req.method} $path $sent")
        val (code, text) = route(req.method, path, sent)
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    internal fun route(method: String, path: String, sent: String): Pair<Int, String> {
        val c = config
        return when {
            path == "/quotes/respond-gate" -> gate(c)
            path == "/quotes/available" -> 200 to JSONObject().put("items", JSONArray(listOf(quote(101, c), quote(102, c)))).put("hasMore", false)
                .put("myCategoryIds", JSONArray(listOf(if (c.outside) "modern" else "ballet"))).toString()
            path == "/quotes/sent" -> 200 to "[]"
            method == "POST" && path.endsWith("/responses") && c.send == "blocked" ->
                403 to JSONObject().put("statusCode", 403).put("code", "PROFILE_REQUIRED").put("message", "프로필을 먼저 작성해 주세요.")
                    .put("data", JSONObject(body(c)).apply { remove("allowed") }).toString()
            method == "POST" && path.endsWith("/responses") -> 200 to "{}"
            method == "GET" && Regex("/quotes/\\d+").matches(path) ->
                200 to JSONObject().put("quote", quote(path.substringAfterLast('/').toInt(), c)).put("responses", JSONArray()).toString()
            // 저장하고 나면 서버도 통과시킨다.
            path.startsWith("/resumes") && method != "GET" -> {
                if (path == "/resumes" || Regex("/resumes/\\d+").matches(path)) config = c.copy(gate = "pass", send = "ok")
                200 to """{"id":7}"""
            }
            path == "/resumes/7" -> 200 to RESUME.replace("ROLE", c.role)
            path == "/auth/me" -> 200 to """{"activeType":"${c.role}","memberTypes":["${c.role}"],"name":"시험강사","phoneVerified":true}"""
            else -> 404 to """{"message":"stub"}"""
        }
    }

    private fun gate(c: Config): Pair<Int, String> = when (c.gate) {
        "pass" -> 200 to """{"allowed":true,"role":"${c.role}","missing":[],"resumeId":7}"""
        "fail" -> 404 to """{"message":"Not Found"}"""
        "slow" -> { Thread.sleep(15_000); 200 to body(c) }
        else -> 200 to body(c)
    }

    private fun body(c: Config) = JSONObject().put("allowed", false).put("role", c.role)
        .put("missing", JSONArray(c.missing)).put("resumeId", c.resumeId ?: JSONObject.NULL).toString()

    private fun quote(id: Int, c: Config) = JSONObject().put("id", id).put("categoryId", "ballet").put("region", "서울 강남구")
        .put("status", "OPEN").put("createdAt", "2026-12-10T00:00:00.000Z").put("requesterType", c.requester)
        .put("requesterBadge", "학원 요청").put("placeOwner", "MEMBER")
        .put("describedAnswers", JSONArray().put(JSONObject().put("questionId", "goal").put("label", "수업 목적").put("value", "성인 취미 발레 $id")))
        .apply { if (c.direct) put("targetTeacherId", 1) }

    /** 활동 지역만 있는 이력서 — 희망 근무 지역은 있고 학력이 비었다. */
    private const val RESUME = """{"id":7,"title":"시험 이력서","isDefault":true,"data":{"roleIntent":"ROLE","basic":{"name":"시험강사"},
        "activeRegion":"서울 강남구","activeRegions":["서울 강남구"],"desiredRegion":"서울 전체","desired":{"region":"서울 전체"}}}"""
}
