package com.muyeon.app.ui.cover.debug

import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-17 디버그 전용 가짜 서버(대표 사진 기본 이미지 · 비트) — PointsStub 이 Phase3Stub 보다 먼저 여기에 묻는다. 모르는 길이면 null.
 *   서버 계약(GET /default-covers · 저장 coverDefaultId · 응답 coverDefault) 모양 그대로.
 *   이미지 주소는 기기 안 디버그 자산(file:///android_asset/beet/NN.jpg) — 운영 S3 에 올리기 전이라 서버 주소 대신.
 *   스위치 꺼짐(on=false)이면 { enabled:false } · 응답에 coverDefault 없음.
 */
object CoverStub {
    @Volatile var on: Boolean = true
    /** GET /default-covers 실패(500) 횟수. */
    @Volatile var failTimes: Int = 0
    /** 저장 요청 본문 기록(POST /jobs · /subs · /casting · /lesson-products …). */
    val saved: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    private val GENRES = linkedMapOf(
        "ballet" to ("발레" to listOf(0, 2, 3, 4, 5)),
        "korean" to ("한국무용" to (6..10).toList()),
        "modern" to ("현대무용" to (11..15).toList()),
        "street" to ("실용무용" to (16..20).toList()),
        "musical" to ("뮤지컬" to (21..25).toList()),
        "barre" to ("바레" to (26..30).toList()),
        "balletfit" to ("발레핏" to (31..35).toList()),
        "pilates" to ("필라테스" to (36..40).toList()),
        "common" to ("공통" to (41..45).toList()),
    )

    /** 이미지 id = 파일 번호 + 1000(0번도 id 가 0 이 아니게). */
    fun idOf(n: Int) = 1000 + n
    fun urlOf(n: Int) = "file:///android_asset/beet/%02d.jpg".format(n)

    fun reset(on: Boolean = true, failTimes: Int = 0) { this.on = on; this.failTimes = failTimes; saved.clear() }

    fun route(method: String, path: String, sent: String): Pair<Int, String>? = when {
        method == "GET" && path == "/default-covers" -> when {
            failTimes > 0 -> { failTimes -= 1; 500 to """{"statusCode":500,"message":"stub"}""" }
            !on -> 200 to """{"enabled":false,"version":0,"genres":[]}"""
            else -> 200 to catalog()
        }
        method in setOf("POST", "PATCH", "PUT") && SAVE.matches(path) -> {
            saved += "$method $path $sent"
            200 to """{"id":77}"""
        }
        else -> null
    }

    /** 목록 줄에 붙일 coverDefault(사진 없고 켜짐일 때만) — 분야 5장 중 id % 5. */
    fun decorate(o: JSONObject, genre: String?) {
        if (!on || o.optString("imageUrl").isNotBlank() || o.optString("image").isNotBlank()) return
        val code = com.muyeon.app.ui.cover.DefaultCovers.genreCode(genre)
        val list = GENRES[code]?.second ?: GENRES.getValue("common").second
        val n = list[o.optInt("id") % list.size]
        o.put("coverDefault", JSONObject().put("id", idOf(n)).put("url", urlOf(n)))
    }

    private val SAVE = Regex("^/(jobs|subs|casting|lesson-products)(/\\d+)?$|^/(jobs|subs)/pending$")

    private fun catalog(): String {
        val gs = JSONArray()
        GENRES.forEach { (code, v) ->
            val imgs = JSONArray()
            v.second.forEachIndexed { i, n -> imgs.put(JSONObject().put("id", idOf(n)).put("url", urlOf(n)).put("sort", i + 1)) }
            gs.put(JSONObject().put("code", code).put("name", v.first).put("images", imgs))
        }
        return JSONObject().put("enabled", true).put("version", 3).put("genres", gs).toString()
    }
}
