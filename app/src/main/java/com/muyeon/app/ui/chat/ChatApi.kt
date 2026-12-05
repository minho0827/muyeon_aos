package com.muyeon.app.ui.chat

import com.muyeon.app.util.optStringOrNull

import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.quote.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * 채팅 REST — iOS `ChatService.swift` 1:1. nginx `/api` 경유.
 *  ui/quote 의 QuoteApi 와 동일 패턴(OkHttp + org.json + Result).
 */
class ChatApi(private val token: String?) {

    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    /** GET /chat/rooms */
    suspend fun getRooms(): Result<List<ChatRoomSummary>> =
        call("/chat/rooms").map { JSONArray(it.ifBlank { "[]" }).map(ChatRoomSummary::from) }

    /** @param requestCount ★ 12-05 받은 메시지 요청 수(옛 서버는 null — 줄을 그리지 않는다). */
    data class RoomPage(val items: List<ChatRoomSummary>, val hasMore: Boolean, val nextCursor: String?, val requestCount: Int? = null)

    suspend fun getRoomsPage(cursor: String? = null): Result<RoomPage> {
        val query = cursor?.let { "&cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        return call("/chat/rooms/page?limit=30$query").mapCatching {
            val page = JSONObject(it)
            RoomPage(page.getJSONArray("items").map(ChatRoomSummary::from), page.getBoolean("hasMore"),
                if (page.isNull("nextCursor")) null else page.getString("nextCursor"),
                if (page.has("requestCount") && !page.isNull("requestCount")) page.optInt("requestCount", 0) else null)
        }
    }

    /** ★ 2026-11-07 GET /support-chat/eligibility — 채팅 목록 '상담' 칩(showChip). */
    suspend fun supportEligibility(): Result<SupportChatAccess> =
        call("/support-chat/eligibility").map { SupportChatAccess.from(JSONObject(it)) }

    /** ★ 2026-11-07 GET /support-chat/rooms — 내 상담 목록(무용연 고객센터). */
    suspend fun supportRooms(): Result<List<SupportChatRoom>> =
        call("/support-chat/rooms").map { JSONArray(it.ifBlank { "[]" }).map(SupportChatRoom::from) }

    /** GET /chat/rooms/:id */
    suspend fun getRoomDetail(roomId: Int): Result<ChatRoomDetail> =
        call("/chat/rooms/$roomId").map { ChatRoomDetail.from(JSONObject(it)) }

    /** GET /chat/rooms/:id/messages?page=&limit= */
    suspend fun getMessages(roomId: Int, page: Int = 1, limit: Int = 50): Result<ChatMessagesResponse> =
        call("/chat/rooms/$roomId/messages?page=$page&limit=$limit").map { ChatMessagesResponse.from(JSONObject(it)) }

    /**
     * 순번 기준 조회(2026-10-09 서버) — page(offset) 는 새 메시지가 오면 다음 페이지가 밀려 중복·누락이 생긴다.
     *  - afterSeq: 그 순번 다음부터 오래된 순(놓친 메시지 채우기)
     *  - beforeSeq: 그 순번 이전 최신 limit 건(이전 메시지)
     *  - 둘 다 없으면 cursor=seq 로 최신 limit 건
     *  구버전 서버는 이 파라미터를 무시하고 page=1 응답을 준다 → 호출부가 [ChatMessagesResponse.isSeqMode] 로 구분한다.
     */
    suspend fun getMessagesBySeq(
        roomId: Int,
        afterSeq: Int? = null,
        beforeSeq: Int? = null,
        limit: Int = 50,
    ): Result<ChatMessagesResponse> {
        val q = when {
            afterSeq != null -> "afterSeq=$afterSeq"
            beforeSeq != null -> "beforeSeq=$beforeSeq"
            else -> "cursor=seq"
        }
        return call("/chat/rooms/$roomId/messages?$q&limit=$limit").map { ChatMessagesResponse.from(JSONObject(it)) }
    }

    /** DELETE /chat/rooms/:id/leave — 내 참여기록 삭제(방 나가기). */
    suspend fun leaveRoom(roomId: Int): Result<Unit> = call("/chat/rooms/$roomId/leave", "DELETE").map { }

    /**
     * 사용자 차단/해제 — App Store Guideline 1.2(UGC) 가 요구하는 기능.
     *  차단하면 서로의 목록에서 방이 사라지고 새 대화도 막힌다.
     */
    suspend fun blockUser(userId: Int, reasonCode: String? = null): Result<Unit> =
        call(
            "/users/$userId/block", "POST",
            JSONObject().apply { reasonCode?.let { put("reasonCode", it) } },
        ).map { }

    suspend fun unblockUser(userId: Int): Result<Unit> =
        call("/users/$userId/block", "DELETE").map { }

    /** 내가 차단한 사용자 — 해제 화면용. */
    suspend fun blockedUsers(): Result<List<BlockedUser>> =
        call("/me/blocks").map { JSONArray(it.ifBlank { "[]" }).map(BlockedUser::from) }

    /** PATCH /chat/rooms/:id/mute { muted } */
    suspend fun setRoomMute(roomId: Int, muted: Boolean): Result<Unit> =
        call("/chat/rooms/$roomId/mute", "PATCH", JSONObject().put("muted", muted)).map { }

    /** POST /chat/rooms/:id/messages/:mid/reactions { emoji } — 토글. */
    suspend fun toggleReaction(roomId: Int, messageId: Int, emoji: String): Result<Unit> =
        call("/chat/rooms/$roomId/messages/$messageId/reactions", "POST", JSONObject().put("emoji", emoji)).map { }

    /** GET /chat/rooms/:id/quick-replies — 상대(강사)의 빠른 답변 칩. */
    suspend fun getQuickReplies(roomId: Int): Result<List<ChatQuickReply>> =
        call("/chat/rooms/$roomId/quick-replies").map { JSONArray(it.ifBlank { "[]" }).map(ChatQuickReply::from) }

    /**
     * POST /quotes/:quoteId/responses/:responseId/accept — 고객: 이 강사 채택(iOS ChatService.acceptQuote).
     *  견적 화면과 같은 요청(X-Active-Type 헤더 포함)을 쓰도록 QuoteApi 에 위임한다.
     */
    suspend fun acceptQuote(quoteId: Int, responseId: Int): Result<com.muyeon.app.ui.quote.AcceptQuoteResult> =
        com.muyeon.app.ui.quote.QuoteApi(token).acceptQuote(quoteId, responseId)

    /** POST /quotes/lesson-complete { memberId } — 강사: 레슨 완료 확인(회원 리뷰 가능해짐). */
    suspend fun confirmLesson(memberId: Int): Result<Unit> =
        call("/quotes/lesson-complete", "POST", JSONObject().put("memberId", memberId)).map { }

    // ── ★ 2026-12-05 스타일 메시지 보내기 · 요청함 · 나만 삭제 · 전달(STYLE_DM_BRIEF API 약속) ──

    /** GET /style/posts/:id/dm-target?tagId= — 비로그인도 200(reason=guest). 옛 서버는 404 → 실패. */
    suspend fun styleDmTarget(postId: Long, tagId: Long?): Result<com.muyeon.app.ui.shopdm.StyleDmTarget> =
        call("/style/posts/$postId/dm-target" + (tagId?.let { "?tagId=$it" } ?: "")).mapCatching {
            com.muyeon.app.ui.shopdm.StyleDmTarget.from(JSONObject(it)) ?: throw IllegalStateException("dm-target 모양이 달라요")
        }

    /** POST /chat/style-dm { postId, tagId?, pageUrl?, text, clientMsgId } — 같은 clientMsgId 는 처음 결과 그대로. */
    suspend fun sendStyleDm(postId: Long, tagId: Long?, pageUrl: String?, text: String, clientMsgId: String): Result<com.muyeon.app.ui.shopdm.StyleDmSendResult> =
        call(
            "/chat/style-dm", "POST",
            JSONObject().put("postId", postId).put("text", text).put("clientMsgId", clientMsgId).apply {
                tagId?.let { put("tagId", it) }
                pageUrl?.takeIf { it.isNotBlank() }?.let { put("pageUrl", it) }
            },
        ).mapCatching { com.muyeon.app.ui.shopdm.StyleDmSendResult.from(JSONObject(it)) ?: throw IllegalStateException("style-dm 모양이 달라요") }

    /** GET /chat/requests?cursor= — 받은 메시지 요청(방 한 줄 모양 그대로). */
    suspend fun getRequests(cursor: String? = null): Result<com.muyeon.app.ui.shopdm.ChatRequestPage> {
        val q = cursor?.let { "?cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        return call("/chat/requests$q").map { com.muyeon.app.ui.shopdm.ChatRequestPage.from(JSONObject(it.ifBlank { "{}" })) }
    }

    /** POST /chat/rooms/:id/accept */
    suspend fun acceptRequest(roomId: Int): Result<Unit> = call("/chat/rooms/$roomId/accept", "POST").map { }

    /** POST /chat/rooms/:id/decline */
    suspend fun declineRequest(roomId: Int): Result<Unit> = call("/chat/rooms/$roomId/decline", "POST").map { }

    /** POST /chat/messages/:id/hide — 나에게서만 지운다(상대는 그대로). */
    suspend fun hideMessage(messageId: Int): Result<Unit> = call("/chat/messages/$messageId/hide", "POST").map { }

    /** POST /chat/messages/:id/forward { roomIds ≤5 } */
    suspend fun forwardMessage(messageId: Int, roomIds: List<Int>): Result<com.muyeon.app.ui.shopdm.ChatForwardResult> =
        call("/chat/messages/$messageId/forward", "POST", JSONObject().put("roomIds", JSONArray(roomIds.take(5))))
            .map { com.muyeon.app.ui.shopdm.ChatForwardResult.from(JSONObject(it.ifBlank { "{}" })) }

    /** POST /uploads/image (field "file") → { url } */
    suspend fun uploadImage(bytes: ByteArray, mime: String = "image/jpeg"): Result<String> =
        upload("/uploads/image", bytes, "image.jpg", mime)

    /** POST /uploads/video (field "file") → { url } */
    suspend fun uploadVideo(bytes: ByteArray, ext: String = "mp4", mime: String = "video/mp4"): Result<String> =
        upload("/uploads/video", bytes, "video.$ext", mime)

    private suspend fun upload(path: String, bytes: ByteArray, filename: String, mime: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("file", filename, bytes.toRequestBody(mime.toMediaType()))
                    .build()
                val req = Request.Builder().url(apiBase + path).post(body)
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) throw IllegalStateException("업로드 실패(${res.code})")
                    JSONObject(text).optString("url")
                }
            }
        }

    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload: RequestBody? = when {
                    body != null -> body.toString().toRequestBody(JSON)
                    method != "GET" && method != "DELETE" -> "".toRequestBody(JSON)
                    else -> null
                }
                val req = Request.Builder().url(apiBase + path).method(method, payload)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        // 서버 거절 코드(ROOM_LOCKED 등)도 함께 싣는다 — 문구는 종전과 같다.
                        throw com.muyeon.app.ui.common.ApiMessageError(
                            serverMessage(text) ?: "요청에 실패했어요.", res.code, errorCode(text),
                        )
                    }
                    text
                }
            }
        }

    private fun serverMessage(text: String): String? = runCatching {
        val o = JSONObject(text)
        o.optJSONArray("message")
            ?.let { arr -> (0 until arr.length()).joinToString("\n") { arr.optString(it) } }?.ifEmpty { null }
            ?: o.optStringOrNull("message")
    }.getOrNull()

    companion object {
        private val JSON = "application/json".toMediaType()

        /** 서버 거절 코드 — { code } 또는 { data: { code } }. 없으면 null. */
        fun errorCode(text: String): String? = runCatching {
            val o = JSONObject(text)
            o.optStringOrNull("code") ?: o.optJSONObject("data")?.optString("code")?.ifEmpty { null }
        }.getOrNull()

        /** 잠긴 방 거절(ROOM_LOCKED)인지 — 반응 등 REST 호출 실패에서 본다. */
        fun isRoomLocked(e: Throwable?): Boolean =
            (e as? com.muyeon.app.ui.common.ApiMessageError)?.code == "ROOM_LOCKED"
    }
}
