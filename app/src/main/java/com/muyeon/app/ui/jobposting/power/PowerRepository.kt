package com.muyeon.app.ui.jobposting.power

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.domain.model.recruit.PowerStyle
import org.json.JSONObject
import java.time.Instant

/**
 * ★ 2026-12-18 파워 공고 서버(기획 '서버 확정 API') — 화면 · ViewModel 은 이 인터페이스만 본다(기기 시험은 디버그 가짜 서버).
 *   스위치(points + points_features) 꺼짐이면 새 길은 모두 404 → 화면은 체크 칸 · 파워 줄을 숨긴다.
 *   실패는 [ApiMessageError](status · code · 402 shortage) 그대로.
 */
interface PowerRepository {
    /** GET /me/power-guide → 안내 본 적. 404 = 꺼짐. */
    suspend fun guideSeen(): Result<Boolean>
    /** POST /me/power-guide/seen — 여러 번 불러도 됨. */
    suspend fun markGuideSeen(): Result<Unit>
    /** POST /me/postings/job/:id/power — 다시 올리기 300P. */
    suspend fun repost(jobId: Int, style: PowerStyle): Result<PowerResult>
    /** PATCH /me/postings/job/:id/power-style — 스타일 바꾸기(무료). */
    suspend fun changeStyle(jobId: Int, style: PowerStyle): Result<PowerResult>
}

/** 다시 올리기 · 스타일 바꾸기 응답(서버가 고친 모양을 돌려준다). */
data class PowerResult(val powerUntil: Instant?, val style: PowerStyle, val charged: Long, val balance: Long?)

class PowerApi(private val http: NativeHttp) : PowerRepository {
    override suspend fun guideSeen(): Result<Boolean> =
        http.get("/me/power-guide").mapCatching { JSONObject(it.ifBlank { "{}" }).optBoolean("seen", false) }

    override suspend fun markGuideSeen(): Result<Unit> = http.call("/me/power-guide/seen", "POST").map { }

    override suspend fun repost(jobId: Int, style: PowerStyle): Result<PowerResult> =
        http.call("/me/postings/job/$jobId/power", "POST", body(style)).mapCatching(::result)

    override suspend fun changeStyle(jobId: Int, style: PowerStyle): Result<PowerResult> =
        http.call("/me/postings/job/$jobId/power-style", "PATCH", body(style)).mapCatching(::result)

    private fun body(style: PowerStyle) = JSONObject().put("powerStyle", JSONObject(style.toMap()))

    private fun result(text: String): PowerResult {
        val o = JSONObject(text.ifBlank { "{}" })
        return PowerResult(
            PowerTime.parse(o.optString("powerUntil")),
            PowerStyle.fromRaw(o.optJSONObject("powerStyle")?.toStringMap()) ?: PowerStyle.DEFAULT,
            o.optLong("charged", 0), if (o.has("balance") && !o.isNull("balance")) o.optLong("balance") else null,
        )
    }
}

internal fun JSONObject.toStringMap(): Map<String, String?> = keys().asSequence().associateWith { k -> if (isNull(k)) null else optString(k) }

/** 서버 시각(UTC ISO) 읽기 · 서울 HH:mm. */
object PowerTime {
    val SEOUL: java.time.ZoneId = java.time.ZoneId.of("Asia/Seoul")
    private val HM = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

    fun parse(raw: String?): Instant? = raw?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Instant.parse(it) }.getOrNull() }

    fun hm(at: Instant): String = HM.format(at.atZone(SEOUL))

    fun isActive(until: Instant?, now: Instant = Instant.now()): Boolean = until != null && until.isAfter(now)
}

/** 실패 → 서버 코드(없으면 null). */
internal val Throwable.powerCode: String? get() = (this as? ApiMessageError)?.code
internal val Throwable.httpStatus: Int? get() = (this as? ApiMessageError)?.status
