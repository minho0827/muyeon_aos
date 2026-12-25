package com.muyeon.app.ui.benefits.debug

import android.util.Log
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.app.ui.quote.debug.QuoteGateStub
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
 * ★ 2026-12-16 디버그 전용 가짜 서버(포인트 2차) — 앱의 세 OkHttp(Retrofit 공용 · AppHttp · NativeHttp)에 끼워 모든 요청에 직접 답한다.
 *   운영 서버로 아무것도 나가지 않는다. 앱 프로세스가 끝나면 풀린다.
 *   혜택(/benefits …) · 기능 쓰기(견적 보내기 402) · 프로필 저장(reward) · 사진 올리기를 여기서, 견적 화면의 나머지는 QuoteGateStub 표로.
 */
object PointsStub {
    internal val phase3 get() = config.phase3
    data class Config(
        /** ok | off(enabled=false) | error(500) | network(끊김) */
        val benefits: String = "ok",
        /** benefits 실패를 몇 번(그 뒤로는 ok). */
        val failTimes: Int = 1,
        val balance: Long = 50,
        val checkedToday: Boolean = false,
        val streak: Int = 2,
        val drawn: Boolean = false,
        /** 프로필 저장 응답에 reward 를 싣나. */
        val reward: Boolean = true,
        /** 무용수 프로필처럼 7일 뒤 적립(reward.waitingUntil). */
        val rewardWaiting: Boolean = false,
        /** 미션 줄 수(스크롤 시험용으로 늘린다). */
        val many: Boolean = true,
        val slowMs: Long = 0,
        /** ★ 3차 — false 면 스위치 꺼짐(새 칸 없음 · 새 길 404). */
        val phase3: Boolean = true,
        /** 다시 보내기 미리 세기를 늘 0명으로. */
        val resendZero: Boolean = false,
        /** 다시 보내기 남은 횟수. */
        val resendLeft: Int = 3,
        /** 다시 보내기 미리 세기 실패(500) 횟수 — 섹션 오류 시험. */
        val boostFail: Int = 0,
        /** ★ 12-17 관리자가 바꾼 금액 흉내 — "POSTING_BUMP=400,REMIND=150,drawMin=30,streakDays=4" (빈 값 = 지금 값). */
        val costs: String = "",
        /** ★ 12-17 포인트 구매 — false 면 구매 스위치 꺼짐. */
        val purchase: Boolean = true,
        /** POST /points/purchase/google 실패(500) 횟수 — 결제됐는데 확인 실패 시험. */
        val purchaseFail: Int = 0,
        /** ★ 12-18 혜택 응답 showSpend — false 면 '포인트 쓰는 곳' 줄 숨김 시험. */
        val showSpend: Boolean = true,
        /** ★ 12-18 SNS 인증 1안 — sns_instagram 시작 상태: go | waiting(관리자 확인 중) | rejected(반려 · 다시 올리기). */
        val sns: String = "go",
        /** POST /benefits/sns/:code/proof 실패(500) 횟수 — [확인] 실패 시험. */
        val proofFail: Int = 0,
    )

    /** 관리자 금액(가짜) — 없으면 [def]. */
    fun costOf(key: String, def: Long): Long =
        config.costs.split(",").mapNotNull { it.split("=").takeIf { p -> p.size == 2 } }.firstOrNull { it[0].trim() == key }?.get(1)?.trim()?.toLongOrNull() ?: def

    @Volatile private var purchaseFailLeft = 0
    private val purchased = mutableMapOf<String, Long>()

    /** 가격 → 받는 포인트(관리자 값 흉내 — "P3000=3500" 처럼 costs 로 바꿀 수 있음). */
    private fun purchaseProducts(): String {
        if (!config.purchase) return """{"enabled":false,"products":[]}"""
        val a = org.json.JSONArray()
        listOf(1000L to 1000L, 3000L to 3300L, 10000L to 11500L, 30000L to 36000L).forEach { (price, pts) ->
            val p = costOf("P$price", pts)
            a.put(JSONObject().put("code", "P$price").put("productId", "kr.co.muyeon.app.points.$price").put("price", price).put("points", p).put("bonus", p - price))
        }
        return JSONObject().put("enabled", true).put("products", a)
            .put("notice", org.json.JSONArray(listOf("구매 포인트는 앱 기능에만 사용", "현금 · 상품 교환 불가", "유효기간 5년", "사용하지 않은 포인트는 구매 7일 안 환불 요청 가능(스토어 정책 따름)"))).toString()
    }

    /** 같은 토큰 = 같은 결과(한 번만 적립). */
    @Synchronized private fun purchaseGoogle(sent: String): Pair<Int, String> {
        if (purchaseFailLeft > 0) { purchaseFailLeft -= 1; return 500 to """{"statusCode":500,"message":"stub"}""" }
        val o = JSONObject(sent.ifBlank { "{}" })
        val token = o.optString("purchaseToken"); val pid = o.optString("productId")
        val price = pid.substringAfterLast('.').toLongOrNull() ?: return 400 to """{"statusCode":400,"message":"bad product"}"""
        val pts = purchased.getOrPut(token) {
            val p = costOf("P$price", mapOf(1000L to 1000L, 3000L to 3300L, 10000L to 11500L, 30000L to 36000L)[price] ?: price)
            balance += p; p
        }
        return 200 to JSONObject().put("purchaseId", purchased.keys.indexOf(token) + 1).put("points", pts).put("balance", balance).toString()
    }

    private fun costsBody(): String {
        val d = com.muyeon.app.ui.points.PointCostTable.DEFAULT
        val costs = JSONObject(); val items = org.json.JSONArray()
        d.costs.forEach { (f, v) -> val c = costOf(f, v); costs.put(f, c); items.put(JSONObject().put("feature", f).put("label", f).put("cost", c)) }
        val s = JSONObject().put("attendance", costOf("attendance", d.attendance)).put("attendanceStreakDays", costOf("streakDays", d.streakDays.toLong()))
            .put("streakBonus", costOf("streakBonus", d.streakBonus.toLong())).put("drawMin", costOf("drawMin", d.drawMin)).put("drawMax", costOf("drawMax", d.drawMax))
            .put("drawMaxMultiplier", costOf("drawMaxMultiplier", d.drawMaxMultiplier.toLong()))
        return JSONObject().put("enabled", true).put("version", if (config.costs.isBlank()) 1 else 2).put("costs", costs).put("items", items).put("settings", s).toString()
    }

    @Volatile var config = Config()
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    const val TAG = "PointsStub"
    private var installed = false

    private var balance = 50L
    private var checked = false
    private var streak = 2
    private var drawn = false
    private var drawAmount: Long? = null
    private var benefitsFails = 0
    /** 미션 코드 → 상태(go|claim|waiting|done). */
    private val states = linkedMapOf<String, String>()
    // ★ 3차 상태 — 끌어올린 공고("JOB-11") · 재알림 · 다시 보내기.
    private val bumped = mutableSetOf<String>()
    private var remindDone = false
    private var resendLeft = 3
    private var resendToday = false
    private var boostFails = 0
    private var proofFailLeft = 0
    private val rejected = mutableMapOf<String, String?>()

    private val stub = Interceptor(::answer)

    @Synchronized fun install() {
        // ★ 12-17 다른 가짜 서버(PostingDetailStub 등)가 같은 프로세스에서 갈아 끼웠으면 다시 끼운다.
        if (installed && AppHttp.client.interceptors.contains(stub)) return
        val koinClient = runCatching { org.koin.core.context.GlobalContext.get().get<OkHttpClient>() }.getOrNull()
        for (c in listOfNotNull(AppHttp.client, NativeHttp.sharedClient, com.muyeon.app.ui.common.AiAutofillApi.sharedClient, koinClient)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(stub))
        }
        installed = true
    }

    @Synchronized fun reset(c: Config) {
        purchaseFailLeft = c.purchaseFail
        purchased.clear()
        config = c
        calls.clear()
        balance = c.balance; checked = c.checkedToday; streak = c.streak; drawn = c.drawn; drawAmount = if (c.drawn) 110 else null
        benefitsFails = 0
        states.clear()
        MISSIONS.forEach { states[it.code] = it.state }
        rejected.clear(); proofFailLeft = c.proofFail
        when (c.sns) {
            "waiting" -> states["sns_instagram"] = "waiting"
            "rejected" -> rejected["sns_instagram"] = "팔로우 표시가 안 보임"
        }
        bumped.clear(); remindDone = false; resendLeft = c.resendLeft; resendToday = false; boostFails = 0
        QuoteGateStub.config = QuoteGateStub.Config(gate = "pass", send = "ok")
    }

    fun count(prefix: String) = calls.count { it.startsWith(prefix) }

    // ★ 3차 가짜 서버(Phase3Stub)가 같은 잔액 · 상태를 쓴다.
    internal var stubBalance: Long get() = balance; set(v) { balance = v }
    // ★ 12-17 EarnLoopStub(다른 패키지)이 잔액을 늘린다.
    fun addBalance(n: Long) { balance += n }
    fun currentBalance(): Long = balance
    internal val stubBumped get() = bumped
    internal var stubRemindDone: Boolean get() = remindDone; set(v) { remindDone = v }
    internal var stubResendLeft: Int get() = resendLeft; set(v) { resendLeft = v }
    internal var stubResendToday: Boolean get() = resendToday; set(v) { resendToday = v }
    internal var stubBoostFails: Int get() = boostFails; set(v) { boostFails = v }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path $sent".trim()
        Log.i(TAG, "${req.method} $path ${sent.take(200)}")
        if (config.slowMs > 0 && path == "/benefits") Thread.sleep(config.slowMs)
        val (code, text) = synchronized(this) { com.muyeon.app.ui.postingai.debug.PostingAiStub.route(req.method, path, req.url.query.orEmpty(), sent) ?: com.muyeon.app.ui.jobposting.power.debug.PowerStub.route(req.method, path, sent) ?: com.muyeon.app.ui.cover.debug.CoverStub.route(req.method, path, sent) ?: com.muyeon.app.ui.blocks.debug.BlocksStub.route(req.method, path) ?: com.muyeon.app.ui.earnloop.debug.EarnLoopStub.route(req.method, path, req.url.encodedQuery.orEmpty(), sent) ?: Phase3Stub.route(req.method, path, req.url.query.orEmpty(), sent) ?: com.muyeon.app.ui.ailesson.debug.AiLessonStub.routeLessonTemplates(req.method, path, sent) ?: route(req.method, path, sent) }
        if (code == -1) throw java.io.IOException("stub offline")
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private fun route(method: String, path: String, sent: String): Pair<Int, String> = when {
        method == "GET" && path == "/benefits" -> benefits()
        method == "POST" && path == "/benefits/attendance" -> {
            if (checked) 200 to """{"amount":0,"streak":$streak,"balance":$balance,"already":true}"""
            else {
                checked = true; streak += 1
                val amt = if (streak % 3 == 0) 20L else 10L
                balance += amt
                200 to """{"amount":$amt,"streak":$streak,"balance":$balance}"""
            }
        }
        method == "POST" && path == "/benefits/draw" -> {
            drawn = true; drawAmount = 110; balance += 110
            200 to """{"amount":110,"balance":$balance,"multiplier":3}"""
        }
        method == "POST" && path.startsWith("/benefits/missions/") && path.endsWith("/claim") -> {
            val code = path.removePrefix("/benefits/missions/").removeSuffix("/claim")
            val m = MISSIONS.firstOrNull { it.code == code }
            if (m == null || states[code] != "claim") 400 to """{"statusCode":400,"message":"받을 포인트 없음"}"""
            else { states[code] = "done"; balance += m.amount; 200 to """{"claimed":${m.amount},"balance":$balance}""" }
        }
        method == "POST" && path.startsWith("/benefits/sns/") && path.endsWith("/proof") -> {
            val code = path.removePrefix("/benefits/sns/").removeSuffix("/proof")
            if (proofFailLeft > 0) { proofFailLeft--; 500 to """{"statusCode":500,"message":"서버 오류"}""" }
            else {
                states[code] = "waiting"; rejected.remove(code); com.muyeon.app.ui.earnloop.debug.GrowStub.proof(code)
                200 to """{"state":"waiting","waitingUntil":"2026-12-17T06:00:00.000Z"}"""
            }
        }
        method == "POST" && path == "/benefits/share-visit" -> 200 to """{"status":"recorded"}"""
        method == "GET" && path == "/points/costs" -> 200 to costsBody()
        method == "GET" && path == "/points/purchase/products" -> 200 to purchaseProducts()
        method == "POST" && path == "/points/purchase/google" -> purchaseGoogle(sent)
        method == "GET" && path == "/points/me" -> 200 to """{"enabled":${config.benefits != "off"},"earn":true,"spend":true,"balance":$balance,"totalEarned":$balance,"totalSpent":0,"totalExpired":0,"debt":0,"expiringSoon":null}"""
        method == "GET" && path == "/points/history" -> 200 to history()
        method == "GET" && path == "/points/rules" -> 200 to """{"enabled":true,"earn":true,"spend":true,"expiryYears":1,"minBalance":1000,"unit":100,"maxRate":0.5}"""
        path == "/uploads/image" || path.startsWith("/uploads") -> 200 to """{"url":"https://stub.muyeon/proof.jpg","imageUrl":"https://stub.muyeon/proof.jpg"}"""
        // 견적 보내기 200P — 모자라면 402(서버 point-features insufficientBody 모양 그대로).
        method == "POST" && path.endsWith("/responses") -> {
            if (balance < 200) 402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", "QUOTE_SEND")
                .put("required", 200).put("balance", balance).put("shortfall", 200 - balance).put("label", "견적 보내기")
                .put("message", "포인트 부족 · 견적 보내기 200P · ${200 - balance}P 더 필요")
                .put("quick", JSONArray().put(q("comment", "스타일 댓글 쓰기", 100)).put(q("attendance", "출석 체크", 10)).put(q("draw", "오늘의 포인트 뽑기", 50))).toString()
            else { balance -= 200; 200 to "{}" }
        }
        // 프로필 저장 — 첫 저장에 +500P.
        (path == "/resumes" || Regex("/resumes/\\d+").matches(path)) && method != "GET" -> {
            val first = config.reward && states["profile_teacher"] != "done"
            if (first) { states["profile_teacher"] = "done"; balance += 500 }
            val reward = if (config.rewardWaiting) """{"points":500,"code":"profile_dancer","waitingUntil":"2026-12-23T03:00:00.000Z"}"""
            else """{"points":500,"code":"profile_teacher"}"""
            if (first && config.rewardWaiting) balance -= 500 // 예정 — 아직 안 들어옴
            200 to (if (first) """{"id":7,"reward":$reward}""" else """{"id":7,"reward":null}""")
        }
        else -> QuoteGateStub.route(method, path, sent)
    }

    private fun q(code: String, title: String, amount: Int) = JSONObject().put("code", code).put("title", title).put("amount", amount)

    private fun benefits(): Pair<Int, String> {
        val c = config
        if (c.benefits == "off") return 200 to """{"enabled":false}"""
        if ((c.benefits == "error" || c.benefits == "network") && benefitsFails < c.failTimes) {
            benefitsFails++
            return if (c.benefits == "network") -1 to "" else 500 to """{"message":"서버 점검 중"}"""
        }
        val list = JSONArray()
        MISSIONS.filter { config.many || it.core }.forEach { m ->
            val st = states[m.code] ?: m.state
            list.put(
                JSONObject().put("code", m.code).put("group", m.group).put("title", m.title).put("subtitle", m.subtitle ?: JSONObject.NULL)
                    .put("amount", m.amount).put("amountText", m.amountText ?: JSONObject.NULL).put("state", st)
                    .put("progress", m.max?.let { JSONObject().put("cur", 1).put("max", it) } ?: JSONObject.NULL)
                    .put("claimable", if (st == "claim") m.amount else 0)
                    .put("waitingUntil", if (st == "waiting") "2026-12-17T06:00:00.000Z" else JSONObject.NULL)
                    .put("go", if (st == "go") JSONObject().put("native", m.native).put("params", JSONObject(m.params)).put("webPath", m.webPath) else JSONObject.NULL)
                    .put("note", JSONObject.NULL)
                    // ★ 12-18 반려 — 서버는 state=go 에 rejected · rejectedNote 를 붙인다.
                    .apply { if (st == "go" && m.code in rejected) put("rejected", true).put("rejectedNote", rejected[m.code] ?: JSONObject.NULL) },
            )
        }
        val o = JSONObject().put("enabled", true).put("earn", true).put("spend", true).put("showSpend", c.showSpend).put("balance", balance).put("events", JSONArray())
            .put("missions", list)
            .put("attendance", JSONObject().put("checkedToday", checked).put("streak", streak).put("todayAmount", if (checked) 10 else if ((streak + 1) % 3 == 0) 20 else 10))
            .put("draw", JSONObject().put("drawnToday", drawn).put("amount", drawAmount ?: JSONObject.NULL).put("multiplier", 3))
        com.muyeon.app.ui.earnloop.debug.EarnLoopStub.decorate(o) // ★ 12-17 포인트 계속 모으기 A안
        return 200 to o.toString()
    }

    private fun history(): String {
        val items = JSONArray()
        listOf("mission_attendance" to 10, "mission_draw" to 110, "mission_comment" to 100, "mission_profile_teacher" to 500, "spend_feature" to -200, "refund_feature" to 200, "mission_sns_instagram" to 300, "mission_revoke" to -100)
            .forEachIndexed { i, (r, a) ->
                items.put(JSONObject().put("id", 100 - i).put("amount", a).put("reason", r).put("balanceAfter", 1000).put("expiresAt", JSONObject.NULL).put("createdAt", "2026-12-16T0${i}:00:00.000Z"))
            }
        return JSONObject().put("enabled", true).put("items", items).put("nextCursor", JSONObject.NULL).toString()
    }

    private data class M(
        val code: String, val group: String, val title: String, val subtitle: String?, val amount: Int, val state: String,
        val native: String = "StyleFeed", val webPath: String = "/style", val params: Map<String, String> = emptyMap(),
        val amountText: String? = null, val max: Int? = null, val core: Boolean = false,
    )

    private val MISSIONS = listOf(
        M("attendance", "daily", "출석 체크", "3일 연속 2배", 10, "go", core = true),
        M("draw", "daily", "오늘의 포인트 뽑기", "미션 할수록 최대 5배", 50, "go", amountText = "최대 200P", core = true),
        M("comment", "activity", "스타일 댓글 쓰기", "남의 글 · 10자 이상", 100, "claim", max = 5, core = true),
        M("style_post", "activity", "스타일 글 올리기", "사진 1장 + 20자 이상", 200, "go", "StyleCompose", "/style/write", core = true),
        M("lesson_create", "lesson", "AI로 레슨 만들기", "첫 3개", 300, "go", "LessonTemplates", "/lessons/new", max = 3),
        M("scrap_received", "lesson", "내 레슨 찜 받기", null, 20, "go", "MyLessons", "/myLessons", max = 10),
        M("request_received", "lesson", "레슨 요청 받기", "24시간 뒤 적립", 100, "waiting", "MyLessons", "/myLessons", max = 5),
        M("review_received", "lesson", "리뷰 받기", null, 100, "done"),
        M("review_write", "review", "리뷰 쓰기", "레슨 뒤 30일 안 · 20자 이상", 100, "go", "MyLessonsDone", "/myQuotes"),
        M("review_photo_write", "review", "사진 리뷰 쓰기", "사진 1장 이상", 200, "go", "MyLessonsDone", "/myQuotes"),
        M("review_helpful", "review", "리뷰 도움돼요 받기", null, 10, "unavailable"),
        M("profile_teacher", "profile", "강사 프로필 등록", "사진 · 소개 30자 · 경력 1줄", 500, "go", "ProfileEdit", "/myProfile", mapOf("role" to "TEACHER"), core = true),
        M("profile_dancer", "profile", "무용수 프로필 등록", "공개 7일 유지 뒤", 500, "go", "ProfileEdit", "/myProfile", mapOf("role" to "DANCER")),
        M("academy_verified", "profile", "학원 인증", "사업자 확인", 500, "go", "AcademyVerify", "/verify/academy"),
        M("sns_instagram", "sns", "인스타그램 팔로우", "@muyeon.official", 300, "go", "External", "https://www.instagram.com/muyeon.official", mapOf("url" to "https://www.instagram.com/muyeon.official"), core = true),
        M("sns_youtube", "sns", "유튜브 구독", null, 300, "go", "External", "https://www.youtube.com/@muyeon.official", mapOf("url" to "https://www.youtube.com/@muyeon.official")),
        M("sns_kakao", "sns", "카카오 채널 추가", null, 300, "go", "External", "https://pf.kakao.com/_muyeon", mapOf("url" to "https://pf.kakao.com/_muyeon")),
        M("share_visit", "invite", "링크 공유", "링크로 1명 들어오면", 50, "go", "ShareSheet", "/benefits", max = 2),
        M("invite", "invite", "친구 초대", "친구 가입 · 본인 인증 · 프로필 공개", 500, "go", "InviteFriends", "/invite"),
    )
}
