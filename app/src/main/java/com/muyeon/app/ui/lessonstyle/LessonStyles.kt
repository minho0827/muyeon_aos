package com.muyeon.app.ui.lessonstyle

import com.muyeon.app.ui.review.ReviewOptions
import org.json.JSONObject

/**
 * ★ 2026-12-20 강사 "내 레슨 스타일" — 리뷰 칩 8개(ReviewOptions.tags)와 같은 코드·글자에서 최대 3개.
 *  고른 스타일은 프로필(공개 강사 상세)과 보내는 견적(회원이 받은 견적 카드)에 함께 보인다.
 *  맞춤 매칭·추천 순서에는 쓰지 않는다(사용자 결정 12-20).
 *
 *  서버 이름: 프로필 저장 body · 프로필 응답 `lessonStyles`, 받은 견적 `teacherLessonStyles`, 강사가 여는 GET /quotes/:id `myLessonStyles`.
 */
object LessonStyles {
    const val MAX = 3

    /** 고를 수 있는 코드 순서 = 리뷰 칩 순서. */
    val codes: List<String> get() = ReviewOptions.tags.map { it.first }

    /**
     * ★ 2026-12-20 칩 글자 앞 이모지(사용자 요청 · 시스템 아이콘 금지 규칙의 예외) — 세 플랫폼 같은 짝.
     *  레슨 스타일 칩에만 붙인다(리뷰 화면 칩은 그대로).
     */
    val emojis: Map<String, String> = mapOf(
        "KIND" to "😊", "IMPROVE" to "📈", "BASIC" to "📝", "COMFY" to "☺️",
        "PUNCTUAL" to "⏰", "CUSTOM" to "☑️", "PASSION" to "🔥", "CLEAN" to "✨",
    )

    /** 칩 글자 = 이모지 + 공백 + 리뷰 칩 글자. */
    fun label(code: String): String {
        val text = ReviewOptions.tagLabel(code)
        return emojis[code]?.let { "$it $text" } ?: text
    }

    /** 서버 값 정리 — 모르는 코드·겹침을 빼고 최대 3개. */
    fun normalize(raw: List<String>?): List<String> =
        raw.orEmpty().map { it.trim() }.filter { it in codes }.distinct().take(MAX)

    /** 칩 누름 — 고른 칩이면 빼고, 아니면 3개 미만일 때만 더한다(3개면 그대로). */
    fun toggle(selected: List<String>, code: String): List<String> = when {
        code in selected -> selected - code
        code !in codes || selected.size >= MAX -> selected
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
