package com.muyeon.app.ui.style.search

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** ★ 12-05 3차 최근 본 스타일 한 칸 — 글 id · 표지 사진 주소. */
data class StyleViewed(val id: Long, val cover: String?)

/** 최근 검색어·최근 본 스타일 저장 창구 — 시험에서는 메모리 판으로 바꾼다. */
interface StyleSearchHistory {
    fun queries(): List<String>
    fun addQuery(q: String): List<String>
    fun removeQuery(q: String): List<String>
    fun clearQueries(): List<String>
    fun viewed(): List<StyleViewed>
    fun addViewed(v: StyleViewed)
    fun clearViewed(): List<StyleViewed>

    companion object {
        const val QUERY_MAX = 10
        const val VIEWED_MAX = 20

        /** 최근 것이 앞 · 같은 검색어는 하나만 · [QUERY_MAX] 개까지(앞뒤 공백 뺌). */
        fun pushQuery(list: List<String>, q: String): List<String> {
            val t = q.trim()
            if (t.isEmpty()) return list
            return (listOf(t) + list.filter { it != t }).take(QUERY_MAX)
        }

        fun pushViewed(list: List<StyleViewed>, v: StyleViewed): List<StyleViewed> =
            (listOf(v) + list.filter { it.id != v.id }).take(VIEWED_MAX)
    }
}

/**
 * ★ 12-05 3차 기기 저장(SharedPreferences) — 서버로 보내지 않는다. 로그아웃해도 기기 기록이라 남는다(KREAM 과 같다).
 */
class StyleSearchStore(context: Context) : StyleSearchHistory {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun queries(): List<String> = runCatching {
        val a = JSONArray(prefs.getString(K_QUERIES, "[]"))
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun saveQueries(list: List<String>): List<String> {
        prefs.edit().putString(K_QUERIES, JSONArray(list).toString()).apply()
        return list
    }

    override fun addQuery(q: String) = saveQueries(StyleSearchHistory.pushQuery(queries(), q))
    override fun removeQuery(q: String) = saveQueries(queries().filter { it != q })
    override fun clearQueries() = saveQueries(emptyList())

    override fun viewed(): List<StyleViewed> = runCatching {
        val a = JSONArray(prefs.getString(K_VIEWED, "[]"))
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            o.optLong("id", 0L).takeIf { it > 0 }?.let { StyleViewed(it, o.optString("cover").takeIf { c -> c.isNotBlank() }) }
        }
    }.getOrDefault(emptyList())

    private fun saveViewed(list: List<StyleViewed>): List<StyleViewed> {
        val a = JSONArray()
        list.forEach { v -> a.put(JSONObject().put("id", v.id).put("cover", v.cover ?: "")) }
        prefs.edit().putString(K_VIEWED, a.toString()).apply()
        return list
    }

    override fun addViewed(v: StyleViewed) { saveViewed(StyleSearchHistory.pushViewed(viewed(), v)) }
    override fun clearViewed() = saveViewed(emptyList())

    private companion object {
        const val PREFS = "muyeon.style.search"
        const val K_QUERIES = "recentQueries"
        const val K_VIEWED = "recentViewed"
    }
}
