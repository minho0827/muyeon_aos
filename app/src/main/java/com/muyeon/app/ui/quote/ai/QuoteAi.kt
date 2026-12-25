package com.muyeon.app.ui.quote.ai

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.domain.model.points.PointShortage
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-20 견적 메시지 AI로 쓰기 — 화면 없는 값과 규칙(시험 대상). 웹 muyeon-front quoteAi/quoteAi.js 와 같은 동작.
 *  서버: GET/POST /quotes/:id/ai-message · POST …/inserted (muyeon-backend quote-ai-message.*)
 *  200P 한 번 = 총 2번(만들기 1번 + 다시 만들기 1번) · 성공했을 때만 차감(서버가 정한다 — 앱은 결과의 left · balance 만 따른다).
 */
enum class QuoteAiTone(val code: String) {
    POLITE("POLITE"), FRIENDLY("FRIENDLY"), SHORT("SHORT");

    companion object {
        fun of(v: String?): QuoteAiTone = entries.firstOrNull { it.code == v } ?: POLITE
    }
}

data class QuoteAiProfileItem(val key: String, val label: String)
data class QuoteAiRequestLine(val label: String, val value: String) {
    /** "label · value" */
    val text: String get() = "$label · $value"
}
data class QuoteAiRequest(val genre: String, val region: String, val lines: List<QuoteAiRequestLine>, val texts: List<String>) {
    val isEmpty: Boolean get() = lines.isEmpty() && texts.isEmpty()
}

/** 열린 묶음 — 만들기 한 번(200P)으로 연 자리. [left] = 남은 다시 만들기 번 수. */
data class QuoteAiBundle(val bundleId: Int, val left: Int, val tone: QuoteAiTone, val runId: Int?, val text: String?)

/** 말투 하나로 만든 글. */
data class QuoteAiDraft(val text: String, val runId: Int?)

/** GET 시트 정보. [enabled] false 면 버튼을 보이지 않게(자리는 그대로). */
data class QuoteAiInfo(
    val enabled: Boolean,
    val cost: Long,
    val profile: List<QuoteAiProfileItem>,
    val request: QuoteAiRequest?,
    val bundle: QuoteAiBundle?,
) {
    companion object {
        val OFF = QuoteAiInfo(false, 0, emptyList(), null, null)
    }
}

/** POST 만들기 결과. */
data class QuoteAiResult(val bundleId: Int, val runId: Int?, val text: String?, val left: Int, val balance: Long?)

/** POST 만들기 실패 → 할 일. */
sealed interface QuoteAiError {
    /** 503 AI_FAILED — 서버 문구를 알림으로(미차감). */
    data class Failed(val message: String?) : QuoteAiError
    /** 400 AI_QUOTE_NO_LEFT — 묶음 비움. */
    data class NoLeft(val message: String?) : QuoteAiError
    /** 409 AI_QUOTE_BUSY — 무시. */
    data object Busy : QuoteAiError
    /** 402 POINT_INSUFFICIENT — 포인트 부족 팝업. */
    data class Shortage(val shortage: PointShortage) : QuoteAiError
    /** 403 PROFILE_REQUIRED — 이력서 팝업(B안 막힘 팝업). 원래 오류를 그대로 넘긴다. */
    data class Profile(val error: Throwable) : QuoteAiError
    /** 403 QUOTE_AI_DISABLED — 버튼 숨김. */
    data object Disabled : QuoteAiError
    data class Other(val message: String?) : QuoteAiError
}

object QuoteAi {
    const val FEATURE = "AI_QUOTE"

    private fun JSONObject.posInt(k: String): Int = optDouble(k, 0.0).let { if (it.isNaN() || it < 1) 0 else it.toInt() }
    private fun JSONObject.str(k: String): String = if (isNull(k)) "" else (opt(k) as? String)?.trim().orEmpty()

    /** 서버 묶음 → 묶음(글 없는 묶음 포함) | null */
    fun readBundle(b: JSONObject?): QuoteAiBundle? {
        if (b == null) return null
        val id = b.posInt("bundleId").takeIf { it > 0 } ?: return null
        return QuoteAiBundle(
            bundleId = id,
            left = b.optDouble("left", 0.0).let { if (it.isNaN()) 0 else it.toInt().coerceAtLeast(0) },
            tone = QuoteAiTone.of(b.optString("tone", "")),
            runId = b.posInt("runId").takeIf { it > 0 },
            text = b.str("text").ifBlank { null },
        )
    }

    /** GET /quotes/:id/ai-message → 시트 정보. 모르는 모양이면 꺼짐. */
    fun readInfo(text: String?): QuoteAiInfo {
        val d = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return QuoteAiInfo.OFF
        if (d.opt("enabled") != true) return QuoteAiInfo.OFF
        val profile = (d.optJSONArray("profile") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { i ->
                val p = a.optJSONObject(i) ?: return@mapNotNull null
                val k = p.str("key"); val l = p.str("label")
                if (k.isEmpty() || l.isEmpty()) null else QuoteAiProfileItem(k, l)
            }
        }
        val request = d.optJSONObject("request")?.let { r ->
            val lines = (r.optJSONArray("lines") ?: JSONArray()).let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val l = a.optJSONObject(i) ?: return@mapNotNull null
                    val lb = l.str("label"); val v = l.str("value")
                    if (lb.isEmpty() || v.isEmpty()) null else QuoteAiRequestLine(lb, v)
                }
            }
            val texts = (r.optJSONArray("texts") ?: JSONArray()).let { a ->
                (0 until a.length()).mapNotNull { i -> (a.opt(i) as? String)?.trim()?.takeIf { it.isNotEmpty() } }
            }
            QuoteAiRequest(r.str("genre"), r.str("region"), lines, texts)
        }
        // 글이 없는 묶음(실패만 있었음)은 다시 열 결과가 없다 — 새로 만들기 흐름으로(서버가 같은 묶음을 이어 쓴다).
        val bundle = readBundle(d.optJSONObject("bundle"))?.takeIf { it.text != null }
        val cost = d.optDouble("cost", 0.0).let { if (it.isNaN() || it < 0) 0L else it.toLong() }
        return QuoteAiInfo(true, cost, profile, request, bundle)
    }

    fun readResult(text: String?): QuoteAiResult? {
        val r = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return null
        val id = r.posInt("bundleId").takeIf { it > 0 } ?: return null
        return QuoteAiResult(
            bundleId = id,
            runId = r.posInt("runId").takeIf { it > 0 },
            text = r.str("text").ifBlank { null },
            left = r.optDouble("left", 0.0).let { if (it.isNaN()) 0 else it.toInt().coerceAtLeast(0) },
            balance = if (r.has("balance") && !r.isNull("balance")) r.optLong("balance") else null,
        )
    }

    /** 만들기 · 다시 만들기 성공 → 새 묶음(글이 없으면 null = 실패로 본다). */
    fun bundleOf(r: QuoteAiResult?, tone: QuoteAiTone): QuoteAiBundle? =
        r?.text?.let { QuoteAiBundle(r.bundleId, r.left, tone, r.runId, it) }

    /** 미리 막기 — 열린 묶음이 없고 잔액을 알고 모자라면 부족 정보. */
    fun precheckShortage(cost: Long, balance: Long?, bundle: QuoteAiBundle?): PointShortage? {
        if (bundle != null || cost <= 0 || balance == null) return null
        val b = balance.coerceAtLeast(0)
        if (b >= cost) return null
        return PointShortage(FEATURE, cost, b, cost - b, emptyList())
    }

    fun errorOf(e: Throwable): QuoteAiError {
        val api = e as? ApiMessageError
        val shortage = com.muyeon.app.ui.points.shortage.PointShortageState.shortageOf(e)
        if (shortage != null) return QuoteAiError.Shortage(if (shortage.feature.isNullOrBlank()) shortage.copy(feature = FEATURE) else shortage)
        val msg = api?.message?.takeIf { it.isNotBlank() }
        return when (api?.code) {
            "PROFILE_REQUIRED" -> QuoteAiError.Profile(e)
            "AI_FAILED" -> QuoteAiError.Failed(msg)
            "AI_QUOTE_NO_LEFT" -> QuoteAiError.NoLeft(msg)
            "AI_QUOTE_BUSY" -> QuoteAiError.Busy
            "QUOTE_AI_DISABLED" -> QuoteAiError.Disabled
            else -> QuoteAiError.Other(msg)
        }
    }

    /** [메시지에 넣기] — 지금 쓴 다른 글이 있으면 바꾸기 확인. */
    fun needsReplaceConfirm(current: String, text: String): Boolean = current.isNotBlank() && current != text

    /** 넣은 뒤 — 남은 번이 없으면 묶음을 닫는다(다음 누름은 새로 만들기). */
    fun bundleAfterPut(b: QuoteAiBundle?): QuoteAiBundle? = b?.takeIf { it.left > 0 }

    /** 보내기 aiRunId — 넣은 AI 글이 있고 메시지가 비어 있지 않을 때만. */
    fun aiRunIdFor(runId: Int?, message: String): Int? = runId?.takeIf { it > 0 && message.isNotBlank() }

    /** 메시지 칸 옆 버튼 종류 — 열린 묶음이 있으면 다시 열기(추가 포인트 없음). */
    sealed interface ChipLabel {
        data class Reopen(val left: Int) : ChipLabel
        data class Make(val cost: Long) : ChipLabel
        data object MakeFree : ChipLabel
    }

    fun chipLabel(cost: Long, bundle: QuoteAiBundle?): ChipLabel = when {
        bundle != null -> ChipLabel.Reopen(bundle.left.coerceAtLeast(0))
        cost > 0 -> ChipLabel.Make(cost)
        else -> ChipLabel.MakeFree
    }
}
