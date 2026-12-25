package com.muyeon.app.ui.quote

import org.json.JSONArray
import org.json.JSONObject

/**
 * POST /api/quotes 본문 — iOS QuoteService.createQuote 와 동일 페이로드(QuoteWizardActivity.submit 에서 꺼냄, 2026-12-15).
 *  답 글(text)은 자르거나 바꾸지 않고 그대로 싣는다(10줄 이상·긴 단어·500자 그대로 — 단위 시험).
 *  ★ 2026-12-15 비트: refineId(다듬기와 이어진 경우) · hintIds(고른 칩, 문의 칩 포함 최대 50) · shownHintIds(보여 준 칩, 최대 300).
 */
object QuoteCreateBody {

    /** answers 배열 — [excludeQuestionId] 는 빼고(비트 refine 시작 요청은 추가 작성 칸 제외). */
    fun answers(answers: Map<String, QuoteAnswer>, excludeQuestionId: String? = null): JSONArray {
        val arr = JSONArray()
        answers.values.forEach { a ->
            if (a.questionId == excludeQuestionId) return@forEach
            arr.put(answerJson(a))
        }
        return arr
    }

    private fun answerJson(a: QuoteAnswer): JSONObject {
        val o = JSONObject().put("questionId", a.questionId)
        if (a.selectedOptionIds.isNotEmpty()) o.put("optionIds", JSONArray(a.selectedOptionIds))
        a.text?.takeIf { it.isNotEmpty() }?.let { o.put("text", it) }
        a.region?.takeIf { it.isNotEmpty() }?.let { o.put("region", it) }
        a.regionCode?.takeIf { it.isNotEmpty() }?.let { o.put("regionCode", it) }
        (a.dateValue ?: a.dateText)?.takeIf { it.isNotEmpty() }?.let { o.put("date", it) }
        return o
    }

    fun build(
        answers: Map<String, QuoteAnswer>,
        categoryId: String,
        targetTeacherId: String,
        recruitCheck: String,
        requesterType: String?,
        questionSetId: Int?,
        crossPost: List<String>,
        refineId: Int? = null,
        hintIds: List<String> = emptyList(),
        shownHintIds: List<String> = emptyList(),
    ): JSONObject {
        var region: String? = null
        var regionCode: String? = null
        answers.values.forEach { a ->
            a.region?.takeIf { it.isNotEmpty() }?.let { region = it }
            a.regionCode?.takeIf { it.isNotEmpty() }?.let { regionCode = it }
        }
        return JSONObject()
            .put("categoryId", categoryId)
            .put("answers", answers(answers))
            .apply {
                region?.let { put("region", it) }
                regionCode?.let { put("regionCode", it) }
                targetTeacherId.toIntOrNull()?.let { put("targetTeacherId", it) }
                // ★ 2026-11-07 강사 구인 확인 — "ASK" | "NO" | "YES"(서버 risk/recruit-check).
                put("recruitCheck", recruitCheck)
                // ★ 2026-11-10 서버 설문 — 세트를 받았을 때만(폴백이면 빼서 서버가 예전 앱으로 보게).
                requesterType?.let { put("requesterType", it) }
                questionSetId?.let { put("questionSetId", it) }
                // 체크된 종류만 [{kind}] — 마감일은 서버가 상시 모집('-')으로 둔다.
                if (crossPost.isNotEmpty()) put("crossPost", JSONArray(crossPost.map { JSONObject().put("kind", it) }))
                // ★ 2026-12-15 비트 — 남의 것·없는 refineId 는 서버가 무시한다.
                refineId?.let { put("refineId", it) }
                if (hintIds.isNotEmpty()) put("hintIds", JSONArray(hintIds))
                if (shownHintIds.isNotEmpty()) put("shownHintIds", JSONArray(shownHintIds.take(MAX_SHOWN_HINT_IDS)))
            }
    }

    const val MAX_SHOWN_HINT_IDS = 300
}
