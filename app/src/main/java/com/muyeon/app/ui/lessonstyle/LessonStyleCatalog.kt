package com.muyeon.app.ui.lessonstyle

import org.json.JSONArray
import org.json.JSONObject

data class LessonStyle(val code: String, val label: String)

/** [genre] = 전공 묶음이면 전공 이름(프로필 전문 분야와 같은 글자), 공통이면 null. */
data class LessonStyleGroup(val key: String, val title: String, val genre: String?, val styles: List<LessonStyle>)

/** ★ 2026-12-24 레슨 스타일 목록 — 서버가 준 묶음. [ready] = 서버 목록을 받음(아니면 앱에 있는 기본 7개). */
data class LessonStyleCatalog(val groups: List<LessonStyleGroup>, val ready: Boolean) {
    private val labels: Map<String, String> by lazy {
        FALLBACK_LABELS + groups.flatMap { it.styles }.associate { it.code to it.label }
    }

    fun label(code: String): String? = labels[code]
    fun labels(codes: List<String>): List<String> = codes.mapNotNull(::label)

    /** 이 강사에게 보일 묶음 — 고른 전공 + 공통. 전공을 아직 안 골랐으면 공통만. */
    fun groupsFor(genres: List<String>): List<LessonStyleGroup> = groups.filter { it.genre == null || it.genre in genres }

    /** 새로고침 차례 — 전공 4개 · 공통 4개씩 번갈아. 공통은 네 묶음에서 하나씩 돌아가며 뽑는다. */
    fun pool(genres: List<String>): List<String> {
        val (own, common) = groupsFor(genres).partition { it.genre != null }
        val a = roundRobin(own).chunked(HALF)
        val b = roundRobin(common).chunked(HALF)
        return (0 until maxOf(a.size, b.size)).flatMap { a.getOrNull(it).orEmpty() + b.getOrNull(it).orEmpty() }
    }

    private fun roundRobin(gs: List<LessonStyleGroup>): List<String> =
        (0 until (gs.maxOfOrNull { it.styles.size } ?: 0)).flatMap { i -> gs.mapNotNull { it.styles.getOrNull(i)?.code } }

    companion object {
        private const val HALF = 4

        /** 예전부터 있던 코드 — 목록을 못 받아도 고르고 읽을 수 있다. CLEAN 은 새로 고를 수 없고 읽기만. */
        private val BASIC = listOf(
            LessonStyle("KIND", "친절한 설명"), LessonStyle("IMPROVE", "실력 향상 집중"), LessonStyle("BASIC", "기초부터 꼼꼼하게"),
            LessonStyle("COMFY", "편안한 분위기"), LessonStyle("PUNCTUAL", "시간 약속 철저"), LessonStyle("CUSTOM", "눈높이 맞춤 지도"),
            LessonStyle("PASSION", "열정적인 수업"),
        )
        private val FALLBACK_LABELS = BASIC.associate { it.code to it.label } + ("CLEAN" to "공간이 깔끔해요")
        val FALLBACK = LessonStyleCatalog(listOf(LessonStyleGroup("COMMON", "공통", null, BASIC)), ready = false)

        /** 서버 응답 → 목록. 쓸 수 있는 묶음이 없으면 null(지금 목록 유지). */
        fun parse(json: String): LessonStyleCatalog? = runCatching {
            JSONObject(json).optJSONArray("groups").objects().map { g ->
                LessonStyleGroup(
                    g.getString("key"), g.getString("title"), g.optString("genre").takeIf { !g.isNull("genre") && it.isNotEmpty() },
                    g.optJSONArray("styles").objects().map { LessonStyle(it.getString("code"), it.getString("label")) },
                )
            }.filter { it.styles.isNotEmpty() }
        }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { LessonStyleCatalog(it, ready = true) }

        private fun JSONArray?.objects(): List<JSONObject> = this?.let { a -> (0 until a.length()).map(a::getJSONObject) }.orEmpty()
    }
}

/** 화면에 보이는 한 장(8개) — 고른 것은 맨 앞에 두고 나머지를 차례대로 채운다. [next] = 다음에 꺼낼 자리. */
data class LessonStylePage(val shown: List<String>, val next: Int) {
    /** 새로고침 — 끝까지 가면 처음부터 다시. */
    fun refresh(pool: List<String>, selected: List<String>): LessonStylePage {
        val out = selected.toMutableList()
        var at = next
        var seen = 0
        while (out.size < SIZE && seen < pool.size) {
            val code = pool[at % pool.size]
            at++; seen++
            if (code !in out) out += code
        }
        return LessonStylePage(out, if (pool.isEmpty()) 0 else at % pool.size)
    }

    /** 전체 보기에서 고르고 돌아왔을 때 — 고른 것을 앞으로, 나머지는 보이던 그대로. */
    fun keep(selected: List<String>): LessonStylePage = copy(shown = (selected + shown.filterNot { it in selected }).take(SIZE))

    companion object {
        const val SIZE = 8
        fun first(pool: List<String>, selected: List<String>) = LessonStylePage(emptyList(), 0).refresh(pool, selected)
    }
}
