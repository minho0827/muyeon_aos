package com.muyeon.app.ui.earnloop.debug

import org.json.JSONArray
import org.json.JSONObject

/** ★ 2026-12-25 디버그 전용 자라는 비트 — 서버(beet-growth.service) 규칙 그대로: 2 → 3단계에서만 길을 고르고 물이 차야 자란다. */
object GrowStub {
    val PATHS = setOf("/benefits/beet/evolve", "/benefits/beet/graduate", "/benefits/beet/dex")
    private data class F(val code: String, val stage: Int, val path: String?, val name: String, val need: Int)
    private val lines = listOf(Triple("PEACH", "피치", "동그란 물방울 모양이에요"), Triple("SKY", "스카이", "한쪽이 볼록한 구름 같아요"), Triple("LAVENDER", "라벤더", "네 갈래 꽃잎을 닮았어요"), Triple("MINT", "민트레몬", "살짝 눌린 하트 모양이에요"))
    private val forms = listOf(F("EGG", 1, null, "알 비트", 3), F("DROP", 2, null, "방울 비트", 5)) + lines.flatMap { (p, n, _) ->
        listOf(F("${p}_BEAT", 3, p, "$n 비트", 7), F("${p}_SPIRIT", 4, p, "$n 정령", 7), F("${p}_GUARDIAN", 5, p, "$n 수호신", 0))
    }
    private var now: F? = null
    private var waters = 0
    private var fails = 0
    private var generation = 1
    private val met = linkedSetOf<String>()

    fun reset(code: String?, start: Int, fail: Int) {
        now = forms.firstOrNull { it.code == code }; waters = start; fails = fail; generation = 1
        met.clear()
        now?.let { n -> forms.filter { it.stage <= n.stage && (it.path == null || it.path == n.path) }.forEach { met += it.code } }
    }
    fun water() { if ((now?.stage ?: 5) < 5) waters++ }

    private fun next(f: F) = forms.filter { it.stage == f.stage + 1 && (f.path == null || it.path == f.path) }
    private fun ready(f: F) = f.stage < 5 && waters >= f.need
    private fun json(f: F) = JSONObject().put("code", f.code).put("stage", f.stage).put("path", f.path ?: JSONObject.NULL).put("name", f.name)

    fun view(owner: String?): JSONObject? {
        val f = now ?: return null
        val choices = JSONArray()
        if (ready(f)) next(f).forEach { n ->
            val line = lines.firstOrNull { it.first == n.path }
            choices.put(JSONObject().put("to", n.code).put("name", line?.second ?: n.name).put("description", line?.third ?: JSONObject.NULL).put("form", json(n)))
        }
        return JSONObject().put("petId", "1").put("generation", generation).put("form", json(f)).put("waters", minOf(waters, f.need)).put("waterNeed", f.need)
            .put("canEvolve", ready(f)).put("canGraduate", f.stage == 5).put("choices", choices).put("owner", owner ?: JSONObject.NULL)
            .put("dex", JSONObject().put("have", met.size).put("total", forms.size))
    }

    fun route(path: String, sent: String): Pair<Int, String>? {
        val f = now ?: return null
        if (path.endsWith("dex")) return 200 to JSONObject().put("paths", JSONArray(lines.map { JSONObject().put("code", it.first).put("name", it.second) }))
            .put("items", JSONArray(forms.map { json(it).apply { if (it.code !in met) put("name", JSONObject.NULL) }.put("metAt", if (it.code in met) "2026-12-25T00:00:00.000Z" else JSONObject.NULL) })).put("have", met.size).put("total", forms.size).toString()
        if (fails > 0) { fails--; return 500 to """{"statusCode":500,"message":"잠시 뒤 다시 시도해 주세요."}""" }
        if (path.endsWith("graduate")) {
            if (f.stage < 5) return 200 to """{"status":"not_ready"}"""
            now = forms.first(); waters = 0; generation++
            return 200 to """{"status":"ok","generation":$generation}"""
        }
        val to = JSONObject(sent.ifBlank { "{}" }).optString("to")
        val n = next(f).firstOrNull { it.code == to } ?: return 200 to """{"status":"bad_choice"}"""
        if (!ready(f)) return 200 to """{"status":"not_ready"}"""
        waters -= f.need; now = n
        val first = met.add(n.code)
        return 200 to JSONObject().put("status", "ok").put("from", json(f)).put("to", json(n)).put("first", first).toString()
    }
}
