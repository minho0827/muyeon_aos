package com.muyeon.app.ui.bit

import org.json.JSONArray
import org.json.JSONObject

/*
 * ★ 2026-12-15 비트 v3 — 추가 작성 칸(detail) 다듬기. 계약: muyeon-backend/docs/dance-consult-refine-api.md
 *   서버 응답(RefineState·힌트 칩·home)과 시작 요청 본문. 파싱은 org.json(위저드 QuoteApi 와 같은 방식).
 */

/** 힌트 칩 — 탭하면 [text] 를 칸 끝에 붙인다. [group] 은 한 화면에 같은 무리가 몰리지 않게, [weight](0.2~5.0, 기본 1.0)는 인기 가중 뽑기에. */
data class BitHint(
    val id: String,
    val label: String,
    val text: String,
    val group: String? = null,
    val weight: Double = 1.0,
    /** ★ 2026-12-25 이 회원의 답에 맞춘 칩 — 첫 묶음 앞 두 칸에. */
    val front: Boolean = false,
    /** ★ 2026-12-25 이 칩을 고른 뒤 새로고침하면 최대 두 칸 먼저 보일 칩 id. */
    val related: List<String> = emptyList(),
)

/** ★ 2026-12-25 문의 칩 — 서버가 정한 순서 그대로 [pageSize] 개씩. 예전 서버면 비어 있다. */
data class InquiryPool(val hints: List<BitHint> = emptyList(), val pageSize: Int = 8)

/** GET /dance-consult/hints — 풀 전체(약 200개). 화면은 [pageSize] 개씩(새로고침은 네트워크 없이). */
data class BitHintPool(
    val hints: List<BitHint>,
    val pageSize: Int = 8,
    val inquiry: InquiryPool = InquiryPool(),
    /** 어떤 답으로 받은 풀인지 — 바뀌면 덱이 새로 뽑고, 같으면(회전) 보이던 칩 그대로. */
    val key: String = "",
) {
    companion object { val EMPTY = BitHintPool(emptyList()) }
}

data class RefineOption(val id: String, val label: String)

data class RefineAnswer(val optionIds: List<String>, val otherText: String?)

/** 지금까지 주고받은 한 턴(복원·화면 그리기용). */
data class RefineTurn(
    val questionKey: String,
    val title: String,
    val options: List<RefineOption>,
    val allowOther: Boolean,
    val answer: RefineAnswer?,
)

/** 지금 묻는 질문 — [index]/[max] 는 서버 값(최대 3). */
data class RefineQuestion(
    val questionKey: String,
    val title: String,
    val options: List<RefineOption>,
    val allowOther: Boolean,
    val index: Int,
    val max: Int,
)

enum class RefineStatus { ASKING, DONE, FAILED }

data class RefineState(
    val refineId: Int,
    val status: RefineStatus,
    val mood: String?,
    val turns: List<RefineTurn>,
    val current: RefineQuestion?,
    val resultText: String?,
    val safetyNote: String?,
)

/** POST /dance-consult/refine 본문. answers 는 POST /quotes 의 answers 형식(추가 작성 칸 제외) JSON 배열 문자열. */
data class RefineStartRequest(
    val clientRefineId: String,
    /** 위저드가 POST /quotes 에 보내는 카테고리 키 그대로(예: "ballet"). */
    val categoryId: String,
    val questionSetId: Int?,
    val targetTeacherId: String?,
    val direct: Boolean,
    val requesterType: String,
    val questionId: String,
    val answersJson: String,
    val text: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("clientRefineId", clientRefineId)
        .put("categoryId", categoryId)
        .put("questionSetId", questionSetId ?: JSONObject.NULL)
        .put("targetTeacherId", targetTeacherId?.toIntOrNull() ?: JSONObject.NULL)
        .put("direct", direct)
        .put("requesterType", requesterType)
        .put("questionId", questionId)
        .put("answers", runCatching { JSONArray(answersJson) }.getOrDefault(JSONArray()))
        .put("text", text)
}

object BitRefineJson {
    private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) optString(k).takeIf { it.isNotEmpty() } else null

    private fun options(a: JSONArray?): List<RefineOption> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.str("id") ?: return@mapNotNull null
            RefineOption(id, o.str("label") ?: id)
        }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotEmpty() } }

    fun state(raw: String): RefineState? = runCatching { state(JSONObject(raw)) }.getOrNull()

    fun state(o: JSONObject): RefineState? {
        val id = if (o.has("refineId") && !o.isNull("refineId")) o.optInt("refineId") else return null
        val status = when (o.str("status")) {
            "ASKING" -> RefineStatus.ASKING
            "DONE" -> RefineStatus.DONE
            "FAILED" -> RefineStatus.FAILED
            else -> return null
        }
        val turns = o.optJSONArray("turns")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                val t = a.optJSONObject(i) ?: return@mapNotNull null
                val ans = t.optJSONObject("answer")?.let { RefineAnswer(strings(it.optJSONArray("optionIds")), it.str("otherText")) }
                RefineTurn(t.str("questionKey") ?: "q$i", t.str("title").orEmpty(), options(t.optJSONArray("options")), t.optBoolean("allowOther"), ans)
            }
        }.orEmpty()
        val current = o.optJSONObject("current")?.let { c ->
            RefineQuestion(
                questionKey = c.str("questionKey") ?: return@let null,
                title = c.str("title").orEmpty(),
                options = options(c.optJSONArray("options")),
                allowOther = c.optBoolean("allowOther"),
                index = c.optInt("index", turns.size + 1),
                max = c.optInt("max", 3),
            )
        }
        return RefineState(
            refineId = id,
            status = status,
            mood = o.str("mood"),
            turns = turns,
            current = current,
            resultText = o.optJSONObject("result")?.str("text"),
            safetyNote = o.str("safetyNote"),
        )
    }

    /** POST compose → { refineId, text }. */
    fun composedText(raw: String): String? = runCatching { JSONObject(raw).str("text") }.getOrNull()

    fun hints(raw: String): BitHintPool = runCatching {
        val root = JSONObject(raw)
        val inquiry = root.optJSONObject("inquiry")
        BitHintPool(
            hints = hintList(root.optJSONArray("hints")),
            pageSize = pageSize(root),
            inquiry = InquiryPool(hintList(inquiry?.optJSONArray("hints")), pageSize(inquiry)),
        )
    }.getOrDefault(BitHintPool.EMPTY)

    private fun pageSize(o: JSONObject?): Int = o?.optInt("pageSize", 8)?.takeIf { it > 0 } ?: 8

    private fun hintList(a: JSONArray?): List<BitHint> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
        val o = a?.optJSONObject(i) ?: return@mapNotNull null
        val text = o.str("text") ?: return@mapNotNull null
        val related = o.optJSONArray("related")
        BitHint(
            id = o.str("id") ?: text,
            label = o.str("label") ?: text,
            text = text,
            group = o.str("group"),
            weight = o.optDouble("weight", 1.0).takeIf { !it.isNaN() && it > 0 } ?: 1.0,
            front = o.optBoolean("front", false),
            related = (0 until (related?.length() ?: 0)).mapNotNull { r -> related?.optString(r)?.takeIf(String::isNotBlank) },
        )
    }.distinctBy { it.id }

    /** GET /dance-consult/home → enabled === true 일 때만. */
    fun homeEnabled(raw: String): Boolean = runCatching { JSONObject(raw).optBoolean("enabled", false) }.getOrDefault(false)
}
