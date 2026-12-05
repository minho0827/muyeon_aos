package com.muyeon.app.ui.shopdm

import com.muyeon.app.ui.chat.ChatRoomSummary
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringOrNull
import org.json.JSONObject

/**
 * ★ 2026-12-05 스타일 글 → 쇼핑몰 화면 메시지 보내기 · 채팅 개선 모델(서버 약속 STYLE_DM_BRIEF 그대로).
 *   파싱은 채팅과 같은 org.json 손 파싱 — 칸이 빠져도 죽지 않는다. 응답이 { data: {...} } 로 감싸여 와도 벗겨 읽는다.
 */
internal fun JSONObject.unwrapData(key: String): JSONObject =
    if (!has(key) && optJSONObject("data") != null) getJSONObject("data") else this

/** GET /style/posts/:id/dm-target 의 받는 사람. kind = AUTHOR | BRAND. */
data class StyleDmRecipient(val userId: Int, val name: String, val image: String?, val kind: String) {
    companion object {
        fun from(o: JSONObject?): StyleDmRecipient? = o?.let {
            val id = it.optInt("userId", 0)
            if (id <= 0) return null
            StyleDmRecipient(id, it.stringOrNull("name").orEmpty(), it.stringOrNull("image"), it.stringOrNull("kind") ?: "AUTHOR")
        }
    }
}

/** GET /style/posts/:id/dm-target?tagId= — 쇼핑몰 화면 아래 줄과 시트에 쓰는 정보. */
data class StyleDmTarget(
    val recipient: StyleDmRecipient,
    val responseLabel: String?,
    val responseRateLabel: String?,
    val canMessage: Boolean,
    /** null | mine | blocked | withdrawn | guest */
    val reason: String?,
    val greeting: String,
    val suggestions: List<String>,
) {
    /** 줄을 그리는지 — 보낼 수 있거나, 비로그인(누르면 로그인). 내 글·차단·탈퇴는 안 그린다. */
    val showsBar: Boolean get() = canMessage || reason == REASON_GUEST
    val needsLogin: Boolean get() = !canMessage && reason == REASON_GUEST

    companion object {
        const val REASON_GUEST = "guest"

        fun from(raw: JSONObject): StyleDmTarget? {
            val o = raw.unwrapData("recipient")
            val r = StyleDmRecipient.from(o.optJSONObject("recipient")) ?: return null
            val sugg = o.optJSONArray("suggestions")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() && s != "null" } } }.orEmpty()
            return StyleDmTarget(
                recipient = r,
                responseLabel = o.stringOrNull("responseLabel")?.takeIf { it.isNotBlank() },
                responseRateLabel = o.stringOrNull("responseRateLabel")?.takeIf { it.isNotBlank() },
                canMessage = o.optBoolean("canMessage", false),
                reason = o.stringOrNull("reason"),
                greeting = o.stringOrNull("greeting")?.takeIf { it.isNotBlank() }.orEmpty(),
                suggestions = sugg.take(2),
            )
        }
    }
}

/** POST /chat/style-dm 결과. requestState = NONE | PENDING | ACCEPTED */
data class StyleDmSendResult(val roomId: Int, val recipientName: String, val recipientImage: String?, val requestState: String) {
    companion object {
        fun from(raw: JSONObject): StyleDmSendResult? {
            val o = raw.unwrapData("roomId")
            val id = o.optInt("roomId", 0).takeIf { it > 0 } ?: return null
            return StyleDmSendResult(id, o.stringOrNull("recipientName").orEmpty(), o.stringOrNull("recipientImage"), o.stringOrNull("requestState") ?: "NONE")
        }
    }
}

/**
 * 메시지 type LINK_CARD 의 content(JSON 문자열). 누르면 [openUrl](나가기 주소, 없으면 원래 주소)을 앱 안 브라우저로.
 *   파싱에 실패하면 null — 말풍선은 content 를 글로 보여 준다.
 */
data class ChatLinkCardContent(
    val url: String,
    val goUrl: String?,
    val title: String?,
    val image: String?,
    val domain: String,
    val postId: Long?,
    val tagId: Long?,
    val text: String?,
) {
    val openUrl: String get() = goUrl?.takeIf { it.isNotBlank() } ?: url

    companion object {
        const val TYPE = "LINK_CARD"

        fun parse(content: String?): ChatLinkCardContent? {
            if (content.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(content)
                val url = o.stringOrNull("url")?.takeIf { it.startsWith("http", ignoreCase = true) } ?: return null
                val domain = o.stringOrNull("domain")?.takeIf { it.isNotBlank() }
                    ?: runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull().orEmpty()
                ChatLinkCardContent(
                    url = url,
                    goUrl = o.stringOrNull("goUrl")?.takeIf { it.startsWith("http", ignoreCase = true) },
                    title = o.stringOrNull("title")?.takeIf { it.isNotBlank() },
                    image = o.stringOrNull("image")?.takeIf { it.isNotBlank() },
                    domain = domain,
                    postId = o.optLong("postId", 0L).takeIf { it > 0 },
                    tagId = o.optLong("tagId", 0L).takeIf { it > 0 },
                    text = o.stringOrNull("text"),
                )
            }.getOrNull()
        }

        /** 파싱 실패 때 말풍선에 보일 글 — 서버가 넣어 둔 text("링크: 주소")가 있으면 그것, 아니면 원문. */
        fun fallbackText(content: String): String = runCatching { JSONObject(content).stringOrNull("text") }.getOrNull()?.takeIf { it.isNotBlank() } ?: content
    }
}

/** GET /chat/rooms/:id 의 origin — 방이 시작된 곳(스타일 글 등). */
data class ChatRoomOrigin(val kind: String, val postId: Long?, val tagId: Long?, val postThumb: String?) {
    val isStyle: Boolean get() = kind == "STYLE"

    companion object {
        fun from(o: JSONObject?): ChatRoomOrigin? = o?.let {
            val kind = it.stringOrNull("kind") ?: return null
            ChatRoomOrigin(kind, it.optLong("postId", 0L).takeIf { v -> v > 0 }, it.optLong("tagId", 0L).takeIf { v -> v > 0 }, it.stringOrNull("postThumb"))
        }
    }
}

/** 요청 상태 — 방 상세 myRequestState. 옛 서버는 칸이 없어 NONE. */
object ChatRequestStates {
    const val NONE = "NONE"
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val DECLINED = "DECLINED"

    fun of(raw: String?): String = when (raw) { PENDING, ACCEPTED, DECLINED -> raw; else -> NONE }
}

/** GET /chat/requests?cursor= */
data class ChatRequestPage(val items: List<ChatRoomSummary>, val nextCursor: String?) {
    companion object {
        fun from(raw: JSONObject): ChatRequestPage {
            val o = raw.unwrapData("items")
            return ChatRequestPage(
                o.optJSONArray("items")?.map(ChatRoomSummary::from).orEmpty(),
                o.stringOrNull("nextCursor")?.takeIf { it.isNotBlank() },
            )
        }
    }
}

/** POST /chat/messages/:id/forward → forwarded[{roomId, messageId}] */
data class ChatForwardResult(val forwarded: List<Pair<Int, Int>>) {
    companion object {
        fun from(raw: JSONObject): ChatForwardResult {
            val o = raw.unwrapData("forwarded")
            val arr = o.optJSONArray("forwarded")
            val list = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                arr!!.optJSONObject(i)?.let { it.optInt("roomId") to it.optInt("messageId") }
            }
            return ChatForwardResult(list)
        }
    }
}

/** POST /chat/style-dm 오류 코드(429·403). */
object StyleDmErrors {
    const val LIMIT = "STYLE_DM_LIMIT"
    const val BLOCKED = "STYLE_DM_BLOCKED"
}
