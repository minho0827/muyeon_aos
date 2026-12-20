package com.muyeon.app.ui.quote.ai

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONArray
import org.json.JSONObject

/** ★ 2026-12-20 견적 메시지 AI 서버 호출 — 시험에서 가짜로 바꿀 수 있게 나눠 둔다. */
interface QuoteAiSource {
    /** GET /quotes/:id/ai-message */
    suspend fun info(quoteId: Int): Result<QuoteAiInfo>
    /** POST /quotes/:id/ai-message { tone, exclude?, bundleId? } */
    suspend fun make(quoteId: Int, tone: QuoteAiTone, exclude: List<String>, bundleId: Int?): Result<QuoteAiResult?>
    /** POST /quotes/:id/ai-message/inserted { runId } */
    suspend fun inserted(quoteId: Int, runId: Int): Result<Unit>
}

class QuoteAiApi(context: Context) : QuoteAiSource {
    private val http = NativeHttp(context)

    override suspend fun info(quoteId: Int): Result<QuoteAiInfo> =
        http.get("/quotes/$quoteId/ai-message").map { QuoteAi.readInfo(it) }

    override suspend fun make(quoteId: Int, tone: QuoteAiTone, exclude: List<String>, bundleId: Int?): Result<QuoteAiResult?> {
        val body = JSONObject().put("tone", tone.code)
        if (exclude.isNotEmpty()) body.put("exclude", JSONArray(exclude))
        if (bundleId != null) body.put("bundleId", bundleId)
        return http.call("/quotes/$quoteId/ai-message", "POST", body).map { QuoteAi.readResult(it) }
    }

    override suspend fun inserted(quoteId: Int, runId: Int): Result<Unit> =
        http.call("/quotes/$quoteId/ai-message/inserted", "POST", JSONObject().put("runId", runId)).map { }
}
