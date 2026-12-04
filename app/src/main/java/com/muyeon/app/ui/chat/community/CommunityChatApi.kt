package com.muyeon.app.ui.chat.community

import com.muyeon.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder

/**
 * ★ 2026-12-04 무용 커뮤니티 오픈채팅 REST — /community-chats (ChatApi 와 같은 방식: OkHttp + org.json, nginx /api).
 *  iOS `CommunityChatService.swift` 이식.
 *   - 메시지 내역은 기존 GET /chat/rooms/:id/messages(순번 방식)를 쓴다. 보내기는 소켓(ChatSocketManager.sendCommunityMessage).
 *   - 거절은 [CommunityError](code + 서버 문구)로 던진다 — 화면이 '가득 참·내보내짐·없어진 방'을 나눠 보인다.
 *   - 토큰은 요청 직전마다 읽는다(로그인·토큰 갱신 뒤 낡은 토큰을 쓰지 않게). Koin single 로 등록(di/AppModule).
 */
class CommunityChatApi(private val token: () -> String?) {

    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    suspend fun browse(topic: CommunityTopic?, query: String?, cursor: String?): CommunityPage<CommunityRoomCard> {
        val q = buildList {
            add("limit=20")
            topic?.let { add("topic=${it.name}") }
            query?.takeIf { it.isNotBlank() }?.let { add("q=" + enc(it)) }
            cursor?.let { add("cursor=" + enc(it)) }
        }.joinToString("&")
        return parse(call("/community-chats?$q")) { CommunityPage.from(it, CommunityRoomCard::from) }
    }

    suspend fun mine(): CommunityMine = parse(call("/community-chats/mine")) { CommunityMine.from(it) }

    suspend fun cover(roomId: Int): CommunityRoomCard = parse(call("/community-chats/$roomId")) { CommunityRoomCard.from(it) }

    suspend fun roomState(roomId: Int): CommunityRoomState = parse(call("/community-chats/$roomId/room")) { CommunityRoomState.from(it) }

    suspend fun members(roomId: Int, cursor: String?): CommunityPage<CommunityMember> {
        val c = cursor?.let { "&cursor=" + enc(it) } ?: ""
        return parse(call("/community-chats/$roomId/members?limit=50$c")) { CommunityPage.from(it, CommunityMember::from) }
    }

    suspend fun create(body: JSONObject): CommunityRoomState =
        parse(call("/community-chats", "POST", body)) { CommunityRoomState.from(it) }

    suspend fun join(roomId: Int, display: CommunityDisplayMode, anonName: String?, anonAvatar: String?): CommunityRoomState {
        val body = JSONObject().put("displayMode", display.name)
        if (display == CommunityDisplayMode.ANON) {
            anonName?.let { body.put("anonName", it) }
            anonAvatar?.let { body.put("anonAvatar", it) }
        }
        return parse(call("/community-chats/$roomId/join", "POST", body)) { CommunityRoomState.from(it) }
    }

    suspend fun leave(roomId: Int) { call("/community-chats/$roomId/leave", "POST") }

    suspend fun update(roomId: Int, body: JSONObject): CommunityRoomState =
        parse(call("/community-chats/$roomId", "PATCH", body)) { CommunityRoomState.from(it) }

    suspend fun close(roomId: Int) { call("/community-chats/$roomId", "DELETE") }

    suspend fun kick(roomId: Int, memberId: Int) { call("/community-chats/$roomId/members/$memberId/kick", "POST") }

    suspend fun setNotice(roomId: Int, messageId: Int?) {
        if (messageId != null) call("/community-chats/$roomId/notice", "PUT", JSONObject().put("messageId", messageId))
        else call("/community-chats/$roomId/notice", "DELETE")
    }

    suspend fun setMute(roomId: Int, muted: Boolean) {
        call("/community-chats/$roomId/mute", "PATCH", JSONObject().put("muted", muted))
    }

    /** 순번 방식 — afterSeq(빈 곳 채우기) · beforeSeq(이전 글) · 둘 다 없으면 최신(cursor=seq). 오름차순. */
    suspend fun messages(roomId: Int, beforeSeq: Int? = null, afterSeq: Int? = null): CommunityMessagePage {
        val q = when {
            afterSeq != null -> "afterSeq=$afterSeq"
            beforeSeq != null -> "beforeSeq=$beforeSeq"
            else -> "cursor=seq"
        }
        return parse(call("/chat/rooms/$roomId/messages?$q&limit=50")) { CommunityMessagePage.from(it) }
    }

    /** 방·메시지 신고 — 기존 신고 API(POST /reports, CHATROOM | CHAT_MESSAGE). 3건이면 서버가 그 메시지를 자동 가린다. */
    suspend fun report(targetType: String, targetId: Int, reason: String, detail: String) {
        val body = JSONObject().put("targetType", targetType).put("targetId", targetId).put("reason", reason)
        if (detail.isNotEmpty()) body.put("detail", detail)
        call("/reports", "POST", body)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** 응답 모양이 아니면 연결 실패로(서버 문구 대신 앱 문구). */
    private fun <T> parse(text: String, read: (JSONObject) -> T?): T =
        runCatching { read(JSONObject(text)) }.getOrNull() ?: throw CommunityError("DECODE")

    /** 2xx 가 아니면 [CommunityError.from], 연결 자체가 안 되면 NETWORK. */
    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): String =
        withContext(Dispatchers.IO) {
            val payload: RequestBody? = when {
                body != null -> body.toString().toRequestBody(JSON)
                method != "GET" && method != "DELETE" -> "{}".toRequestBody(JSON)
                else -> null
            }
            val req = Request.Builder().url(apiBase + path).method(method, payload)
                .addHeader("Content-Type", "application/json")
                .apply { token()?.takeIf { it.isNotEmpty() }?.let { addHeader("Authorization", "Bearer $it") } }
                .build()
            val (status, text) = try {
                client.newCall(req).execute().use { it.code to it.body?.string().orEmpty() }
            } catch (e: java.io.IOException) {
                throw CommunityError(CommunityError.NETWORK)
            }
            if (status !in 200..299) throw CommunityError.from(status, text)
            text
        }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
