package com.muyeon.app.ui.bit

/**
 * ★ 2026-12-15 위저드 추가 작성 칸(detail) 규칙 — 힌트 칩 토글 · 비트 버튼 노출 · refineId 유지/버림. 화면 없이 시험한다.
 */
object BitDetailRules {
    /** 대상 질문 id(위치가 아니라 id 로 찾는다). */
    const val DETAIL_QID = "detail"
    /** 정리 글·입력 한도(웹 입력 한도와 같게). */
    const val MAX_LEN = 500

    /** 힌트 칩·비트 대상 — detail 질문 + GENERAL(세트를 못 받은 폴백은 GENERAL 설문). ACADEMY 는 없음. */
    fun isTarget(questionId: String?, requesterType: String?): Boolean =
        questionId == DETAIL_QID && (requesterType ?: "GENERAL") == "GENERAL"

    /** 비트 버튼 — 글 있음 + 로그인 + 서버 home.enabled. 하나라도 아니면 버튼 자체가 없다. */
    fun showBitButton(text: String?, loggedIn: Boolean, enabled: Boolean): Boolean =
        !text.isNullOrBlank() && loggedIn && enabled

    /** 칸 끝에 붙임(앞 공백 한 칸 정리). 붙여서 한도를 넘으면 null(붙이지 않음 = 선택도 안 됨). */
    fun appendHint(text: String?, hint: BitHint, max: Int = MAX_LEN): String? {
        val cur = text.orEmpty()
        val h = hint.text
        if (h.isEmpty()) return null
        val base = cur.trimEnd(' ')
        val next = when {
            base.isEmpty() -> h
            base.endsWith('\n') -> base + h
            else -> "$base $h"
        }
        return if (next.length > max) null else next
    }

    /** 그 문장 첫 번째 것을 지움(앞뒤 공백 한 칸으로 정리). 없으면 그대로. */
    fun removeHint(text: String?, hint: BitHint): String {
        val cur = text.orEmpty()
        val h = hint.text
        val idx = if (h.isEmpty()) -1 else cur.indexOf(h)
        if (idx < 0) return cur
        val before = cur.substring(0, idx).trimEnd(' ')
        val after = cur.substring(idx + h.length).trimStart(' ')
        val join = if (before.isEmpty() || after.isEmpty() || before.endsWith('\n') || after.startsWith('\n')) "" else " "
        return before + join + after
    }

    /** 칸 입력 한도 — 넘는 부분은 받지 않는다(붙여넣기 포함). */
    fun clamp(text: String, max: Int = MAX_LEN): String = if (text.length > max) text.take(max) else text

    /**
     * 비트와 이어진 refine — 웹과 같은 규칙.
     *  - [filled]=true: [이 글로 채우기]·[이대로 저장]으로 칸을 채움 → 그 뒤 고쳐도 유지(서버가 UNCHANGED/EDITED 판단), 보낼 때 refineId.
     *    비트 버튼을 다시 누르면 새로 시작(이어 가지 않음).
     *  - [filled]=false: 나가기로 돌아옴(이어 갈 수 있음) → [baseText](그때 칸 글)와 달라지면 버림.
     */
    data class Link(val refineId: Int, val baseText: String, val filled: Boolean)

    fun afterEdit(link: Link?, newText: String): Link? = when {
        link == null -> null
        link.filled -> link
        link.baseText == newText -> link
        else -> null
    }

    /** 비트 버튼을 다시 누를 때 이어 갈 refine — 나가기로 남긴 것만. */
    fun resumeId(link: Link?): Int? = link?.takeIf { !it.filled }?.refineId
}
