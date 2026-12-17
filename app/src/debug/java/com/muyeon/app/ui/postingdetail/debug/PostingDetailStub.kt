package com.muyeon.app.ui.postingdetail.debug

import android.util.Log
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.domain.common.TokenStore
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import java.time.LocalDate
import java.time.ZoneId

/**
 * 디버그 전용 가짜 서버 — 앱의 OkHttp 세 개에 끼워 모든 요청에 직접 답한다. 쓰기 요청은 어떤 모드에서도 운영 서버로 나가지 않는다.
 *  앱을 완전히 끌 때까지 유지된다.
 */
object PostingDetailStub {
    data class Config(
        /** true 면 조회(GET)만 운영 서버에 그대로 묻는다(웹과 화면 견주기). */
        val live: Boolean = false,
        val loggedIn: Boolean = false,
        /** 내가 올린 공고로 본다. */
        val owner: Boolean = false,
        val offline: Boolean = false,
        /** 상세 JSON 에 덧씌울 값. */
        val patch: String = "{}",
        val resumes: Int = 1,
        val applyError: String? = null,
    )

    @Volatile var config = Config()
    /** 지운 공고 번호 — 목록에서 빠지고 상세는 404. */
    val deleted: MutableSet<Int> = java.util.Collections.synchronizedSet(mutableSetOf())
    val scrapped: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    val applied: MutableSet<Int> = java.util.Collections.synchronizedSet(mutableSetOf())
    /** 들어온 요청 "METHOD /path 본문". */
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    const val TAG = "PostingDetailStub"
    private const val ME = 9
    private var installed = false
    private val KST = ZoneId.of("Asia/Seoul")

    @Synchronized fun install() {
        if (installed) return
        installed = true
        val koin = GlobalContext.get()
        val real = koin.get<TokenStore>()
        koin.loadModules(listOf(module {
            single<TokenStore> {
                object : TokenStore {
                    override fun accessToken() = if (config.loggedIn) "debug" else real.accessToken()
                    override fun myUserId(): Long? = if (config.loggedIn) ME.toLong() else real.myUserId()
                }
            }
        }), allowOverride = true)
        val stub = Interceptor(::answer)
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient, koin.get<OkHttpClient>())) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
    }

    fun reset(c: Config) {
        config = c
        deleted.clear(); scrapped.clear(); applied.clear(); calls.clear()
    }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path $sent".trim()
        Log.i(TAG, "${req.method} $path $sent")
        val c = config
        if (c.offline) throw java.io.IOException("offline")
        if (c.live && req.method == "GET") return chain.proceed(req)
        val (code, text) = route(req.method, path, req.url.queryParameter("cursor"))
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private val DETAIL = Regex("/(jobs|subs|casting)/(\\d+)")
    private val UNDER = Regex("/(jobs|subs|casting)/(\\d+)/([a-z-]+)(/.*)?")
    private val MINE = Regex("/me/postings/(JOB|SUB|CASTING)/(\\d+)")

    private fun route(method: String, path: String, cursor: String?): Pair<Int, String> {
        val c = config
        if (method == "GET") when (path) {
            "/jobs/page" -> return 200 to page("jobs", cursor)
            "/casting/page", "/casting/search" -> return 200 to page("casting", cursor)
            "/subs" -> return 200 to JSONArray(ids(101..140).map { detail("subs", it) }).toString()
            "/me/applications/page" -> return 200 to applications(cursor)
            "/me/scraps" -> return 200 to JSONArray(scrapped.map { s -> JSONObject().put("item", JSONObject().put("title", "찜한 공고 ${s.substringAfter(':')}")).put("targetType", s.substringBefore(':')).put("targetId", s.substringAfter(':').toInt()) }).toString()
            "/resumes" -> return 200 to JSONArray((1..c.resumes).map { JSONObject().put("id", it).put("title", "이력서 $it").put("isDefault", it == 1) }).toString()
            "/me/applications" -> return 200 to JSONObject().put("items", JSONArray()).put("jobIds", JSONArray(applied)).toString()
        }
        MINE.matchEntire(path)?.let { m ->
            if (method == "DELETE") deleted += m.groupValues[2].toInt()
            return 200 to "{}"
        }
        // ★ 12-17 채용 2계층 [공간] 시험 — 공간 목록 · 상세(가짜).
        if (method == "GET") {
            if (path == "/spaces/categories") return 200 to "[]"
            if (path == "/spaces") return 200 to JSONArray((1..12).map { n ->
                JSONObject().put("id", 700 + n).put("name", "시험 공간 $n").put("region", "서울 동작구").put("capacityMax", 10 + n).put("minPrice", 7000 + n * 1000).put("images", JSONArray())
            }).toString()
            Regex("/spaces/(\\d+)").matchEntire(path)?.let { m ->
                val id = m.groupValues[1].toInt()
                return 200 to JSONObject().put("id", id).put("name", "시험 공간 ${id - 700}").put("ownerId", 4321).put("region", "서울 동작구")
                    .put("pricePerHour", 9000).put("images", JSONArray()).put("intro", "공간 상세 시험 소개").put("capacityMax", 12).put("hourlyEnabled", true).toString()
            }
            if (path.startsWith("/spaces/")) return 200 to "[]"
        }
        if (path == "/reports") return 200 to "{}"
        if (path.startsWith("/academies/")) return 200 to academy()
        DETAIL.matchEntire(path)?.let { m ->
            val (kind, n) = m.destructured
            val id = n.toInt()
            if (id in deleted || id == GONE) return 404 to """{"statusCode":404,"message":"공고를 찾을 수 없습니다."}"""
            val d = detail(kind, id)
            JSONObject(c.patch).let { p -> p.keys().forEach { k -> d.put(k, p.get(k)) } }
            return 200 to d.toString()
        }
        UNDER.matchEntire(path)?.let { m ->
            val (kind, n, what) = m.destructured
            val id = n.toInt()
            return when (what) {
                "similar" -> 200 to JSONArray((1..6).map { detail(kind, id + it) }).toString()
                "applied" -> 200 to """{"applied":${id in applied}}"""
                "applicants" -> 200 to """[{"id":1},{"id":2}]"""
                "pending-applicants" -> 200 to """{"count":2}"""
                "scrap" -> { "${SCRAP[kind]}:$id".let { if (method == "POST") scrapped += it else scrapped -= it }; 200 to "{}" }
                "apply", "accept-offer" -> when {
                    c.applyError != null -> 400 to JSONObject().put("message", c.applyError).toString()
                    method == "DELETE" -> { applied -= id; 200 to "{}" }
                    else -> { applied += id; 200 to "{}" }
                }
                else -> 200 to "{}"
            }
        }
        return 404 to """{"message":"stub"}"""
    }

    private const val GONE = 404
    private val SCRAP = mapOf("jobs" to "JOB", "subs" to "SUB", "casting" to "CASTING")
    private fun ids(r: IntRange) = r.filter { it !in deleted }

    private fun page(kind: String, cursor: String?): String {
        val from = cursor?.toInt() ?: 101
        val rows = ids(from until from + 20)
        val more = from + 20 < 161
        return JSONObject().put("items", JSONArray(rows.map { detail(kind, it) })).put("hasMore", more)
            .put("nextCursor", if (more) (from + 20).toString() else JSONObject.NULL).toString()
    }

    private fun applications(cursor: String?): String {
        val from = cursor?.toInt() ?: 101
        val more = from + 20 < 161
        return JSONObject().put("items", JSONArray((from until from + 20).map {
            JSONObject().put("id", it).put("kind", "SUB").put("postingId", it).put("title", "지원 공고 $it").put("status", "APPLIED").put("createdAt", "2026-12-04T03:00:00Z")
        })).put("hasMore", more).put("nextCursor", if (more) (from + 20).toString() else JSONObject.NULL).toString()
    }

    private fun day(plus: Long) = LocalDate.now(KST).plusDays(plus).toString()

    private fun detail(kind: String, id: Int): JSONObject = when (kind) {
        "jobs" -> job(id)
        "subs" -> sub(id)
        else -> casting(id)
    }.put("authorId", if (config.owner) ME else 77).put("status", "OPEN").put("createdAt", "2026-12-04T03:00:00Z")

    private fun job(id: Int) = JSONObject()
        .put("id", id).put("title", "채용 공고 $id").put("academy", "시험 무용학원").put("representativeLabel", "대표원장 김시험")
        .put("genre", "발레").put("job", "강사").put("region", "서울 강남구").put("days", "월·수").put("time", "19:00 ~ 21:00")
        .put("salary", "W3_4").put("careerLevels", JSONArray(listOf("NEW", "Y1_3"))).put("conditions", JSONArray(listOf("성실함")))
        .put("description", (1..14).joinToString("\n") { "상세 설명 ${it}번째 줄이에요." })
        .put("location", JSONObject().put("name", "시험 무용학원").put("address", "서울 강남구 시험로 1").put("lat", 37.498).put("lng", 127.027))
        .put("applicantStat", JSONObject().put("few", true))
        .put("details", JSONObject().put("deadline", day(21)).put("employment", "FULLTIME").put("target", "ADULT").put("headcount", 1)
            .put("applyMethod", "이력서 지원").put("address", "시험로 1").put("subway", "강남역 5분")
            .put("preferences", JSONObject().put("artHigh", true).put("fields", JSONArray(listOf("HOBBY", "BASIC")))))

    private fun sub(id: Int) = JSONObject()
        .put("id", id).put("title", "대타 공고 $id").put("academy", "시험 무용학원").put("address", "서울 송파구 시험로 2").put("region", "서울 송파구")
        .put("genre", "발레").put("fields", JSONArray(listOf("BASIC"))).put("target", "KIDS").put("scheduleType", "ONE_DAY").put("classCount", 2)
        .put("classDate", day(9)).put("classTime", "14:00 ~ 16:00").put("salary", "W5_6").put("pay", "타임당 50,000원")
        .put("careerLevels", JSONArray(listOf("Y1_3"))).put("materials", "발레슈즈").put("notice", "10분 전까지 와 주세요.")
        .put("description", (1..12).joinToString("\n") { "수업 내용 ${it}번째 줄이에요." })

    private fun casting(id: Int) = JSONObject()
        .put("id", id).put("title", "공연 공고 $id").put("team", "시험 무용단").put("role", "무용수").put("genre", "발레").put("schedule", "2027-01-05")
        .put("place", "시험 극장").put("gender", "무관").put("headcount", 3).put("videoRequired", true)
        .put("description", (1..12).joinToString("\n") { "공연 설명 ${it}번째 줄이에요." })
        .put("details", JSONObject().put("deadline", day(2)).put("age", "20~39세").put("feeRange", "F10_30").put("applyMethod", "앱에서 지원"))

    private fun academy() = JSONObject().put("academyName", "시험 무용학원").put("representativeLabel", "대표원장 김시험")
        .put("academyGenres", JSONArray(listOf("발레", "현대무용"))).put("academyAddress", "서울 강남구 시험로 1")
        .put("openJobs", JSONArray((201..205).map { JSONObject().put("id", it).put("title", "다른 공고 $it").put("genre", "발레").put("region", "서울") })).toString()
}
