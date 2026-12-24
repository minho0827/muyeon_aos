package com.muyeon.app.ui.lessonstyle

import org.json.JSONObject

/**
 * ★ 2026-12-20 강사 "내 레슨 스타일" — 최대 3개.
 * ★ 2026-12-24 목록은 서버(GET /lesson-styles, 공통 + 전공별 200개)가 준다 → [LessonStyleCatalog]. 앱은 코드를 거르지 않는다.
 *  맞춤 매칭·추천 순서에는 쓰지 않는다(사용자 결정 12-20).
 *
 *  서버 이름: 프로필 `lessonStyles` · `lessonStyleLabels`, 받은 견적 `teacherLessonStyles` · `teacherLessonStyleLabels`.
 */
object LessonStyles {
    const val MAX = 3

    /** 서버 값 정리 — 빈 값·겹침을 빼고 최대 3개. */
    fun normalize(raw: List<String>?): List<String> =
        raw.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX)

    /** 칩 누름 — 고른 칩이면 빼고, 아니면 3개 미만일 때만 더한다(3개면 그대로). */
    fun toggle(selected: List<String>, code: String): List<String> = when {
        code in selected -> selected - code
        selected.size >= MAX -> selected
        else -> selected + code
    }

    /** 3개를 다 골랐으면 고르지 않은 칩은 누를 수 없다. */
    fun isLocked(selected: List<String>, code: String): Boolean = code !in selected && selected.size >= MAX

    /** 프로필 PATCH 가 필요한가 — 처음 읽은 값과 지금 고른 값이 다를 때만(순서 포함, 보이는 순서라). */
    fun needsProfilePatch(initial: List<String>, current: List<String>): Boolean = normalize(initial) != normalize(current)

    /** JSON 배열 키 읽기 — 없거나 배열이 아니면 빈 목록. */
    fun parse(o: JSONObject?, key: String): List<String> {
        val arr = o?.optJSONArray(key) ?: return emptyList()
        return normalize((0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } })
    }
}
