package com.muyeon.app.ui.earnloop.debug

import org.json.JSONArray
import org.json.JSONObject

/** ★ 2026-12-25 디버그 전용 비트 키우기 — 서버(beet-growth · beet-snack) 규칙과 응답 모양 그대로. */
object GrowStub {
    /** 시작할 때의 사정. [form] null 이면 성장 스위치가 꺼진 것. */
    data class Setup(
        val form: String? = null, val waters: Int = 0, val owner: String? = "봄이", val name: String? = null,
        /** 배운 감정 수(마스터). */
        val feels: Int = 0,
        /** "jelly=3,cake=2" · 빈 글 = 0개 · null = 간식 표 없음. */
        val snacks: String? = "jelly=3",
        val cells: Int = 5, val watered: Boolean = false, val fed: Boolean = false,
        /** week_cap | month_cap — 하트가 다 찼을 때 못 바꾸는 이유. */
        val block: String? = null,
        /** 다음 요청이 500 인 횟수(자라기 · 이름 · 감정 · 도감 · 스토어). */
        val fail: Int = 0,
        /** 꿀 푸딩의 시작 상태. */
        val store: String = "open",
        /** 간식 사기: ok | changed | closed | lost(사졌는데 답이 끊김, 한 번) | none(묶음 없음). */
        val buy: String = "ok",
        /** 다음 간식 주기는 되고 답만 끊긴다(한 번). */
        val lost: Boolean = false,
        /** 간식 친구 초대: ok | empty | off | error(한 번). */
        val invite: String = "ok",
    )
    val PATHS = listOf("evolve", "name", "learn", "dex", "store").map { "/benefits/beet/$it" }.toSet() + "/benefits/beet/snacks/buy" + "/snack-invites/me"

    private data class F(val code: String, val stage: Int, val path: String?, val name: String, val need: Int)
    private data class P(val id: Int, val snack: String, val count: Int, val price: Long)
    private class E(val code: String, val name: String, val need: Int, val hint: String, val line: String)
    private val lines = listOf(Triple("PEACH", "피치", "동그란 물방울 모양이에요"), Triple("SKY", "스카이", "한쪽이 볼록한 구름 같아요"), Triple("LAVENDER", "라벤더", "네 갈래 꽃잎을 닮았어요"), Triple("MINT", "민트레몬", "살짝 눌린 하트 모양이에요"))
    private val forms = listOf(F("EGG", 1, null, "알 비트", 4), F("DROP", 2, null, "방울 비트", 10)) + lines.flatMap { (p, n, _) ->
        listOf(F("${p}_BEAT", 3, p, "$n 비트", 20), F("${p}_MATE", 4, p, "$n 메이트", 30), F("${p}_MASTER", 5, p, "$n 마스터", 0))
    }
    private val feelings = listOf(
        E("JOY", "기쁨", 10, "간식을 줄 때 나와요", "{owner}님이 간식을 주시면 기분이 좋아요 🤍"), E("GLAD", "반가움", 10, "하루 만에 다시 만났을 때 나와요", "다시 와 주셔서 반가워요! 기다렸어요🤍"),
        E("SHY", "수줍음", 10, "쓰다듬을 때 나와요", "쓰다듬어 주시면 조금 부끄러워요..🤍"), E("PROUD", "뿌듯함", 10, "하트를 포인트로 바꿨을 때 나와요", "함께 모은 하트라서 더 뿌듯해요🤍"),
        E("FLUTTER", "설렘", 10, "하트가 한 칸 남았을 때 나와요", "하트가 거의 다 찼어요! 괜히 설레네요🤍"), E("SLEEPY", "졸림", 10, "밤 10시~아침 6시에 나와요", "밤이 늦었네요, 저도 슬슬 졸려요💤"),
        E("EXCITED", "신남", 10, "출석을 7일 이어 갔을 때 나와요", "매일 와 주시니까 자꾸 힘이 나요!🤍"), E("LOVE", "사랑", 10, "감정을 모두 배운 뒤 가끔 나와요", "{owner}님이랑 오래오래 함께하고 싶어요🤍"),
    )
    private val snackNames = linkedMapOf("jelly" to "물방울 젤리", "star" to "별사탕", "lemon" to "레몬 사탕", "cloud" to "구름 솜사탕", "pudding" to "꿀 푸딩", "rainbow" to "무지개 사탕", "cake" to "하트 케이크")
    private val STEP = listOf("알", "방울", "비트", "메이트", "마스터")

    private var setup = Setup()
    private var now: F? = null
    private var waters = 0
    private var fails = 0
    private var name: String? = null
    private var feels = 0
    private var bag: LinkedHashMap<String, Int>? = null
    private var pudding = "open"
    private var packs = listOf<P>()
    private val orders = mutableSetOf<String>()
    private var lost = false
    private var inviteFails = 0
    val on get() = now != null
    val block get() = setup.block

    fun reset(s: Setup) {
        setup = s; now = forms.firstOrNull { it.code == s.form }; waters = s.waters; fails = s.fail; name = s.name; feels = s.feels; pudding = s.store; orders.clear(); lost = s.lost || s.buy == "lost"
        packs = if (s.buy == "none") emptyList() else listOf(P(1, "star", 1, 100), P(2, "star", 5, 450), P(3, "star", 10, 800)); inviteFails = if (s.invite == "error") 1 else 0
        bag = s.snacks?.let { text -> LinkedHashMap(text.split(",").filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=").toInt() }) }
    }

    /** 다음 요청 [n] 번을 500 으로. */
    fun failNext(n: Int) { fails = n }

    private fun powerOf(code: String) = if (code == "cake") 7 else 1
    /** 간식 하나 주기 — 서버처럼 같은 번호는 already, 없는 간식은 no_snack. 돌려주는 값 = 상태와 차는 하트. 간식 표가 없으면 null(예전 규칙). */
    fun give(code: String?, order: String?): Pair<String, Int>? {
        val b = bag ?: return null; if (code.isNullOrBlank()) return null
        val n = b[code] ?: 0; if (n <= 0) return "no_snack" to 0
        if (order != null && !orders.add(order)) return "already" to 0
        if (n == 1) b.remove(code) else b[code] = n - 1
        waters += powerOf(code)
        return "ok" to powerOf(code)
    }
    /** 된 일의 답을 한 번 잃어버린다. */
    fun drop(): Boolean = lost.also { lost = false }
    /** 캡처를 올렸다 — 하나 먼저. */
    fun proof(mission: String) { if (mission == "sns_kakao" && pudding != "waiting" && pudding != "done") { if (pudding == "open") bag?.let { it["pudding"] = (it["pudding"] ?: 0) + 1 }; pudding = "waiting" } }

    private fun need(): Int = now?.let { if (it.stage < 5) it.need else feelings.getOrNull(feels)?.need ?: 0 } ?: 0
    private fun ready() = need() in 1..waters
    private fun next(f: F) = forms.filter { it.stage == f.stage + 1 && (f.path == null || it.path == f.path) }
    private fun json(f: F) = JSONObject().put("code", f.code).put("stage", f.stage).put("path", f.path ?: JSONObject.NULL).put("name", name?.takeIf { f.stage >= 3 } ?: f.name)
    private fun json(e: E) = JSONObject().put("code", e.code).put("name", e.name).put("hint", e.hint)
    private fun stock() = bag?.let { b -> JSONObject().put("total", b.values.sum()).put("items", JSONArray(snackNames.filterKeys { (b[it] ?: 0) > 0 }.map { (c, n) -> JSONObject().put("code", c).put("name", n).put("count", b[c]).put("power", powerOf(c)) })) }

    fun view(): JSONObject? {
        val f = now ?: return null
        val grow = f.stage < 5 && ready(); val choices = JSONArray()
        if (grow) next(f).forEach { n ->
            val line = lines.firstOrNull { it.first == n.path }
            choices.put(JSONObject().put("to", n.code).put("name", line?.second ?: n.name).put("description", line?.third ?: JSONObject.NULL).put("form", json(n)))
        }
        val emotions = if (f.stage < 5) JSONObject.NULL else JSONObject().put("have", feels).put("total", feelings.size).put("learned", JSONArray(feelings.take(feels).map(::json))).put("canLearn", ready())
        return JSONObject().put("form", json(f)).put("petName", name ?: JSONObject.NULL).put("waters", minOf(waters, need())).put("waterNeed", need()).put("canEvolve", grow).put("choices", choices).put("emotions", emotions)
            .put("owner", setup.owner ?: JSONObject.NULL).put("dex", JSONObject().put("have", f.stage).put("total", 5)).put("snacks", stock() ?: JSONObject.NULL)
    }

    fun route(path: String, sent: String): Pair<Int, String>? {
        val f = now ?: return null
        if (path == "/snack-invites/me") return invites()
        if (fails > 0) { fails--; return 500 to """{"statusCode":500,"message":"잠시 뒤 다시 시도해 주세요."}""" }
        val body = JSONObject(sent.ifBlank { "{}" })
        if (path.endsWith("/snacks/buy")) return buy(body)
        return 200 to when (path.substringAfterLast('/')) { "dex" -> dex(f); "store" -> store(); "name" -> rename(f, body.optString("name")); "learn" -> learn(body.optInt("have", -1)); else -> evolve(f, body.optString("to")) }.toString()
    }

    private fun status(s: String) = JSONObject().put("status", s)

    private fun evolve(f: F, to: String): JSONObject {
        val n = next(f).firstOrNull { it.code == to } ?: return status("bad_choice")
        if (!ready()) return status("not_ready")
        val from = json(f); waters -= f.need; now = n
        return status("ok").put("from", from).put("to", json(n))
    }

    private fun rename(f: F, raw: String): JSONObject {
        if (f.stage < 3) return status("not_ready")
        if (raw.contains("나쁜말")) return status("bad_word")
        if (raw.length > 12) return status("too_long")
        name = raw.trim().ifBlank { null }
        return status("ok").put("petName", name ?: JSONObject.NULL).put("form", json(f))
    }

    private fun learn(have: Int): JSONObject {
        val e = feelings.getOrNull(feels) ?: return status("all_done")
        if (!ready() || have != feels) return status("not_ready")
        waters -= e.need; feels++
        return status("ok").put("emotion", json(e).put("line", e.line.replace("{owner}", setup.owner ?: "회원")))
    }

    private fun dex(f: F): JSONObject {
        val items = STEP.mapIndexed { i, label ->
            val met = forms.firstOrNull { it.stage == i + 1 && i < f.stage && (it.path == null || it.path == f.path) }
            JSONObject().put("stage", i + 1).put("code", met?.code ?: JSONObject.NULL).put("path", met?.path ?: JSONObject.NULL)
                .put("name", met?.let { m -> name?.takeIf { m.stage >= 3 }?.let { "$it $label" } ?: m.name } ?: JSONObject.NULL).put("metAt", if (met == null) JSONObject.NULL else "2026-12-25T00:00:00.000Z")
        }
        return JSONObject().put("items", JSONArray(items)).put("have", f.stage).put("total", 5)
    }

    private fun store() = JSONObject().put("snacks", stock() ?: JSONObject().put("total", 0).put("items", JSONArray())).put(
        "goods",
        JSONArray(
            listOf(
                good("pudding", 5, "무용연 카카오 채널 추가", "카카오톡", "추가하기", "한 번", "PROOF", "sns_kakao", pudding),
                good("cake", 1, "간식 친구 초대", null, "초대하기", "친구 2명마다", "FRIENDS", null, "open"),
            ),
        ),
    ).put("packs", JSONArray(packs.map { JSONObject().put("id", it.id).put("snack", it.snack).put("name", snackNames[it.snack]).put("count", it.count).put("price", it.price) }))
    private fun good(code: String, amount: Int, event: String, app: String?, action: String, often: String, how: String, mission: String?, state: String) =
        JSONObject().put("code", code).put("name", snackNames[code]).put("amount", amount).put("power", powerOf(code)).put("event", event).put("appName", app ?: JSONObject.NULL).put("action", action).put("often", often).put("how", how).put("missionCode", mission ?: JSONObject.NULL).put("state", state)

    private fun buy(body: JSONObject): Pair<Int, String> {
        val p = packs.firstOrNull { it.id == body.optInt("packId") } ?: return 200 to status("closed").toString()
        if (setup.buy == "closed") { packs = emptyList(); return 200 to status("closed").toString() }
        if (setup.buy == "changed" && p.price == body.optLong("price") && p.price % 100 != 1L) { packs = packs.map { it.copy(price = it.price + 1) }; return 200 to status("changed").toString() }
        if (p.price != body.optLong("price")) return 200 to status("changed").toString()
        val order = body.optString("order")
        if (order !in orders) {
            val mine = com.muyeon.app.ui.benefits.debug.PointsStub.currentBalance()
            if (mine < p.price) return 402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", "BEET_SNACK").put("required", p.price).put("balance", mine).put("shortfall", p.price - mine).put("message", "포인트가 모자라요.").toString()
            orders += order
            com.muyeon.app.ui.benefits.debug.PointsStub.addBalance(-p.price)
            bag?.let { it[p.snack] = (it[p.snack] ?: 0) + p.count }
        }
        if (drop()) return -1 to ""
        return 200 to status("ok").put("count", p.count).put("snacks", stock()).put("balance", com.muyeon.app.ui.benefits.debug.PointsStub.currentBalance()).toString()
    }

    private fun invites(): Pair<Int, String> {
        if (inviteFails > 0) { inviteFails--; return 500 to """{"statusCode":500,"message":"잠시 뒤 다시 시도해 주세요."}""" }
        val friends = if (setup.invite == "ok") listOf(Triple("새봄", "2026-12-24T03:00:00.000Z", "waiting"), Triple("무용좋아", "2026-12-22T03:00:00.000Z", "done"), Triple("김*늘", "2026-12-20T16:00:00.000Z", "done"), Triple("몽이", "2026-12-19T03:00:00.000Z", "excluded"), Triple("라온", "2026-12-18T03:00:00.000Z", "done")) else emptyList()
        val n = friends.count { it.third == "done" }
        return 200 to JSONObject().put("active", setup.invite != "off").put("code", "AB3DEF").put("link", "https://muyeon.co.kr/snack/AB3DEF").put("snack", JSONObject().put("code", "cake").put("name", "하트 케이크").put("power", 7))
            .put("every", 2).put("count", n).put("cakes", n / 2).put("towardNext", n % 2).put("monthCount", n).put("monthMax", 10)
            .put("friends", JSONArray(friends.map { (a, at, st) -> JSONObject().put("name", a).put("joinedAt", at).put("state", st) })).toString()
    }
}
