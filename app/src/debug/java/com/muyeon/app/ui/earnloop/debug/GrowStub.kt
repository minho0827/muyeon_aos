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
    )
    val PATHS = listOf("evolve", "name", "learn", "dex", "store").map { "/benefits/beet/$it" }.toSet()

    private data class F(val code: String, val stage: Int, val path: String?, val name: String, val need: Int)
    private class E(val code: String, val name: String, val need: Int, val hint: String, val line: String)
    private val lines = listOf(Triple("PEACH", "피치", "동그란 물방울 모양이에요"), Triple("SKY", "스카이", "한쪽이 볼록한 구름 같아요"), Triple("LAVENDER", "라벤더", "네 갈래 꽃잎을 닮았어요"), Triple("MINT", "민트레몬", "살짝 눌린 하트 모양이에요"))
    private val forms = listOf(F("EGG", 1, null, "알 비트", 3), F("DROP", 2, null, "방울 비트", 5)) + lines.flatMap { (p, n, _) ->
        listOf(F("${p}_BEAT", 3, p, "$n 비트", 7), F("${p}_MATE", 4, p, "$n 메이트", 7), F("${p}_MASTER", 5, p, "$n 마스터", 0))
    }
    private val feelings = listOf(
        E("JOY", "기쁨", 3, "물이나 간식을 줄 때 나와요", "{owner}님이 물을 주시면 기분이 좋아요 🤍"), E("GLAD", "반가움", 3, "하루 만에 다시 만났을 때 나와요", "다시 와 주셔서 반가워요! 기다렸어요🤍"),
        E("SHY", "수줍음", 4, "쓰다듬을 때 나와요", "쓰다듬어 주시면 조금 부끄러워요..🤍"), E("PROUD", "뿌듯함", 5, "하트를 포인트로 바꿨을 때 나와요", "함께 모은 하트라서 더 뿌듯해요🤍"),
        E("FLUTTER", "설렘", 6, "하트가 한 칸 남았을 때 나와요", "하트가 거의 다 찼어요! 괜히 설레네요🤍"), E("SLEEPY", "졸림", 7, "밤 10시~아침 6시에 나와요", "밤이 늦었네요, 저도 슬슬 졸려요💤"),
        E("EXCITED", "신남", 8, "출석을 7일 이어 갔을 때 나와요", "매일 와 주시니까 자꾸 힘이 나요!🤍"), E("LOVE", "사랑", 10, "감정을 모두 배운 뒤 가끔 나와요", "{owner}님이랑 오래오래 함께하고 싶어요🤍"),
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
    val on get() = now != null
    val block get() = setup.block

    fun reset(s: Setup) {
        setup = s; now = forms.firstOrNull { it.code == s.form }; waters = s.waters; fails = s.fail; name = s.name; feels = s.feels; pudding = s.store
        bag = s.snacks?.let { text -> LinkedHashMap(text.split(",").filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=").toInt() }) }
    }

    /** 다음 요청 [n] 번을 500 으로. */
    fun failNext(n: Int) { fails = n }

    fun water() { if (need() > 0) waters++ }
    /** 간식 하나 쓰기 — 표가 없거나 고르지 않았으면 null(예전 규칙), 없는 간식이면 false. */
    fun use(code: String?): Boolean? {
        val b = bag ?: return null; if (code.isNullOrBlank()) return null
        val n = b[code] ?: 0; if (n <= 0) return false
        if (n == 1) b.remove(code) else b[code] = n - 1
        return true
    }
    /** 캡처를 올렸다 — 하나 먼저. */
    fun proof(mission: String) { if (mission == "sns_kakao" && pudding != "waiting" && pudding != "done") { if (pudding == "open") bag?.let { it["pudding"] = (it["pudding"] ?: 0) + 1 }; pudding = "waiting" } }

    private fun need(): Int = now?.let { if (it.stage < 5) it.need else feelings.getOrNull(feels)?.need ?: 0 } ?: 0
    private fun ready() = need() in 1..waters
    private fun next(f: F) = forms.filter { it.stage == f.stage + 1 && (f.path == null || it.path == f.path) }
    private fun json(f: F) = JSONObject().put("code", f.code).put("stage", f.stage).put("path", f.path ?: JSONObject.NULL).put("name", name?.takeIf { f.stage >= 3 } ?: f.name)
    private fun json(e: E) = JSONObject().put("code", e.code).put("name", e.name).put("hint", e.hint)
    private fun stock() = bag?.let { b -> JSONObject().put("total", b.values.sum()).put("items", JSONArray(snackNames.filterKeys { (b[it] ?: 0) > 0 }.map { (c, n) -> JSONObject().put("code", c).put("name", n).put("count", b[c]) })) }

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
        if (fails > 0) { fails--; return 500 to """{"statusCode":500,"message":"잠시 뒤 다시 시도해 주세요."}""" }
        val body = JSONObject(sent.ifBlank { "{}" })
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
                good("cake", 10, "친구 초대", null, "초대하기", "친구 1명마다", "EACH", "invite", "open"),
            ),
        ),
    )
    private fun good(code: String, amount: Int, event: String, app: String?, action: String, often: String, how: String, mission: String, state: String) =
        JSONObject().put("code", code).put("name", snackNames[code]).put("amount", amount).put("event", event).put("appName", app ?: JSONObject.NULL).put("action", action).put("often", often).put("how", how).put("missionCode", mission).put("state", state)
}
