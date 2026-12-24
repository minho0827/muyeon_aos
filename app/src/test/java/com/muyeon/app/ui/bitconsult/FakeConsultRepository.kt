package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.BitResult
import com.muyeon.app.ui.bitconsult.model.ConsultEntry
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultMemory
import com.muyeon.app.ui.bitconsult.model.ConsultQuota
import com.muyeon.app.ui.bitconsult.model.ConsultReply
import com.muyeon.app.ui.bitconsult.model.ConsultRoom
import com.muyeon.app.ui.bitconsult.model.ItemMeta
import com.muyeon.app.ui.bitconsult.model.NoteRow
import com.muyeon.app.ui.bitconsult.model.PopupAction
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.model.SendRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/** 시험용 가짜 저장소 — 답을 정해 두고, 부른 것을 적는다. */
class FakeConsultRepository : BitConsultRepository {
    var entryDelay = 0L
    var entryResult: BitResult<ConsultEntry> = FAIL
    var roomResult: BitResult<ConsultRoom> = BitResult.Ok(room())
    val replies = ArrayDeque<BitResult<ConsultReply>>()
    var gate: CompletableDeferred<Unit>? = null
    var requestResult: BitResult<ConsultReply> = FAIL
    var addResult: BitResult<ConsultReply> = FAIL
    var editResult: BitResult<ConsultItem> = FAIL
    var rateResult: BitResult<Unit> = BitResult.Ok(Unit)
    var removeResult: BitResult<Unit> = BitResult.Ok(Unit)

    val popups = mutableListOf<PopupAction>()
    val sent = mutableListOf<SendRequest>()
    val rated = mutableListOf<Rating?>()
    var starts = 0
    var roomLoads = 0
    var requests = 0

    override suspend fun entry(quoteId: Int): BitResult<ConsultEntry> { delay(entryDelay); return entryResult }
    override suspend fun popup(quoteId: Int, action: PopupAction): BitResult<Unit> { popups += action; return BitResult.Ok(Unit) }
    override suspend fun start(quoteId: Int): BitResult<ConsultRoom> { starts++; delay(100); return roomResult }
    override suspend fun room(roomId: Int): BitResult<ConsultRoom> { roomLoads++; return roomResult }
    override suspend fun send(roomId: Int, request: SendRequest): BitResult<ConsultReply> { sent += request; gate?.await(); return replies.removeFirst() }
    override suspend fun requestPerson(roomId: Int, targetId: Int): BitResult<ConsultReply> { requests++; delay(100); return requestResult }
    override suspend fun addSummary(roomId: Int, itemId: String): BitResult<ConsultReply> = addResult
    override suspend fun editSummary(roomId: Int, itemId: String, rows: List<NoteRow>, memo: String): BitResult<ConsultItem> = editResult
    override suspend fun removeNote(quoteId: Int): BitResult<Unit> = removeResult
    override suspend fun rate(roomId: Int, itemId: String, rating: Rating?): BitResult<Unit> { rated += rating; return rateResult }
    override suspend fun memory(roomId: Int): BitResult<ConsultMemory> = FAIL
    override suspend fun clearMemory(roomId: Int): BitResult<ConsultRoom> = roomResult

    companion object {
        val FAIL = BitResult.Fail(0, null, null)
        fun room(items: List<ConsultItem> = emptyList()) = ConsultRoom(12, 345, "비트", null, items, emptyList(), ConsultQuota(30, 2), "", true)
        fun user(id: String, text: String) = ConsultItem.User(ItemMeta(id), text, false)
        fun text(id: String, delayMs: Long = 0, steps: List<String> = emptyList(), mood: com.muyeon.app.ui.bit.character.BitMood? = null) =
            ConsultItem.Text(ItemMeta(id, delayMs = delayMs, status = "정리 중", steps = steps, mood = mood), id, true, null)
    }
}
