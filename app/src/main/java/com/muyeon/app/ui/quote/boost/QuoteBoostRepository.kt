package com.muyeon.app.ui.quote.boost

import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject
import java.time.Instant

/**
 * ★ 2026-12-17 레슨 요청(구인 알림) 다시 알리기 서버 — 화면·ViewModel 은 이 인터페이스만 본다(기기 시험은 PointsStub).
 *   스위치가 꺼져 있으면 서버가 404 → 화면은 새 칸을 모두 숨긴다.
 */
interface QuoteBoostRepository {
    suspend fun preview(quoteId: Int, options: ResendOptions): Result<ResendPreview>
    suspend fun resend(quoteId: Int, options: ResendOptions): Result<ResendResult>
    suspend fun remind(quoteId: Int): Result<RemindResult>
}

class QuoteBoostApi(private val http: NativeHttp) : QuoteBoostRepository {
    override suspend fun preview(quoteId: Int, options: ResendOptions): Result<ResendPreview> {
        val q = options.query().let { if (it.isEmpty()) "" else "?$it" }
        return http.get("/quotes/$quoteId/resend/preview$q").mapCatching { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            ResendPreview(o.optInt("newRecipients", 0), o.optLong("cost", com.muyeon.app.ui.points.PointCosts.cost(com.muyeon.app.ui.points.PointCostTable.LESSON_REQUEST_BROADCAST)), o.optInt("left", 0), instant(o, "nextAt"), QuoteStats.from(o.optJSONObject("stats")))
        }
    }

    override suspend fun resend(quoteId: Int, options: ResendOptions): Result<ResendResult> =
        http.call("/quotes/$quoteId/resend", "POST", options.body()).mapCatching { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            ResendResult(
                o.optInt("sent", 0), o.optLong("charged", 0), if (o.has("balance")) o.optLong("balance") else null,
                if (o.has("left")) o.optInt("left") else null, o.optString("message").takeIf { it.isNotBlank() && it != "null" },
            )
        }

    override suspend fun remind(quoteId: Int): Result<RemindResult> =
        http.call("/quotes/$quoteId/remind", "POST").mapCatching { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            RemindResult(o.optInt("sent", 0), o.optLong("charged", 0))
        }

    companion object {
        fun instant(o: JSONObject?, key: String): Instant? =
            o?.optString(key)?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Instant.parse(it) }.getOrNull() }
    }
}
