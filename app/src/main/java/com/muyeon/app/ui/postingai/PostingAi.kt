package com.muyeon.app.ui.postingai

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.shortage.PointShortageState
import com.muyeon.app.ui.quote.ai.QuoteAiTone
import com.muyeon.domain.model.points.PointShortage
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-24 채용 · 대타 공고 AI로 쓰기 — 화면 없는 값과 규칙(시험 대상). iOS PostingAi 와 같은 동작.
 *  서버: GET/POST /posting-ai/{job|sub} · POST /posting-ai/runs/:id/inserted (muyeon-backend posting-ai.*)
 *  칩은 서버가 장르 · 대상 · 분야에 맞춰 전부(150~220개) 준다 — 앱은 6개씩 돌려 보여 준다.
 */
enum class PostingAiKind(val path: String, val feature: String) { JOB("job", "AI_JOB_POSTING"), SUB("sub", "AI_SUB_POSTING") }

data class PostingChip(val id: Int, val label: String)
data class PostingChipGroup(val key: String, val title: String, val chips: List<PostingChip>)
data class PostingFact(val label: String, val value: String)
/** 지금 고른 값 — [codes] = 대상 + 분야 코드(칩 거르기), [facts] = 보이는 글자(AI 재료), [note] = 이미 쓴 글. */
data class PostingAiContext(val genre: String? = null, val codes: List<String> = emptyList(), val facts: List<PostingFact> = emptyList(), val note: String = "")
data class PostingAiBundle(val left: Int, val tone: QuoteAiTone, val runId: Int, val title: String, val text: String)
data class PostingAiInfo(val enabled: Boolean, val cost: Long, val groups: List<PostingChipGroup>, val bundle: PostingAiBundle?) {
    companion object { val OFF = PostingAiInfo(false, 0, emptyList(), null) }
}
data class PostingAiMakeRequest(
    val clientKey: String, val tone: QuoteAiTone, val context: PostingAiContext,
    val chipIds: List<Int>, val custom: List<String>, val shownIds: List<Int>,
)
data class PostingAiResult(val bundle: PostingAiBundle, val balance: Long?)

/** 칩 넘기기 — 묶음마다 지금 보이는 칩 · 이번 바퀴에 본 칩. 고른 칩은 누를 때가 아니라 넘길 때만 앞으로 모인다. */
data class ChipPager(val shown: Map<String, List<Int>> = emptyMap(), val seen: Map<String, Set<Int>> = emptyMap()) {
    fun next(group: PostingChipGroup, selected: Set<Int>): ChipPager {
        val ids = group.chips.map { it.id }
        val pinned = (shown[group.key].orEmpty().filter { it in selected } + ids.filter { it in selected }).distinct().filter { it in ids }
        val rest = ids.filter { it !in selected }
        val before = seen[group.key].orEmpty()
        val fresh = rest.filter { it !in before }
        // 다 봤으면 처음부터 — 한 바퀴에 모든 칩이 꼭 한 번씩.
        val base = if (fresh.isEmpty()) emptySet() else before
        val page = fresh.ifEmpty { rest }.take(PAGE)
        return ChipPager(shown + (group.key to pinned + page), seen + (group.key to base + page))
    }

    fun nextAll(groups: List<PostingChipGroup>, selected: Set<Int>): ChipPager = groups.fold(this) { p, g -> p.next(g, selected) }

    companion object { const val PAGE = 6 }
}

sealed interface PostingAiError {
    data class Shortage(val shortage: PointShortage) : PostingAiError
    /** 409 — 다른 만들기가 도는 중. */
    data class Busy(val message: String?) : PostingAiError
    /** 503 AI_FAILED · 400 — 서버 문구 그대로(미차감). */
    data class Failed(val message: String?) : PostingAiError
    data object Disabled : PostingAiError
    /** 시간 초과 · 끊김 — 서버는 이미 만들었을 수 있어 한 번 다시 확인한다. */
    data object Unknown : PostingAiError
}

object PostingAi {
    const val MAX_CHIPS = 30
    const val MAX_CUSTOM = 5
    const val CUSTOM_LEN = 20
    private const val MAX_SHOWN = 300

    private fun JSONObject.str(k: String): String = if (isNull(k)) "" else (opt(k) as? String)?.trim().orEmpty()
    private fun JSONArray?.objects(): List<JSONObject> = this?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
    private fun JSONObject.bundle(tone: QuoteAiTone): PostingAiBundle? {
        val id = optInt("runId", 0); val text = str("text")
        return if (id <= 0 || text.isEmpty()) null else PostingAiBundle(optInt("left", 0).coerceAtLeast(0), tone, id, str("title"), text)
    }

    fun readInfo(text: String?): PostingAiInfo {
        val o = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return PostingAiInfo.OFF
        if (o.opt("enabled") != true) return PostingAiInfo.OFF
        val groups = o.optJSONArray("groups").objects().mapNotNull { g ->
            val chips = g.optJSONArray("chips").objects().mapNotNull { c -> c.optInt("id", 0).takeIf { it > 0 && c.str("label").isNotEmpty() }?.let { PostingChip(it, c.str("label")) } }
            if (g.str("key").isEmpty() || chips.isEmpty()) null else PostingChipGroup(g.str("key"), g.str("title"), chips)
        }
        return PostingAiInfo(true, o.optLong("cost", 0).coerceAtLeast(0), groups, o.optJSONObject("bundle")?.let { it.bundle(QuoteAiTone.of(it.str("tone"))) })
    }

    fun readResult(text: String?, tone: QuoteAiTone): PostingAiResult? {
        val o = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return null
        return o.bundle(tone)?.let { PostingAiResult(it, if (o.isNull("balance")) null else o.optLong("balance")) }
    }

    fun body(r: PostingAiMakeRequest): JSONObject = JSONObject()
        .put("clientKey", r.clientKey).put("tone", r.tone.code)
        .put("facts", JSONArray(r.context.facts.map { JSONObject().put("label", it.label).put("value", it.value) }))
        .put("chipIds", JSONArray(r.chipIds)).put("custom", JSONArray(r.custom)).put("shownIds", JSONArray(r.shownIds.take(MAX_SHOWN)))
        .apply {
            r.context.genre?.let { put("genre", it) }
            r.context.note.trim().takeIf { it.isNotEmpty() }?.let { put("note", it.take(1000)) }
        }

    fun errorOf(e: Throwable, feature: String): PostingAiError {
        PointShortageState.shortageOf(e)?.let { s -> return PostingAiError.Shortage(if (s.feature.isNullOrBlank()) s.copy(feature = feature) else s) }
        val api = e as? ApiMessageError ?: return PostingAiError.Unknown
        val msg = api.message?.takeIf { it.isNotBlank() }
        return when (api.code) {
            "POSTING_AI_DISABLED" -> PostingAiError.Disabled
            "POSTING_AI_BUSY" -> PostingAiError.Busy(msg)
            // 게이트웨이 502 · 504 는 서버가 계속 만들고 있을 수 있다.
            else -> if (api.code == null && (api.status == 502 || api.status == 504)) PostingAiError.Unknown else PostingAiError.Failed(msg)
        }
    }

    fun precheckShortage(cost: Long, balance: Long?, bundle: PostingAiBundle?, feature: String): PointShortage? {
        if ((bundle != null && bundle.left > 0) || cost <= 0 || balance == null || balance >= cost) return null
        val b = balance.coerceAtLeast(0)
        return PointShortage(feature, cost, b, cost - b, emptyList())
    }

    /** 직접 추가 — 20자 · 5개 · 같은 말 한 번. 못 넣으면 그대로. */
    fun addCustom(list: List<String>, raw: String): List<String> {
        val s = raw.trim().replace(Regex("\\s+"), " ").take(CUSTOM_LEN)
        return if (s.isEmpty() || s in list || list.size >= MAX_CUSTOM) list else list + s
    }
}
