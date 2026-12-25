package com.muyeon.app.ui.bit

import com.muyeon.app.ui.quote.QuoteAnswer
import com.muyeon.app.ui.quote.QuoteAnswerType
import com.muyeon.app.ui.quote.QuoteQuestion

/** 고른 문의 칩 — 칩 목록이 바뀌어도 글이 남게 문장을 같이 든다. */
data class InquiryPick(val id: String, val text: String)

/** 문의 답의 칩 상태(임시 저장에도 같이 남는다). 서버로 보내는 답 모양에는 들어가지 않는다. */
data class InquiryChoice(val chips: List<InquiryPick> = emptyList(), val free: String = "")

/**
 * ★ 2026-12-25 '수업 관련 문의사항' — 고르기 전에 바로 보이는 칩(1안). 웹 inquiryRules.js 와 같은 규칙(순수 함수).
 *   저장 모양은 그대로다: 무엇이든 있으면 inquiry=now + inquiryText, 없으면 inquiry=later.
 */
object InquiryRules {
    const val QID = "inquiry"
    const val TEXT_QID = "inquiryText"
    const val LATER = "later"
    const val NOW = "now"
    const val MAX_LEN = 500

    /** '나중에 / 지금' 두 선택지와 글 질문이 그대로 있을 때만 — 관리자가 바꾼 설문이면 지금 화면. */
    fun canUse(questions: List<QuoteQuestion>): Boolean {
        val q = questions.firstOrNull { it.id == QID } ?: return false
        val ids = q.options.map { it.id }
        return q.type == QuoteAnswerType.SINGLE && LATER in ids && NOW in ids && questions.any { it.id == TEXT_QID }
    }

    private fun chipText(chips: List<InquiryPick>) = chips.joinToString(" ") { it.text }

    fun compose(c: InquiryChoice): String = listOf(chipText(c.chips), c.free.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    /** 직접 쓰는 칸에 남은 글자 수. */
    fun freeRoom(chips: List<InquiryPick>): Int =
        (MAX_LEN - if (chips.isEmpty()) 0 else chipText(chips).length + 1).coerceAtLeast(0)

    /** 칩 · 직접 쓴 글 → 두 질문의 답. */
    fun answers(c: InquiryChoice): Map<String, QuoteAnswer> {
        val text = compose(c).take(MAX_LEN)
        return mapOf(
            QID to QuoteAnswer(QID, selectedOptionIds = listOf(if (text.isEmpty()) LATER else NOW), inquiry = c),
            TEXT_QID to QuoteAnswer(TEXT_QID, text = text),
        )
    }

    /** 이 칩을 더하면 500자를 넘는가(고른 칩은 언제나 뺄 수 있다). */
    fun overflows(c: InquiryChoice, hint: BitHint): Boolean =
        c.chips.none { it.id == hint.id } && compose(c.copy(chips = c.chips + InquiryPick(hint.id, hint.text))).length > MAX_LEN

    fun toggle(c: InquiryChoice, hint: BitHint): InquiryChoice = when {
        c.chips.any { it.id == hint.id } -> c.copy(chips = c.chips.filter { it.id != hint.id })
        overflows(c, hint) -> c
        else -> c.copy(chips = c.chips + InquiryPick(hint.id, hint.text))
    }

    /** 보이는 칩 — 고른 것 먼저 + 서버가 정한 순서로 다음 묶음(끝까지 가면 처음부터). */
    fun page(pool: InquiryPool, chips: List<InquiryPick>, page: Int): List<BitHint> {
        val on = chips.map { it.id }.toSet()
        val byId = pool.hints.associateBy { it.id }
        val rest = pool.hints.filter { it.id !in on }
        val n = (pool.pageSize - chips.size).coerceIn(0, rest.size)
        val from = if (rest.isEmpty()) 0 else (page * n) % rest.size
        return chips.map { BitHint(it.id, byId[it.id]?.label ?: it.text, it.text) } + (rest.drop(from) + rest.take(from)).take(n)
    }
}
