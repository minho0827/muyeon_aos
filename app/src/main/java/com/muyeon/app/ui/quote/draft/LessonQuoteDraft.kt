package com.muyeon.app.ui.quote.draft

import com.muyeon.app.ui.bit.InquiryChoice
import com.muyeon.app.ui.bit.InquiryPick
import com.muyeon.app.ui.bit.RequestHintIds
import com.muyeon.app.ui.quote.QuoteAnswer
import com.muyeon.app.ui.quote.QuoteAnswerType
import com.muyeon.app.ui.quote.QuoteQuestion
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-19 레슨 견적 요청 이어쓰기 — 서버에 둔 쓰던 내용(회원당 1개, GET/PUT/DELETE /quote-drafts/lesson).
 *   서버는 마지막 저장 뒤 30분 동안 손대지 않으면 한 번 푸시한다(딥링크 /quoteRequest?draft=1).
 *
 * 계약: muyeon-backend docs/plans/quote-draft-remind-api.md(step = 단계 번호 숫자, target = {teacherId}).
 *
 * @param answers 질문 id → 답(0단계 신청자 유형은 [requesterType] 으로 따로).
 * @param step 이어 쓸 질문 id — 앱 안에서만 쓴다(서버 계약에 칸이 없어 보내지 않음, 받은 초안은 null).
 * @param stepIndex 이어 쓸 단계 번호(서버 step).
 * @param target 지정(1:1) 요청의 강사 회원 번호(서버 target.teacherId).
 */
data class LessonQuoteDraft(
    val answers: Map<String, QuoteAnswer>,
    val step: String?,
    val stepIndex: Int?,
    val categoryId: String?,
    val requesterType: String?,
    val direct: Boolean,
    val target: String?,
    val updatedAt: String? = null,
    /** ★ 2026-12-25 추가 요청 칩(고른 것 · 보여 준 것) + 보여 준 문의 칩. */
    val hints: RequestHintIds = RequestHintIds(),
) {
    /** PUT 본문 — {answers:{qid:{...}}, step(숫자), categoryId, requesterType, direct, target:{teacherId}|null}. */
    fun toJson(): JSONObject = JSONObject()
        .put("answers", JSONObject().apply { answers.forEach { (k, a) -> put(k, answerJson(a)) }; hintsJson(hints)?.let { put(HINTS_KEY, it) } })
        .put("step", stepIndex ?: 0)
        .put("categoryId", categoryId ?: JSONObject.NULL)
        .put("requesterType", requesterType ?: JSONObject.NULL)
        .put("direct", direct)
        .put("target", target?.let { t -> JSONObject().put("teacherId", t.toIntOrNull() ?: t) } ?: JSONObject.NULL)

    companion object {
        /** answers 안의 칩 기록 칸 — 서버는 answers 를 그대로 돌려주고, 이 칸을 모르는 앱은 없는 질문이라 버린다. */
        private const val HINTS_KEY = "_hints"

        /** GET 응답 {draft: {...}|null} 또는 draft 객체 그 자체. 답이 하나도 없으면 null. */
        fun parse(text: String): LessonQuoteDraft? {
            val root = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrNull() ?: return null
            val o = if (root.has("draft")) root.optJSONObject("draft") ?: return null else root
            return from(o)
        }

        fun from(o: JSONObject): LessonQuoteDraft? {
            val answers = linkedMapOf<String, QuoteAnswer>()
            when (val raw = o.opt("answers")) {
                is JSONObject -> raw.keys().asSequence().filter { it != HINTS_KEY }.forEach { k -> raw.optJSONObject(k)?.let { answers[k] = answerOf(k, it) } }
                is JSONArray -> (0 until raw.length()).mapNotNull { raw.optJSONObject(it) }.forEach { a ->
                    val qid = a.str("questionId") ?: return@forEach
                    answers[qid] = answerOf(qid, a)
                }
            }
            if (answers.isEmpty()) return null
            val stepRaw = o.opt("step")
            return LessonQuoteDraft(
                answers = answers,
                step = (stepRaw as? String)?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
                stepIndex = (stepRaw as? Number)?.toInt() ?: o.int("stepIndex"),
                categoryId = o.str("categoryId"),
                requesterType = o.str("requesterType"),
                direct = o.optBoolean("direct", false),
                target = o.optJSONObject("target")?.let { t -> t.str("teacherId") ?: t.int("teacherId")?.toString() }
                    ?: o.str("target") ?: o.int("target")?.toString(),
                updatedAt = o.str("updatedAt"),
                hints = o.optJSONObject("answers")?.optJSONObject(HINTS_KEY)
                    ?.let { RequestHintIds(it.optJSONArray("picked").strings(), it.optJSONArray("shown").strings()) } ?: RequestHintIds(),
            )
        }

        private fun answerJson(a: QuoteAnswer) = JSONObject()
            .put("selectedOptionIds", JSONArray(a.selectedOptionIds))
            .apply {
                a.text?.let { put("text", it) }
                a.region?.let { put("region", it) }
                a.regionCode?.let { put("regionCode", it) }
                a.dateText?.let { put("dateText", it) }
                a.dateValue?.let { put("dateValue", it) }
                a.inquiry?.let { c ->
                    put("chips", JSONArray(c.chips.map { JSONObject().put("id", it.id).put("text", it.text) }))
                    put("free", c.free)
                }
            }

        private fun hintsJson(h: RequestHintIds): JSONObject? =
            if (h.picked.isEmpty() && h.shown.isEmpty()) null
            else JSONObject().put("picked", JSONArray(h.picked)).put("shown", JSONArray(h.shown))

        private fun inquiryOf(o: JSONObject): InquiryChoice? = o.optJSONArray("chips")?.let { arr ->
            val chips = (0 until arr.length()).mapNotNull { i ->
                val c = arr.optJSONObject(i) ?: return@mapNotNull null
                InquiryPick(c.str("id") ?: return@mapNotNull null, c.str("text") ?: return@mapNotNull null)
            }
            InquiryChoice(chips, if (o.isNull("free")) "" else o.optString("free"))
        }

        private fun answerOf(qid: String, o: JSONObject): QuoteAnswer = QuoteAnswer(
            questionId = qid,
            selectedOptionIds = o.optJSONArray("selectedOptionIds")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotEmpty() && s != "null" } }
            }.orEmpty(),
            text = o.str("text"),
            region = o.str("region"),
            regionCode = o.str("regionCode"),
            dateText = o.str("dateText"),
            dateValue = o.str("dateValue"),
            inquiry = inquiryOf(o),
        )
    }
}

/** 이어 쓰기 규칙 — 설문이 바뀌었으면 맞는 답만 채운다(순수 함수, 단위 시험). */
object QuoteDraftRules {
    /** 기기 기준 오늘(yyyy-MM-dd). */
    fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    /**
     * 지금 설문에 맞는 답만 — 질문이 있어야 하고, 고른 보기는 지금 보기 안에 있어야 한다(SINGLE 은 첫 값만).
     *  보기가 하나도 안 남은 선택 답 · 빈 답은 버린다. 글 · 지역 · 날짜는 그 종류 질문에만.
     */
    fun validAnswers(
        saved: Map<String, QuoteAnswer>,
        questions: List<QuoteQuestion>,
        today: String = today(),
    ): Map<String, QuoteAnswer> {
        val byId = questions.associateBy { it.id }
        val out = linkedMapOf<String, QuoteAnswer>()
        for ((qid, a) in saved) {
            val q = byId[qid] ?: continue
            val fixed = when (q.type) {
                QuoteAnswerType.SINGLE, QuoteAnswerType.MULTI -> {
                    val ids = q.options.map { it.id }.toSet()
                    val kept = a.selectedOptionIds.filter { it in ids }.distinct()
                    QuoteAnswer(qid, selectedOptionIds = if (q.type == QuoteAnswerType.SINGLE) kept.take(1) else kept, inquiry = a.inquiry.takeIf { kept.isNotEmpty() })
                }
                QuoteAnswerType.TEXT -> QuoteAnswer(qid, text = a.text)
                QuoteAnswerType.REGION -> QuoteAnswer(qid, region = a.region, regionCode = a.regionCode)
                // ★ 2026-12-23 저장해 둔 사이 지나간 날짜는 버린다 — 이어 쓸 때 날짜를 다시 묻는다.
                QuoteAnswerType.DATE ->
                    if (a.dateValue != null && a.dateValue < today) QuoteAnswer(qid)
                    else QuoteAnswer(qid, dateText = a.dateText, dateValue = a.dateValue)
            }
            if (!fixed.isEmpty) out[qid] = fixed
        }
        return out
    }

    /**
     * 이어 쓸 위치 — 저장된 질문(id, 없으면 번호)까지 가되, 그 앞에 빈 필수 질문이 있으면 거기부터(설문이 바뀐 경우).
     *  저장 위치를 모르면 첫 빈 필수 질문, 그것도 없으면 마지막 질문.
     */
    fun resumeIndex(questions: List<QuoteQuestion>, answers: Map<String, QuoteAnswer>, step: String?, stepIndex: Int?): Int {
        if (questions.isEmpty()) return 0
        val saved = step?.let { s -> questions.indexOfFirst { it.id == s }.takeIf { it >= 0 } }
            ?: stepIndex?.takeIf { it in questions.indices }
        val firstMissing = questions.indexOfFirst { q -> q.required && (answers[q.id]?.isEmpty ?: true) }.takeIf { it >= 0 }
        return when {
            saved != null && firstMissing != null -> minOf(saved, firstMissing)
            saved != null -> saved
            firstMissing != null -> firstMissing
            else -> questions.lastIndex
        }
    }
}

/**
 * 마법사를 열 때 — 초안 확인 중 / 묻기([이어서 작성하기] · [새로 작성하기]) / 바로 이어 쓰기(푸시 · 딥링크) / 초안 없음.
 *  그냥 열었을 때 — 종류 없이(종류 고르기부터) 열었으면 초안이 있으면 묻는다([이어서 작성하기] = 초안의 종류 · 단계로).
 *  종류가 정해진 채 열었으면 같은 레슨 종류 · 같은 지정 강사(둘 다 없음 포함)의 초안일 때만 묻는다(iOS 와 같음).
 *  '같은 조건으로 요청'처럼 미리 채워 온 마법사([prefilled])는 묻지 않는다.
 */
sealed interface QuoteDraftGate {
    data object Checking : QuoteDraftGate
    data class Ask(val draft: LessonQuoteDraft) : QuoteDraftGate
    data class Resume(val draft: LessonQuoteDraft) : QuoteDraftGate
    data object None : QuoteDraftGate

    companion object {
        fun decide(
            draft: LessonQuoteDraft?,
            fromPush: Boolean,
            categoryId: String? = null,
            targetTeacherId: String? = null,
            prefilled: Boolean = false,
        ): QuoteDraftGate = when {
            draft == null -> None
            fromPush -> Resume(draft)
            prefilled -> None
            categoryId.isNullOrBlank() -> Ask(draft)
            sameRequest(draft, categoryId, targetTeacherId) -> Ask(draft)
            else -> None
        }

        /** 같은 레슨 종류 · 같은 지정 강사 — 지정 아님(빈 값)끼리도 같다. */
        fun sameRequest(draft: LessonQuoteDraft, categoryId: String?, targetTeacherId: String?): Boolean {
            val cat = categoryId?.trim().orEmpty()
            val draftTarget = if (draft.direct) draft.target.orEmpty() else ""
            return cat.isNotEmpty() && draft.categoryId == cat && draftTarget == targetTeacherId?.trim().orEmpty()
        }
    }
}

private fun JSONArray?.strings(): List<String> =
    (0 until (this?.length() ?: 0)).mapNotNull { this?.optString(it)?.takeIf(String::isNotBlank) }

private fun JSONObject.str(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).trim().takeIf { it.isNotEmpty() && it != "null" } else null

private fun JSONObject.int(key: String): Int? =
    if (has(key) && !isNull(key)) (opt(key) as? Number)?.toInt() ?: optString(key).toIntOrNull() else null
