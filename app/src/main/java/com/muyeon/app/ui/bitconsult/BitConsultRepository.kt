package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bitconsult.model.ConsultEntry
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultJson
import com.muyeon.app.ui.bitconsult.model.ConsultMemory
import com.muyeon.app.ui.bitconsult.model.ConsultReply
import com.muyeon.app.ui.bitconsult.model.ConsultRoom
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.model.PopupAction
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.model.SendRequest
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONArray
import org.json.JSONObject

/** 비트 상담 서버 — 화면·ViewModel 은 이 인터페이스만 본다(시험은 가짜로). */
interface BitConsultRepository {
    suspend fun entry(quoteId: Int): BitResult<ConsultEntry>
    suspend fun popup(quoteId: Int, action: PopupAction): BitResult<Unit>
    suspend fun start(quoteId: Int): BitResult<ConsultRoom>
    suspend fun room(roomId: Int): BitResult<ConsultRoom>
    suspend fun send(roomId: Int, request: SendRequest): BitResult<ConsultReply>
    suspend fun requestPerson(roomId: Int, targetId: Int): BitResult<ConsultReply>
    suspend fun addSummary(roomId: Int, itemId: String): BitResult<ConsultReply>
    suspend fun editSummary(roomId: Int, itemId: String, rows: List<NoteRow>, memo: String): BitResult<ConsultItem>
    suspend fun removeNote(quoteId: Int): BitResult<Unit>
    suspend fun rate(roomId: Int, itemId: String, rating: Rating?): BitResult<Unit>
    suspend fun memory(roomId: Int): BitResult<ConsultMemory>
    suspend fun clearMemory(roomId: Int): BitResult<ConsultRoom>
}

/** NativeHttp(토큰·활성유형 헤더·강제 로그아웃 공통 처리) 위의 구현. */
class BitConsultApi(private val http: NativeHttp) : BitConsultRepository {
    override suspend fun entry(quoteId: Int) =
        http.call("$BASE/entry?quoteId=$quoteId", readTimeoutSec = ENTRY_TIMEOUT_SEC).into(ConsultJson::entry)

    override suspend fun popup(quoteId: Int, action: PopupAction) =
        http.call("$BASE/popup", "POST", JSONObject().put("quoteId", quoteId).put("action", action.name)).into { }

    override suspend fun start(quoteId: Int) =
        http.call("$BASE/start", "POST", JSONObject().put("quoteId", quoteId).put("consent", true)).into(ConsultJson::room)

    override suspend fun room(roomId: Int) = http.get("$BASE/rooms/$roomId").into(ConsultJson::room)

    override suspend fun send(roomId: Int, request: SendRequest) =
        http.call("$BASE/rooms/$roomId/send", "POST", request.body(), readTimeoutSec = SEND_TIMEOUT_SEC).into(ConsultJson::reply)

    override suspend fun requestPerson(roomId: Int, targetId: Int) =
        http.call("$BASE/rooms/$roomId/request", "POST", JSONObject().put("targetId", targetId)).into(ConsultJson::reply)

    override suspend fun addSummary(roomId: Int, itemId: String) =
        http.call("$BASE/rooms/$roomId/summary/$itemId/add", "POST").into(ConsultJson::reply)

    override suspend fun editSummary(roomId: Int, itemId: String, rows: List<NoteRow>, memo: String): BitResult<ConsultItem> {
        val sent = JSONArray(rows.map { JSONObject().put("key", it.key).put("value", it.value) })
        return http.call("$BASE/rooms/$roomId/summary/$itemId/edit", "POST", JSONObject().put("rows", sent).put("memo", memo)).into(ConsultJson::editedItem)
    }

    override suspend fun removeNote(quoteId: Int) = http.call("$BASE/quotes/$quoteId/note", "DELETE").into { }

    override suspend fun rate(roomId: Int, itemId: String, rating: Rating?) =
        http.call("$BASE/rooms/$roomId/rate", "POST", JSONObject().put("itemId", itemId).put("rating", rating?.name ?: JSONObject.NULL)).into { }

    override suspend fun memory(roomId: Int) = http.get("$BASE/rooms/$roomId/memory").into(ConsultJson::memory)

    override suspend fun clearMemory(roomId: Int) = http.call("$BASE/rooms/$roomId/memory", "DELETE").into(ConsultJson::room)

    private fun <T : Any> Result<String>.into(parse: (String) -> T?): BitResult<T> = fold(
        onSuccess = { raw -> parse(raw)?.let { BitResult.Ok(it) } ?: BitResult.Fail(200, null, null) },
        onFailure = { e -> (e as? ApiMessageError).let { BitResult.Fail(it?.status ?: 0, it?.code, it?.message) } },
    )

    private companion object {
        const val BASE = "/bit-consult"
        const val ENTRY_TIMEOUT_SEC = 5L
        /** AI 답은 최대 30초(계약 §3). */
        const val SEND_TIMEOUT_SEC = 40L
    }
}

object ConsultErrorCodes {
    const val DISABLED = "CONSULT_DISABLED"
    const val STALE = "CONSULT_STALE"
    const val CLOSED = "CONSULT_CLOSED"
}

/** 잠긴 카드 — 방을 다시 읽어야 한다. 마감된 요청(CONSULT_CLOSED, 역시 409)은 서버 글만 보여 준다. */
val BitResult.Fail.isStale: Boolean get() = code == ConsultErrorCodes.STALE
/** 마감된 요청 — 다시 보내도 같다. */
val BitResult.Fail.isClosed: Boolean get() = code == ConsultErrorCodes.CLOSED
