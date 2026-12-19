package com.muyeon.app.ui.chat.chips

import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/**
 * ★ 2026-12-19 채팅 추천 칩 서버 호출 — 화면 · ViewModel 은 이 인터페이스만 본다.
 *   계약: muyeon-backend docs/plans/chat-ai-chips-api.md. 새 서버는 칩을 방 정보 · 소켓으로 밀어 주므로
 *   [legacyReplies] · [legacyUsed] 는 옛 서버(방 정보에 hints 칸 없음)에만 쓴다.
 */
interface ChatChipsRepository {
    /** 칩 누름 기록 — POST /assistant/chat-chips/tap {roomId, chipId}. 그대로 보냄 · 고쳐 보냄 · 안 씀은 서버가 스스로 기록. */
    suspend fun tap(roomId: Int, chipId: String): Result<Unit>

    /** 옛 서버 폴백 — POST /assistant/chat-replies {roomId} → {intent, replies:[{text}]}. */
    suspend fun legacyReplies(roomId: Int): Result<ChatHints>

    /** 옛 서버 — 칩으로 채운 글을 보냈을 때 POST /assistant/chat-replies/used {roomId, intent, text}(예전과 같음). */
    suspend fun legacyUsed(roomId: Int, intent: String?, text: String): Result<Unit>
}

class ChatChipsApi(private val http: NativeHttp) : ChatChipsRepository {
    override suspend fun tap(roomId: Int, chipId: String): Result<Unit> =
        http.call("/assistant/chat-chips/tap", "POST", JSONObject().put("roomId", roomId).put("chipId", chipId)).map { }

    override suspend fun legacyReplies(roomId: Int): Result<ChatHints> =
        http.call("/assistant/chat-replies", "POST", JSONObject().put("roomId", roomId))
            .mapCatching { ChatHints.from(JSONObject(it.ifBlank { "{}" })) ?: ChatHints.EMPTY }

    override suspend fun legacyUsed(roomId: Int, intent: String?, text: String): Result<Unit> =
        http.call(
            "/assistant/chat-replies/used", "POST",
            JSONObject().put("roomId", roomId).put("text", text).apply { intent?.let { put("intent", it) } },
        ).map { }
}
