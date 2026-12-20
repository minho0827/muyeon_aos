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
        // ★ 12-20 견적 메시지 AI로 쓰기 — ok | fail(503 AI_FAILED) | short(402 부족) | off(꺼짐)
        val ai: String = "ok",
        /** GET /points/me 잔액 — null 이면 404(잔액 모름). */
        val balance: Long? = null,
    )

    @Volatile var config = Config()
        set(v) { field = v; aiBundleLeft = null; aiRun = 0 }

    /** AI 묶음 남은 다시 만들기 번 수(null = 묶음 없음) · 만든 글 번호. */
    @Volatile private var aiBundleLeft: Int? = null
    @Volatile private var aiRun = 0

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
            path.matches(Regex("/quotes/\\d+/ai-message")) || path.matches(Regex("/quotes/\\d+/ai-message/inserted")) -> ai(method, path, sent, c)
            method == "GET" && path == "/points/me" && c.balance != null ->
                200 to """{"enabled":true,"earn":true,"spend":true,"balance":${c.balance},"totalEarned":${c.balance},"totalSpent":0,"totalExpired":0,"debt":0,"expiringSoon":null}"""
            method == "POST" && path.endsWith("/responses") && c.send == "short" ->
                402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", "QUOTE_SEND")
                    .put("required", 200).put("balance", 50).put("shortfall", 150).put("label", "견적 보내기")
                    .put("message", "포인트 부족 · 견적 보내기 200P · 150P 더 필요").put("quick", JSONArray()).toString()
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

    /** ★ 12-20 견적 메시지 AI — 서버 quote-ai-message 모양 그대로. 200P 한 번 = 만들기 1번 + 다시 만들기 1번. */
    private fun ai(method: String, path: String, sent: String, c: Config): Pair<Int, String> {
        if (path.endsWith("/inserted")) return 200 to """{"ok":true}"""
        if (method == "GET") {
            if (c.ai == "off") return 200 to """{"enabled":false,"cost":200,"profile":[],"request":null,"bundle":null}"""
            return 200 to JSONObject().put("enabled", true).put("cost", 200)
                .put("profile", JSONArray().put(JSONObject().put("key", "career").put("label", "경력 8년"))
                    .put(JSONObject().put("key", "style").put("label", "바른 자세부터")).put(JSONObject().put("key", "region").put("label", "강북구")))
                .put("request", JSONObject().put("genre", "발레").put("region", "서울 강북구")
                    .put("lines", JSONArray().put(JSONObject().put("label", "대상").put("value", "초등")).put(JSONObject().put("label", "수업").put("value", "개인 레슨")))
                    .put("texts", JSONArray().put("아이가 자세가 구부정해서 바른 자세 위주로 배우고 싶어요.")))
                .put("bundle", JSONObject.NULL).toString()
        }
        val body = runCatching { JSONObject(sent) }.getOrDefault(JSONObject())
        val again = body.has("bundleId")
        if (c.ai == "off") return 403 to """{"statusCode":403,"code":"QUOTE_AI_DISABLED","message":"견적 메시지 AI 쓰기 준비 중"}"""
        if (c.ai == "short" && !again) return 402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", "AI_QUOTE")
            .put("required", 200).put("balance", 50).put("shortfall", 150).put("message", "포인트 부족").put("quick", JSONArray()).toString()
        if (c.ai == "fail") return 503 to JSONObject().put("statusCode", 503).put("code", "AI_FAILED")
            .put("message", if (again) "AI 생성 실패 · 횟수 미차감" else "AI 생성 실패 · 포인트 미차감").toString()
        if (again) {
            val left = aiBundleLeft ?: 0
            if (left <= 0) return 400 to """{"statusCode":400,"code":"AI_QUOTE_NO_LEFT","message":"다시 만들기 횟수 모두 사용 · 새로 만들기 200P"}"""
            aiBundleLeft = left - 1
        } else aiBundleLeft = 1
        aiRun += 1
        val tone = body.optString("tone", "POLITE")
        val text = when (tone) {
            "FRIENDLY" -> "안녕하세요! 발레 강사예요. 바른 자세 위주 수업 원하신다고 해서 연락드려요. 토요일 오전 가능해요. ($aiRun)"
            "SHORT" -> "발레 경력 8년 강사입니다. 토요일 오전 바른 자세 수업 가능합니다. ($aiRun)"
            else -> "안녕하세요, 발레 경력 8년 강사입니다. 요청 글 잘 봤습니다. 첫 수업은 서 있는 자세와 어깨·골반 정렬부터 확인하겠습니다. ($aiRun)"
        }
        return 200 to JSONObject().put("bundleId", 31).put("runId", 900 + aiRun).put("text", text).put("left", aiBundleLeft ?: 0)
            .put("balance", (c.balance ?: 1000) - 200).toString()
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
