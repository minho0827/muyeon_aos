package com.muyeon.app.ui.bit

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/** 비트 API 결과 — 실패는 HTTP 상태·서버 code 로 갈래를 나눈다(계약 §3 오류 표). status 0 = 네트워크 오류. */
sealed interface BitResult<out T> {
    data class Ok<T>(val value: T) : BitResult<T>
    data class Fail(val status: Int, val code: String?, val message: String?) : BitResult<Nothing>
}

/** 계약 §3 오류 code. */
object BitErrorCodes {
    const val DISABLED = "CONSULT_DISABLED"
    const val DAILY_LIMIT = "CONSULT_DAILY_LIMIT"
    const val NOT_FOUND = "REFINE_NOT_FOUND"
    const val CLOSED = "REFINE_CLOSED"
    const val FAILED = "REFINE_FAILED"
}

/** GET /dance-consult/{hints,home,refine…} — 화면·ViewModel 은 이 인터페이스만 본다(시험은 가짜로). */
interface BitRefineRepository {
    /** 추가 요청 칩 + 문의 칩 — [profile] 은 앞에서 고른 수업 · 나이 · 성별. */
    suspend fun hints(categoryId: String, profile: HintProfile = HintProfile.EMPTY): BitHintPool
    suspend fun homeEnabled(): Boolean
    suspend fun start(req: RefineStartRequest): BitResult<RefineState>
    suspend fun answer(refineId: Int, questionKey: String, optionIds: List<String>, otherText: String?): BitResult<RefineState>
    suspend fun load(refineId: Int): BitResult<RefineState>
    suspend fun compose(refineId: Int): BitResult<String>
    suspend fun discard(refineId: Int): BitResult<Unit>
}

/** NativeHttp(토큰·활성유형 헤더·강제 로그아웃 공통 처리) 위의 구현 — Koin(appModule) 이 하나만 만든다. */
class BitRefineApi(private val http: NativeHttp) : BitRefineRepository {

    override suspend fun hints(categoryId: String, profile: HintProfile): BitHintPool =
        http.get("/dance-consult/hints?" + profile.query(categoryId)).getOrNull()?.let(BitRefineJson::hints) ?: BitHintPool.EMPTY

    override suspend fun homeEnabled(): Boolean {
        if (!http.isLoggedIn) return false
        return http.get("/dance-consult/home").getOrNull()?.let(BitRefineJson::homeEnabled) ?: false
    }

    override suspend fun start(req: RefineStartRequest): BitResult<RefineState> =
        state(http.call("/dance-consult/refine", "POST", req.toJson()))

    override suspend fun answer(refineId: Int, questionKey: String, optionIds: List<String>, otherText: String?): BitResult<RefineState> {
        val body = JSONObject()
            .put("questionKey", questionKey)
            .put("optionIds", org.json.JSONArray(optionIds))
            .put("otherText", otherText ?: JSONObject.NULL)
        return state(http.call("/dance-consult/refine/$refineId/answer", "POST", body))
    }

    override suspend fun load(refineId: Int): BitResult<RefineState> = state(http.get("/dance-consult/refine/$refineId"))

    override suspend fun compose(refineId: Int): BitResult<String> =
        map(http.call("/dance-consult/refine/$refineId/compose", "POST")) { BitRefineJson.composedText(it) }

    override suspend fun discard(refineId: Int): BitResult<Unit> =
        map(http.call("/dance-consult/refine/$refineId/discard", "POST")) { }

    private fun state(r: Result<String>): BitResult<RefineState> = map(r) { BitRefineJson.state(it) }

    private fun <T> map(r: Result<String>, parse: (String) -> T?): BitResult<T> = r.fold(
        onSuccess = { raw -> parse(raw)?.let { BitResult.Ok(it) } ?: BitResult.Fail(200, null, null) },
        onFailure = { e ->
            val api = e as? ApiMessageError
            BitResult.Fail(api?.status ?: 0, api?.code, api?.message)
        },
    )
}

/**
 * ★ 2026-12-15 비트 버튼을 보일지 — home.enabled 가 true 일 때만. 실패·예외·시간 초과는 모두 false(서버 GPT 키 없음·만료·크레딧 없음도 enabled=false 로 온다).
 *  힌트 칩은 AI 가 필요 없어 이 값과 무관하다.
 */
suspend fun BitRefineRepository.homeEnabledOrFalse(timeoutMs: Long = BIT_HOME_TIMEOUT_MS): Boolean =
    try {
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { homeEnabled() } ?: false
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

const val BIT_HOME_TIMEOUT_MS = 5_000L
