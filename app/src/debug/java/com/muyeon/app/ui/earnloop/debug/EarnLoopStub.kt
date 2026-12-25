package com.muyeon.app.ui.earnloop.debug

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * ★ 2026-12-17 디버그 전용 가짜 서버(포인트 계속 모으기 A안) — PointsStub 이 먼저 여기에 묻는다. 모르는 길이면 null.
 *   서버 모양(earn-loop.service · dance-qna.service) 그대로. [Config.on]=false 면 스위치 모두 꺼짐(새 칸 없음 · 새 길 404).
 */
object EarnLoopStub {
    data class Config(
        /** false = 스위치 모두 꺼짐. */
        val on: Boolean = true,
        /** 무용 질문 목록: ok | empty | error(실패 [qnaFail] 번 뒤 ok) | off(404 DANCE_QNA_OFF). */
        val qna: String = "ok",
        val qnaFail: Int = 1,
        /** 본인 인증 전(비트 note=identity). */
        val identity: Boolean = false,
        /** 오늘 미션 했나(영양제 · 줍기 보너스). */
        val mission: Boolean = true,
        /** 레슨 홍보 공개 레슨 수. */
        val promoLessons: Int = 2,
        /** false = 광고 알림 수신 동의 없음(알림 받기 → consentRequired). */
        val consent: Boolean = true,
        /** GET /benefits pickup.reminderConsent(처음부터 동의 없음으로 알려 주는지). */
        val consentView: Boolean = true,
        /** 내 질문에서 본인 인증 했나(false → 채택 0P · asker_unverified). */
        val askerVerified: Boolean = true,
        /** true = 내가 강사·무용수가 아님 → 답변 reason "role". */
        val answerRole: Boolean = false,
        /** ★ 12-25 비트 키우기. */
        val grow: GrowStub.Setup = GrowStub.Setup(),
    )

    @Volatile var config = Config()
    private val SEOUL = ZoneId.of("Asia/Seoul")
    private val NOT_FOUND = 404 to """{"statusCode":404,"message":"Not Found"}"""
    private val QNA_OFF = 404 to """{"statusCode":404,"code":"DANCE_QNA_OFF","message":"진행 중인 기능이 아닙니다."}"""

    // 비트
    private var cells = 5; private var stage = 2; private var harvests = 0; private var watered = false; private var nutrient = false; private var weekHarvests = 0
    // 줍기
    private var picked = false; private var reminder = false; private var agreed = false
    // 무용 질문
    private var qnaFails = 0
    private val questions = mutableListOf<Q>()
    private var nextId = 150

    private data class A(val id: Int, var body: String, val authorId: Int, val name: String, val teacher: Boolean, val mine: Boolean, var adopted: Boolean = false)
    private data class Q(val id: Int, val title: String, val body: String, val genre: String?, var status: String, val mine: Boolean, val name: String, val hoursAgo: Long, val answers: MutableList<A>)

    @Synchronized fun reset(c: Config) {
        config = c
        cells = c.grow.cells; stage = 2; harvests = 0; watered = c.grow.watered; nutrient = c.grow.fed; weekHarvests = if (c.grow.block == "week_cap") 2 else 0
        picked = false; reminder = false; agreed = false
        qnaFails = 0; nextId = 150
        GrowStub.reset(c.grow)
        questions.clear()
        questions += Q(101, "발레 입시 6개월 전 준비 순서?", "예중 입시 6개월 남음. 기본기 · 작품 · 체력 중 무엇부터 해야 하는지 궁금합니다.", "BALLET", "OPEN", true, "나", 2,
            mutableListOf(
                A(201, "기본기 3개월 · 작품 2개월 · 마지막 1개월은 실전 연습 순서를 권합니다. 바 · 센터 매일 1시간 이상 꼭 하세요.", 31, "김발레 강사", true, false),
                A(202, "저는 작품부터 했는데 기본기가 부족해서 후회했어요. 기본기 먼저 하세요!", 32, "무용학생", false, false),
            ))
        questions += Q(102, "턴아웃 할 때 무릎이 아파요", "턴아웃 연습만 하면 무릎 안쪽이 아픕니다. 자세 문제인지 궁금합니다.", "BALLET", "OPEN", false, "취미발레", 5,
            mutableListOf(A(203, "고관절에서 돌리지 않고 무릎에서 돌리면 아플 수 있어요. 각도를 줄여 보세요.", 33, "현대무용수", false, false)))
        questions += Q(103, "성인 발레 처음인데 토슈즈는 언제?", "성인 취미 발레 시작 3개월 차입니다.", "BALLET", "ADOPTED", false, "초보", 30,
            mutableListOf(A(204, "보통 1~2년 기본기 뒤에 선생님과 상의해서 시작합니다. 발목 힘이 먼저예요.", 34, "이토슈 강사", true, false, adopted = true)))
        questions += Q(104, "한국무용 장단 익히는 방법", (1..12).joinToString("\n") { "$it 번째 줄 — 장단이 너무 헷갈립니다. 굿거리 · 자진모리 구분이 어렵습니다." }, "KOREAN", "CLOSED", false, "장단고민", 400, mutableListOf())
    }

    fun route(method: String, path: String, query: String, sent: String): Pair<Int, String>? {
        val on = config.on
        return when {
            path == "/benefits/beet" -> if (!on) 200 to """{"enabled":false}""" else 200 to beet().toString()
            path in GrowStub.PATHS -> if (!on) NOT_FOUND else GrowStub.route(path, sent) ?: NOT_FOUND
            path.startsWith("/benefits/beet/") && method == "POST" -> if (!on) NOT_FOUND else JSONObject(sent.ifBlank { "{}" }).let { beetAct(path.substringAfterLast('/'), it.optString("snack").ifBlank { null }, it.optString("order").ifBlank { null }) }
            path == "/benefits/pickup" && method == "POST" -> if (!on) NOT_FOUND else pickup()
            path == "/benefits/pickup/reminder" && method == "POST" -> when {
                !on -> NOT_FOUND
                // ★ 12-18 agreeAll(알림 모두 켜기) — 운영 서버처럼 동의까지 켜고 agreedAt 을 준다.
                JSONObject(sent.ifBlank { "{}" }).optBoolean("agreeAll") -> {
                    reminder = true; agreed = true
                    200 to JSONObject().put("reminder", true).put("agreedAt", "2026-12-17T15:30:00.000Z").toString()
                }
                !config.consent && !agreed -> 200 to """{"reminder":false,"consentRequired":true,"settingsPath":"/notificationSettings"}"""
                else -> { reminder = JSONObject(sent.ifBlank { "{}" }).optBoolean("on"); 200 to """{"reminder":$reminder}""" }
            }
            path == "/benefits/quote-outcomes" -> if (!on) 200 to """{"enabled":false,"items":[]}""" else 200 to outcomes(query)
            path == "/benefits/lesson-promo" -> if (!on) 200 to """{"enabled":false}""" else 200 to promo()
            path == "/benefits/lesson-promo/visit" -> 200 to """{"status":"ok"}"""
            path == "/quotes/sent/page" -> 200 to sentQuotes()
            path.startsWith("/dance-qna") -> if (!on) QNA_OFF else qna(method, path, query, sent)
            else -> null
        }
    }

    /** GET /benefits 에 새 칸 · 새 미션 줄을 더한다(꺼짐이면 그대로). */
    fun decorate(o: JSONObject) {
        if (!config.on) return
        o.put("beet", beet()).put("pickup", pickupView())
        val list = o.optJSONArray("missions") ?: JSONArray()
        val keep = JSONArray()
        for (i in 0 until list.length()) list.optJSONObject(i)?.takeIf { it.optString("code") != "share_visit" }?.let { keep.put(it) }
        fun m(code: String, group: String, title: String, sub: String, amount: Int, state: String, native: String, web: String, max: Int? = null, cur: Int = 0) =
            JSONObject().put("code", code).put("group", group).put("title", title).put("subtitle", sub).put("amount", amount).put("amountText", JSONObject.NULL)
                .put("state", state).put("progress", max?.let { JSONObject().put("cur", cur).put("max", it) } ?: JSONObject.NULL)
                .put("claimable", if (state == "claim") amount else 0).put("waitingUntil", JSONObject.NULL)
                .put("go", if (state == "go") JSONObject().put("native", native).put("params", JSONObject()).put("webPath", web) else JSONObject.NULL).put("note", JSONObject.NULL)
        keep.put(m("qna_adopted", "activity", "무용 질문 답변", "채택되면 적립", 50, "go", "DanceQna", "/benefits/qna"))
        keep.put(m("promo_visit", "invite", "내 레슨 홍보", "링크로 1명 들어오면", 50, "go", "LessonPromo", "/benefits/promo", max = 2))
        keep.put(m("quote_reply", "lesson", "견적 답장 받기", "학생이 답장하면 견적 포인트 돌려받기", 100, "claim", "MyQuotesSent", "/myQuotes"))
        keep.put(m("quote_booked", "lesson", "견적 예약 확정", "예약금 결제 7일 뒤", 100, "go", "MyQuotesSent", "/myQuotes"))
        o.put("missions", keep)
    }

    private fun weekDays(): List<String> {
        val today = LocalDate.now(SEOUL)
        val mon = today.minusDays((today.dayOfWeek.value - 1).toLong())
        return (0..6).map { mon.plusDays(it.toLong()).toString() }
    }

    private fun beet(): JSONObject {
        val today = LocalDate.now(SEOUL).toString()
        val week = JSONArray()
        weekDays().forEachIndexed { i, d ->
            val past = d < today
            week.put(JSONObject().put("day", d).put("watered", if (d == today) watered else past && i % 2 == 0).put("nutrient", if (d == today) nutrient else past && i == 0).put("harvested", false))
        }
        val goal = 7
        return JSONObject().put("enabled", true).put("cells", cells).put("goal", goal).put("stage", stage).put("harvestCount", harvests)
            .put("wateredToday", watered).put("nutrientToday", nutrient).put("nutrientAvailable", config.mission && !nutrient && cells < goal)
            .put("canHarvest", cells >= goal && weekHarvests < 2).put("harvestAmount", 300).put("weekHarvests", weekHarvests).put("weekMax", 2)
            .put("week", week).put("note", if (config.identity) "identity" else JSONObject.NULL)
            .apply { if (!config.identity) growth()?.let { put("growth", it) } }
    }

    private fun growth() = GrowStub.view()?.put("harvestBlock", GrowStub.block?.takeIf { cells >= 7 } ?: JSONObject.NULL)

    private fun beetAct(action: String, snack: String?, order: String?): Pair<Int, String> {
        if (config.identity) return 200 to """{"status":"ineligible","reason":"identity"}"""
        val goal = 7
        val status = when (action) {
            "water" -> when { watered -> "already"; cells >= goal -> "full"; else -> { watered = true; cells++; "ok" } }
            "nutrient" -> GrowStub.give(snack, order)?.let { (s, power) -> cells = minOf(goal, cells + power); s } ?: when { nutrient -> "already"; cells >= goal -> "full"; config.mission -> feed(); else -> "no_mission" }
            "harvest" -> when { cells < goal -> "not_ready"; weekHarvests >= 2 -> "week_cap"; GrowStub.block == "month_cap" -> "month_cap"; else -> { cells = 0; stage++; harvests++; weekHarvests++; "ok" } }
            else -> return NOT_FOUND
        }
        if (action == "nutrient" && status == "ok" && GrowStub.drop()) return -1 to ""
        val amount = if (action == "harvest" && status == "ok") 300 else 0
        if (amount > 0) com.muyeon.app.ui.benefits.debug.PointsStub.addBalance(amount.toLong())
        return 200 to JSONObject().put("status", status).put("cells", cells).put("goal", goal).put("stage", stage).put("canHarvest", cells >= goal)
            .put("nutrientAvailable", config.mission && !nutrient && cells < goal).put("amount", amount).put("balance", com.muyeon.app.ui.benefits.debug.PointsStub.currentBalance()).toString()
    }

    private fun feed(): String { nutrient = true; cells++; return "ok" }

    private fun pickupView(): JSONObject = JSONObject().put("pickedToday", picked).put("todayAmount", 6).put("bonus", 2).put("bonusReady", config.mission)
        .put("tomorrowAmount", 7).put("maxAmount", 10).put("streak", if (picked) 3 else 2).put("reminder", reminder)
        .put("reminderConsent", config.consentView || agreed).put("settingsPath", "/notificationSettings")

    private fun pickup(): Pair<Int, String> {
        if (picked) return 200 to JSONObject().put("amount", 0).put("base", JSONObject.NULL).put("bonus", JSONObject.NULL).put("streak", 3).put("tomorrowAmount", 7).put("maxAmount", 10)
            .put("balance", com.muyeon.app.ui.benefits.debug.PointsStub.currentBalance()).put("already", true).toString()
        picked = true
        val bonus = if (config.mission) 2 else 0
        com.muyeon.app.ui.benefits.debug.PointsStub.addBalance(6L + bonus)
        return 200 to JSONObject().put("amount", 6 + bonus).put("base", 6).put("bonus", bonus).put("streak", 3).put("tomorrowAmount", 7).put("maxAmount", 10)
            .put("balance", com.muyeon.app.ui.benefits.debug.PointsStub.currentBalance()).put("already", false).toString()
    }

    private fun outcomes(query: String): String {
        val ids = query.substringAfter("responseIds=", "").substringBefore('&').split("%2C", ",").mapNotNull { it.trim().toIntOrNull() }
        val items = JSONArray()
        fun st(s: String, a: Int) = JSONObject().put("status", s).put("amount", a)
        ids.forEach { id ->
            val (r, b) = when (id) { 901 -> st("paid", 100) to st("waiting", 100); 902 -> st("ready", 100) to st("none", 0); else -> st("none", 0) to st("none", 0) }
            items.put(JSONObject().put("responseId", id).put("charged", 200).put("reply", r).put("booked", b))
        }
        return JSONObject().put("enabled", true).put("items", items).toString()
    }

    private fun sentQuotes(): String {
        val items = JSONArray()
        listOf(Triple(901, "ballet", "서울 마포구"), Triple(902, "kpop", "경기 성남시"), Triple(903, "modern", "서울 강남구")).forEachIndexed { i, (id, cat, region) ->
            items.put(
                JSONObject().put("id", id).put("quoteId", 300 + i).put("price", "회당 50,000원").put("priceAmount", 50000).put("priceUnit", "SESSION")
                    .put("message", "안녕하세요").put("status", "SENT").put("createdAt", Instant.now().minus((i + 1) * 3L, ChronoUnit.HOURS).toString())
                    .put("categoryId", cat).put("region", region).put("quoteStatus", "OPEN")
                    .put("customer", JSONObject().put("id", 50 + i).put("name", "회원${i + 1}").put("nickname", "회원${i + 1}")),
            )
        }
        return JSONObject().put("items", items).put("nextCursor", JSONObject.NULL).toString()
    }

    private fun promo(): String {
        val lessons = JSONArray()
        if (config.promoLessons >= 1) lessons.put(JSONObject().put("lessonId", 501).put("title", "성인 취미 발레 첫 달 4회").put("image", JSONObject.NULL)
            .put("link", "https://muyeon.co.kr/lessons/501?pc=AB12CD").put("promoText", "국립발레단 10년 · 성인 취미 발레 첫 달 4회. 마포 소규모 2:1 레슨").put("hashtags", JSONArray(listOf("성인발레", "마포발레"))))
        if (config.promoLessons >= 2) lessons.put(JSONObject().put("lessonId", 502).put("title", "현대무용 입시 개인 레슨").put("image", JSONObject.NULL)
            .put("link", "https://muyeon.co.kr/lessons/502?pc=AB12CD").put("promoText", "현대무용 입시 · 서울 강남 · 회당 6만원").put("hashtags", JSONArray()))
        return JSONObject().put("enabled", true).put("code", "AB12CD").put("visitAmount", 50).put("dailyCap", 100).put("requestAmount", 200).put("todayEarned", 50).put("lessons", lessons).toString()
    }

    // ───────────────────────── 무용 질문 ─────────────────────────

    private fun author(id: Int, name: String, teacher: Boolean) = JSONObject().put("id", id).put("name", name).put("image", JSONObject.NULL).put("isTeacher", teacher)
    private fun ago(h: Long) = Instant.now().minus(h, ChronoUnit.HOURS).toString()

    private fun qna(method: String, path: String, query: String, sent: String): Pair<Int, String> {
        val body = JSONObject(sent.ifBlank { "{}" })
        val qm = Regex("^/dance-qna/questions/(\\d+)$").find(path)
        val am = Regex("^/dance-qna/questions/(\\d+)/answers$").find(path)
        val adm = Regex("^/dance-qna/questions/(\\d+)/adopt$").find(path)
        val dam = Regex("^/dance-qna/answers/(\\d+)$").find(path)
        return when {
            method == "GET" && path == "/dance-qna/questions" -> list(query)
            method == "GET" && qm != null -> detail(qm.groupValues[1].toInt())
            method == "POST" && path == "/dance-qna/questions" -> {
                val id = nextId++
                questions.add(0, Q(id, body.optString("title"), body.optString("body"), body.optString("genre").ifBlank { null }, "OPEN", true, "나", 0, mutableListOf()))
                200 to """{"id":$id,"bounty":0}"""
            }
            method == "DELETE" && qm != null -> {
                val q = questions.firstOrNull { it.id == qm.groupValues[1].toInt() } ?: return NOT_FOUND
                if (q.answers.isNotEmpty()) 409 to """{"statusCode":409,"code":"QNA_HAS_ANSWERS","message":"답변이 달린 질문은 지울 수 없습니다."}"""
                else { questions.remove(q); 200 to """{"deleted":true}""" }
            }
            method == "POST" && am != null -> {
                val q = questions.firstOrNull { it.id == am.groupValues[1].toInt() } ?: return NOT_FOUND
                val text = body.optString("body")
                val id = nextId++
                q.answers += A(id, text, 1, "나", false, true)
                val meaningful = text.count { it.isLetterOrDigit() }
                val reason = when { meaningful < 30 -> "short"; Regex("01[0-9]-?\\d{3,4}-?\\d{4}|https?://").containsMatchIn(text) -> "contact"; config.answerRole -> "role"; else -> null }
                200 to JSONObject().put("id", id).put("rewardable", reason == null).put("reason", reason ?: JSONObject.NULL).toString()
            }
            method == "DELETE" && dam != null -> {
                val id = dam.groupValues[1].toInt()
                val q = questions.firstOrNull { qq -> qq.answers.any { it.id == id } } ?: return NOT_FOUND
                val a = q.answers.first { it.id == id }
                if (a.adopted) 409 to """{"statusCode":409,"code":"QNA_ADOPTED","message":"채택된 답변은 지울 수 없습니다."}""" else { q.answers.remove(a); 200 to """{"deleted":true}""" }
            }
            method == "POST" && adm != null -> {
                val q = questions.firstOrNull { it.id == adm.groupValues[1].toInt() } ?: return NOT_FOUND
                val a = q.answers.firstOrNull { it.id == body.optInt("answerId") } ?: return NOT_FOUND
                a.adopted = true; q.status = "ADOPTED"
                // 서버(aa00c8c): 강사·무용수 답변만 · 질문자 본인 인증 뒤에만 50P.
                val status = when { !a.teacher -> "answerer_role"; !config.askerVerified -> "asker_unverified"; else -> "ok" }
                200 to JSONObject().put("adopted", true).put("reward", JSONObject().put("status", status).put("amount", if (status == "ok") 50 else 0)).toString()
            }
            method == "POST" && path == "/dance-qna/report" -> 200 to """{"reported":true,"hidden":false}"""
            else -> NOT_FOUND
        }
    }

    private fun list(query: String): Pair<Int, String> {
        when (config.qna) {
            "off" -> return QNA_OFF
            "error" -> if (qnaFails < config.qnaFail) { qnaFails++; return 500 to """{"statusCode":500,"message":"서버 점검 중"}""" }
        }
        val filter = Regex("filter=(\\w+)").find(query)?.groupValues?.get(1) ?: "all"
        val items = JSONArray()
        if (config.qna != "empty") questions.filter {
            when (filter) { "open" -> it.status == "OPEN"; "adopted" -> it.status == "ADOPTED"; "mine" -> it.mine; else -> true }
        }.forEach { q ->
            items.put(
                JSONObject().put("id", q.id).put("title", q.title).put("preview", q.body.replace(Regex("\\s+"), " ").take(80)).put("genre", q.genre ?: JSONObject.NULL)
                    .put("bounty", 0).put("answerCount", q.answers.size).put("status", q.status).put("createdAt", ago(q.hoursAgo)).put("mine", q.mine)
                    .put("author", author(if (q.mine) 1 else 40, q.name, false)),
            )
        }
        return 200 to JSONObject().put("enabled", true).put("items", items).put("nextCursor", JSONObject.NULL).toString()
    }

    private fun detail(id: Int): Pair<Int, String> {
        val q = questions.firstOrNull { it.id == id } ?: return 404 to """{"statusCode":404,"message":"질문이 없습니다."}"""
        val answers = JSONArray()
        q.answers.forEach { a ->
            answers.put(JSONObject().put("id", a.id).put("body", a.body).put("createdAt", ago(1)).put("adopted", a.adopted).put("hidden", false).put("mine", a.mine).put("earnable", a.teacher)
                .put("author", author(a.authorId, a.name, a.teacher).put("isDancer", false)))
        }
        val qo = JSONObject().put("id", q.id).put("title", q.title).put("body", q.body).put("genre", q.genre ?: JSONObject.NULL).put("bounty", 0).put("status", q.status)
            .put("answerCount", q.answers.size).put("createdAt", ago(q.hoursAgo)).put("closesAt", JSONObject.NULL).put("mine", q.mine).put("author", author(if (q.mine) 1 else 40, q.name, false))
        return 200 to JSONObject().put("question", qo).put("answers", answers)
            .put("canAdopt", q.mine && q.status == "OPEN" && q.answers.any { !it.mine })
            .put("myAnswerId", q.answers.firstOrNull { it.mine }?.id ?: JSONObject.NULL).put("rewardAmount", 50)
            .put("askerVerified", if (q.mine) config.askerVerified else JSONObject.NULL).toString()
    }
}
