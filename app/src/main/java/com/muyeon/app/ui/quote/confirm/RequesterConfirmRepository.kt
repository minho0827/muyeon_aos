package com.muyeon.app.ui.quote.confirm

import com.muyeon.app.ui.bitconsult.model.ConsultJson
import com.muyeon.app.ui.bitconsult.model.ConsultNote
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/**
 * ★ 2026-12-20 회원 견적 확인 지표 서버 — 화면·ViewModel 은 이 인터페이스만 본다.
 *   - 강사: GET /quotes/:id 의 `requesterConfirm`(요청 목록 상세 시트는 목록 값만 있어 따로 읽는다).
 *   - 회원: POST /quotes/responses/:responseId/open { channel: "AOS" } — 받은 견적 하나를 열었다(실패 무시).
 */
interface RequesterConfirmRepository {
    /** 없으면 Success(null) — 카드를 넣지 않는다. */
    suspend fun load(quoteId: Int): Result<RequesterConfirm?>
    suspend fun markOpened(responseId: Int): Result<Unit>
    /** ★ 2026-12-25 견적 확인 + 비트 상담 정리 — 한 번 읽어 둘 다. */
    suspend fun loadDetail(quoteId: Int): Result<RequesterDetail> = load(quoteId).map { RequesterDetail(it, null) }
}

/** 요청 목록 상세 시트(강사)에서 GET /quotes/:id 로 더 읽는 것. */
data class RequesterDetail(val confirm: RequesterConfirm?, val note: ConsultNote?)

class RequesterConfirmApi(private val http: NativeHttp) : RequesterConfirmRepository {
    override suspend fun load(quoteId: Int): Result<RequesterConfirm?> =
        http.get("/quotes/$quoteId").mapCatching { RequesterConfirm.fromDetail(JSONObject(it.ifBlank { "{}" })) }

    override suspend fun loadDetail(quoteId: Int): Result<RequesterDetail> =
        http.get("/quotes/$quoteId").mapCatching {
            val o = JSONObject(it.ifBlank { "{}" })
            RequesterDetail(RequesterConfirm.fromDetail(o), ConsultJson.note((o.optJSONObject("quote") ?: o).optJSONObject("consultNote")))
        }

    override suspend fun markOpened(responseId: Int): Result<Unit> =
        http.call("/quotes/responses/$responseId/open", "POST", JSONObject().put("channel", CHANNEL)).map { }

    companion object {
        const val CHANNEL = "AOS"
    }
}
