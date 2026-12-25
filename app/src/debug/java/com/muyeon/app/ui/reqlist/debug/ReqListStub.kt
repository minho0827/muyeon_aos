package com.muyeon.app.ui.reqlist.debug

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
import java.time.Instant

/**
 * ★ 2026-12-18 디버그 전용 가짜 서버(레슨을 찾는 회원 새 목록) — 앱의 세 OkHttp(Retrofit 공용 · AppHttp · NativeHttp)에 끼워 모든 요청에 직접 답한다.
 *   운영 서버로 아무것도 나가지 않는다. 목록(v=2) · 숨기기 · 지역 · 포인트 · 견적 보내기(성공하면 그 요청 mySent)까지.
 */
object ReqListStub {
    data class Config(
        val balance: Long = 1624,
        /** 견적 보내기 응답: ok | fail(500). */
        val send: String = "ok",
        val empty: Boolean = false,
        /** ★ 12-18 iOS 가짜 서버(MarketSmokeReqList.swift)와 같은 요청 8개 — iOS · AOS 화면을 나란히 비교할 때. */
        val ios: Boolean = false,
    )

    @Volatile var config = Config()
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    const val TAG = "ReqListStub"

    private val hiddenQuotes = mutableSetOf<Int>()
    private val hiddenRequesters = mutableSetOf<Int>()
    private val sent = mutableSetOf<Int>()
    /** 회원 확인함 · 회원 확인 전 · (103) 상태 없음 = 견적 보냄. */
    private val SENT_STATES = mapOf(104 to "SEEN", 105 to "UNSEEN")
    private var balance = 1624L
    private val stub = Interceptor(::answer)

    @Synchronized fun install() {
        val koinClient = runCatching { org.koin.core.context.GlobalContext.get().get<OkHttpClient>() }.getOrNull()
        for (c in listOfNotNull(AppHttp.client, NativeHttp.sharedClient, koinClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
    }

    @Synchronized fun reset(c: Config) {
        config = c
        calls.clear()
        hiddenQuotes.clear(); hiddenRequesters.clear(); sent.clear()
        if (!c.ios) {
            sent += listOf(103, 104, 105)
            hiddenQuotes += 109
        }
        balance = c.balance
    }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val body = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path ${req.url.query.orEmpty()} $body".trim()
        Log.i(TAG, "${req.method} $path ${req.url.query.orEmpty()}")
        val (code, text) = synchronized(this) { route(req.method, path, req.url.queryParameterNames.associateWith { req.url.queryParameter(it).orEmpty() }) }
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private fun route(method: String, path: String, q: Map<String, String>): Pair<Int, String> {
        Regex("/me/quote-hides/(\\d+)").matchEntire(path)?.let { m ->
            val id = m.groupValues[1].toInt()
            if (method == "POST") hiddenQuotes += id else hiddenQuotes -= id
            return 200 to """{"ok":true,"hidden":${method == "POST"}}"""
        }
        Regex("/me/requester-hides/(\\d+)").matchEntire(path)?.let { m ->
            val id = m.groupValues[1].toInt()
            if (id == GUEST_UID) return 400 to """{"statusCode":400,"code":"GUEST_REQUESTER","message":"비회원 요청"}"""
            if (method == "POST") hiddenRequesters += id else hiddenRequesters -= id
            return 200 to """{"ok":true,"hidden":${method == "POST"}}"""
        }
        Regex("/quotes/(\\d+)/responses").matchEntire(path)?.let { m ->
            if (config.send == "fail") return 500 to """{"statusCode":500,"message":"잠시 후 다시 시도"}"""
            val id = m.groupValues[1].toInt()
            sent += id
            balance -= 200
            return 200 to """{"id":900,"roomId":55}"""
        }
        Regex("/quotes/(\\d+)").matchEntire(path)?.let { m ->
            val id = m.groupValues[1].toInt()
            val s = samples().firstOrNull { it.id == id } ?: return 404 to """{"message":"없음"}"""
            return 200 to JSONObject().put("quote", s.raw()).put("responses", JSONArray()).toString()
        }
        return when (path) {
            "/quotes/available" -> 200 to page(q)
            "/quotes/respond-gate" -> 200 to """{"allowed":true,"role":"TEACHER","missing":[],"resumeId":7}"""
            "/regions" -> 200 to REGIONS
            "/points/me" -> 200 to JSONObject().put("enabled", true).put("earn", true).put("spend", true).put("balance", balance).toString()
            "/points/costs" -> 200 to """{"enabled":true,"version":1,"costs":{"QUOTE_SEND":200},"items":[],"settings":{}}"""
            "/auth/me" -> 200 to """{"activeType":"TEACHER","memberTypes":["TEACHER"],"lessonProviderTypes":["TEACHER","ACADEMY"],"name":"시험강사"}"""
            "/chat/my/auto-message" -> 200 to """{"message":"안녕하세요, 발레 전공 강사입니다."}"""
            else -> 404 to """{"message":"stub"}"""
        }
    }

    private fun page(q: Map<String, String>): String {
        val hiddenOnly = q["hidden"] == "1"
        val tab = q["requesterType"] ?: "GENERAL"
        fun hiddenBy(s: Sample) = when {
            s.uid in hiddenRequesters -> "requester"
            s.id in hiddenQuotes -> "quote"
            else -> null
        }
        val cats = q["categories"]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        val regions = q["regionCodes"]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        val fmts = q["formats"]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        val base = samples().filter { it.kind == tab }
            .filter { cats.isEmpty() || it.cat in cats }
            .filter { regions.isEmpty() || regions.any { r -> it.sido == r.take(2) && (r.length == 2 || it.gu == r) } }
            .filter { fmts.isEmpty() || it.formats.any { f -> f in fmts } }
            .filter { q["when"] != "asap" || it.whenCode == "asap" || it.whenCode == "week" }
            .filter { q["notSent"] != "1" || it.id !in sent }
        val list = if (config.empty) emptyList() else base.filter { (hiddenBy(it) != null) == hiddenOnly }
        val sorted = if (q["sort"] == "deadline") list.sortedBy { it.leftH } else list.sortedBy { it.agoMin }
        val hiddenCount = samples().count { it.kind == tab && hiddenBy(it) != null }
        val sido = JSONObject()
        samples().filter { it.kind == tab && hiddenBy(it) == null }.groupBy { it.sido }.forEach { (k, v) -> sido.put(k, v.size) }
        val items = JSONArray()
        sorted.forEach { s -> items.put(s.raw().put("mySent", s.id in sent).put("sentState", SENT_STATES[s.id].takeIf { _ -> s.id in sent } ?: JSONObject.NULL).put("hiddenBy", if (hiddenOnly) hiddenBy(s) else JSONObject.NULL)) }
        return JSONObject().put("needsGenre", false).put("items", items).put("total", sorted.size).put("page", 0).put("hasMore", false)
            .put("myCategoryIds", JSONArray(if (config.ios) listOf("ballet", "modern") else listOf("ballet")))
            .put("newIds", JSONArray(if (config.ios) listOf(901, 911) else emptyList()))
            .apply { if (!hiddenOnly) put("hiddenCount", hiddenCount) }
            .put("sidoCounts", sido).toString()
    }

    private const val GUEST_UID = 999

    data class Sample(
        val id: Int, val uid: Int, val kind: String, val cat: String, val catLabel: String, val title: String, val target: String?,
        val region: String, val sido: String, val gu: String, val method: String, val whenCode: String, val days: List<String>,
        val times: List<String>, val formats: List<String>, val agoMin: Long, val leftH: Long, val memo: String? = null,
        val academy: String? = null, val pay: String? = null, val emp: String? = null, val guest: Boolean = false,
        /** iOS 가짜 서버 글자 규칙(형태 '개인' · 시작 '시작일 협의' · 남긴 말 칸 memo). */
        val iosStyle: Boolean = false,
    ) {
        fun raw(): JSONObject {
            val now = System.currentTimeMillis()
            val dayL = mapOf("mon" to "월", "tue" to "화", "wed" to "수", "thu" to "목", "fri" to "금", "sat" to "토", "sun" to "일")
            val timeL = mapOf("dawn" to "이른 오전", "morning" to "오전", "noon" to "오후", "afternoon" to "늦은 오후", "evening" to "저녁", "night" to "늦은 저녁")
            val fmtL = if (iosStyle) mapOf("private" to "개인", "group" to "그룹", "academy" to "학원 수업", "online" to "온라인")
            else mapOf("private" to "개인 레슨", "group" to "그룹 레슨", "academy" to "학원 수업", "online" to "온라인")
            val methodL = mapOf("visitMe" to "출강", "visitThem" to "강사 위치로", "any" to "장소 상관없음")
            val whenL = mapOf("asap" to "바로 시작", "week" to "일주일 안", "negotiable" to "시작 협의")
            return JSONObject().put("id", id).put("requesterId", uid).put("categoryId", cat).put("categoryLabel", catLabel)
                .put("status", "OPEN").put("region", region).put("regionLabel", region).put("sidoCodes", JSONArray(listOf(sido)))
                .put("createdAt", Instant.ofEpochMilli(now - agoMin * 60_000).toString())
                .put("expiresAt", Instant.ofEpochMilli(now + leftH * 3_600_000).toString())
                .put("cardTitle", title).put("targetSummary", target ?: JSONObject.NULL)
                .put("method", method).put("methodLabel", methodL[method]).put("when", whenCode)
                .put("whenLabel", if (iosStyle) (if (whenCode == "asap") "바로 시작" else "시작일 협의") else whenL[whenCode])
                .put("days", JSONArray(days)).put("dayLabels", JSONArray(days.map { dayL[it] }))
                .put("times", JSONArray(times)).put("timeLabels", JSONArray(times.map { timeL[it] }))
                .put("formats", JSONArray(formats)).put("formatLabels", JSONArray(formats.map { fmtL[it] }))
                .put("requesterKind", kind).put("requesterType", kind).put("academyName", academy ?: JSONObject.NULL)
                .put("payLabel", pay ?: JSONObject.NULL).put("employmentLabel", emp ?: JSONObject.NULL)
                .put("guestRequest", guest).put("placeOwner", if (method == "visitThem") "TEACHER" else "MEMBER")
                .put("answers", JSONArray().apply { memo?.let { put(JSONObject().put("questionId", if (iosStyle) "memo" else "detail").put("text", it)) } })
                .apply { if (kind == "ACADEMY") put("requesterBadge", "학원 요청") }
        }
    }

    fun samples(): List<Sample> = if (config.ios) IOS_SAMPLES else SAMPLES

    /** iOS MarketSmokeReqList.rows 그대로(시간 · 마감 · 글 · 회원 번호). 회원 번호 없는 904 는 비회원. */
    val IOS_SAMPLES = listOf(
        Sample(901, 71, "GENERAL", "ballet", "발레", "발레 기초부터 배우고 싶어요", "30대 여성 · 입문", "서울 강서구", "11", "11500", "visitThem", "asap",
            listOf("mon", "wed"), listOf("evening"), listOf("private"), 60, 20, "퇴근 후 주 2회 가능해요. 자세 교정 위주로 배우고 싶어요.", iosStyle = true),
        Sample(902, 72, "GENERAL", "modern", "현대무용", "입시 현대무용 레슨", "고등학생 · 입시", "서울 마포구", "11", "11440", "visitMe", "flex",
            listOf("sat", "sun"), listOf("morning"), listOf("private"), 180, 24 * 6, "예고 입시 준비 중이에요.", iosStyle = true),
        Sample(903, 73, "GENERAL", "korean", "한국무용", "한국무용 취미반 찾아요", "50대 여성 · 취미", "경기 성남시", "41", "41130", "any", "flex",
            listOf("tue", "thu"), listOf("noon"), listOf("group"), 60 * 26, 24 * 12, iosStyle = true),
        Sample(904, GUEST_UID, "GENERAL", "practical", "실용무용", "K-POP 커버댄스 배우기", "중학생 · 입문", "인천 연수구", "28", "28185", "visitThem", "asap",
            listOf("fri"), listOf("afternoon"), listOf("private"), 60 * 5, 24 * 3, "친구랑 같이 배우고 싶어요.", guest = true, iosStyle = true),
        Sample(905, 71, "GENERAL", "barre", "바레", "바레 운동 1:1 레슨", "40대 여성 · 체형 관리", "서울 송파구", "11", "11710", "visitMe", "flex",
            listOf("mon", "tue", "wed", "thu", "fri"), listOf("dawn"), listOf("private"), 60 * 48, 24 * 178, iosStyle = true),
        Sample(906, 74, "GENERAL", "ballet", "발레", "성인 발레 토슈즈 과정", "20대 여성 · 중급", "부산 해운대구", "26", "26350", "any", "flex",
            emptyList(), emptyList(), listOf("private"), 60 * 72, 24 * 9, "토슈즈 처음 신어요.", iosStyle = true),
        Sample(911, 81, "ACADEMY", "ballet", "발레", "어린이 발레 강사 모집", "주 3회 · 오후 수업", "서울 강남구", "11", "11680", "visitMe", "asap",
            listOf("mon", "wed", "fri"), listOf("afternoon"), listOf("academy"), 120, 24 * 5, academy = "무용연 발레학원", pay = "시급 4만원", emp = "프리랜서", iosStyle = true),
        Sample(912, 82, "ACADEMY", "modern", "현대무용", "입시반 현대무용 강사", "주말 · 입시반", "경기 수원시", "41", "41117", "visitMe", "flex",
            listOf("sat"), listOf("morning"), listOf("academy"), 60 * 30, 24 * 14, academy = "드림 무용학원", pay = "회당 8만원", emp = "프리랜서", iosStyle = true),
    )

    val SAMPLES = listOf(
        Sample(101, 401, "GENERAL", "ballet", "발레", "주 2회 · 오전 · 개인 레슨", "성인 · 40대 이상 · 여성", "서울 강남구", "11", "11680", "visitThem", "asap",
            listOf("tue", "fri"), listOf("morning"), listOf("private"), 40, 20, "허리가 조금 안 좋아서 천천히 배우고 싶어요"),
        Sample(102, 402, "GENERAL", "modern", "현대무용", "주 1회 · 저녁 · 그룹 레슨", "성인 · 20대 · 남성", "서울 마포구", "11", "11440", "visitMe", "negotiable",
            listOf("wed"), listOf("evening"), listOf("group"), 150, 24 * 6),
        Sample(103, 403, "GENERAL", "korean", "한국무용", "주 3회 · 오후 · 개인 레슨", "청소년 · 중학생 · 여성", "경기 성남시 분당구", "41", "41135", "any", "week",
            listOf("mon", "tue", "wed", "thu", "fri"), listOf("noon"), listOf("private"), 60 * 26, 24 * 12, "예고 입시 준비 중이에요"),
        Sample(104, 404, "GENERAL", "practical", "실용무용", "주 2회 · 늦은 저녁 · 개인 레슨", "성인 · 30대 · 여성", "인천 연수구", "28", "28185", "visitThem", "negotiable",
            listOf("sat", "sun"), listOf("night"), listOf("private"), 60 * 50, 24 * 3),
        Sample(105, 401, "GENERAL", "barre", "바레", "주 1회 · 이른 오전 · 개인 레슨", "성인 · 50대 · 여성", "서울 서초구", "11", "11650", "visitMe", "asap",
            listOf("sat"), listOf("dawn"), listOf("private"), 20, 24 * 9),
        Sample(106, GUEST_UID, "GENERAL", "ballet", "발레", "주 2회 · 저녁 · 그룹 레슨", "어린이 · 초등학생", "부산 해운대구", "26", "26350", "any", "negotiable",
            listOf("mon", "thu"), listOf("evening"), listOf("group"), 60 * 8, 24 * 20, guest = true),
        Sample(107, 405, "GENERAL", "pilates", "필라테스", "주 2회 · 늦은 오후 · 개인 레슨", "성인 · 30대 · 여성", "서울 송파구", "11", "11710", "visitThem", "week",
            listOf("tue", "thu"), listOf("afternoon"), listOf("private"), 60 * 5, 24 * 15),
        Sample(108, 406, "GENERAL", "ballet", "발레", "주 1회 · 오후 · 개인 레슨", "성인 · 30대 · 여성", "경기 수원시 영통구", "41", "41117", "visitMe", "negotiable",
            listOf("sun"), listOf("noon"), listOf("private"), 60 * 72, 24 * 25),
        Sample(109, 407, "GENERAL", "modern", "현대무용", "주 2회 · 오전 · 개인 레슨", "성인 · 20대 · 여성", "서울 종로구", "11", "11110", "visitThem", "asap",
            listOf("mon", "wed"), listOf("morning"), listOf("private"), 60 * 10, 24 * 4),
        Sample(201, 501, "ACADEMY", "ballet", "발레", "주 2회 · 저녁 · 파트타임 강사", "어린이 · 초등학생", "서울 강동구", "11", "11740", "visitMe", "asap",
            listOf("tue", "thu"), listOf("evening"), listOf("academy"), 90, 24 * 5, academy = "무용연 발레 학원", pay = "시급 4~5만 원", emp = "파트타임"),
        Sample(202, 502, "ACADEMY", "korean", "한국무용", "주 3회 · 오후 · 정규 강사", "청소년 · 고등학생", "경기 고양시 일산동구", "41", "41285", "visitMe", "negotiable",
            listOf("mon", "wed", "fri"), listOf("noon"), listOf("academy"), 60 * 30, 24 * 9, academy = "일산 예술 학원", pay = "월 250만 원", emp = "정규"),
    )

    private val REGIONS = JSONArray().apply {
        listOf(
            "11110" to "종로구", "11440" to "마포구", "11650" to "서초구", "11680" to "강남구", "11710" to "송파구", "11740" to "강동구",
            "41117" to "수원시 영통구", "41135" to "성남시 분당구", "41285" to "고양시 일산동구",
            "28185" to "연수구", "26350" to "해운대구",
        ).forEach { (c, n) ->
            val sido = mapOf("11" to "서울", "41" to "경기", "28" to "인천", "26" to "부산")[c.take(2)]
            put(JSONObject().put("code", c).put("sido", sido).put("sigungu", n).put("name", "$sido $n"))
        }
    }.toString()
}
