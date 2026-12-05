package com.muyeon.app.ui.chat.community

import org.json.JSONObject

/**
 * ★ 2026-12-05 커뮤니티 방 PACERA 옮기기 — 답장 원문 · 사진 모아보기 · 링크 모아보기 응답 모양.
 *  서버 계약: scratchpad COMMUNITY_ROOM_CONTRACT.md. 모양이 조금 틀려도 그 줄만 빼고 나머지를 살린다.
 */

/** 첨부 한도 — 서버 COMMUNITY_IMAGE_INVALID(10장 넘음)와 같은 수. */
object CommunityAttach {
    const val MAX_IMAGES = 10
}

/** 답장 원문(서버 replyTo { id, senderName, content, type, imageUrl }). */
data class CommunityReplyRef(
    val id: Int,
    val senderName: String? = null,
    val content: String? = null,
    val type: String? = null,
    val imageUrl: String? = null,
) {
    /** 인용 상자의 첫 사진(사진 답장). */
    val firstImage: String? get() = imageUrl?.split(',')?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

    companion object {
        /** id 가 빠져도 인용은 보인다(누르기만 꺼짐 — id 0). 아무 값도 없으면 null. */
        fun from(o: JSONObject): CommunityReplyRef? {
            if (o.length() == 0) return null
            return CommunityReplyRef(
                id = o.lenientInt("id") ?: 0,
                senderName = o.lenientStr("senderName"),
                content = o.lenientStr("content"),
                type = o.lenientStr("type"),
                imageUrl = o.lenientStr("imageUrl"),
            )
        }

        /** 내가 고른 원문으로 만든 인용(보내는 중 말풍선용 — 서버 저장본이 오면 그것으로 바뀐다). */
        fun of(m: CommunityMessage): CommunityReplyRef = CommunityReplyRef(
            id = m.id, senderName = m.sender?.name, content = m.content, type = m.type, imageUrl = m.imageUrl,
        )
    }
}

/** 사진 모아보기 한 칸 묶음(메시지 하나). 보낸 사람은 오지 않는다. */
data class CommunityMediaItem(val messageId: Int, val type: String, val urls: List<String>, val createdAt: String?) {
    companion object {
        fun from(o: JSONObject): CommunityMediaItem? {
            val id = o.lenientInt("messageId") ?: return null
            val arr = o.optJSONArray("urls")
            val urls = if (arr != null) (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { u -> u.isNotEmpty() && u != "null" } }
            else o.lenientStr("urls")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
            if (urls.isEmpty()) return null
            return CommunityMediaItem(id, o.lenientStr("type") ?: "IMAGE", urls, o.lenientStr("createdAt") ?: o.lenientStr("sentAt"))
        }
    }
}

/** GET /community-chats/:id/media — 최근 것부터. total = 사진 수. */
data class CommunityMediaPage(val items: List<CommunityMediaItem>, val total: Int?, val hasOlder: Boolean, val nextBefore: Int?) {
    companion object {
        fun from(o: JSONObject): CommunityMediaPage {
            val items = o.optJSONArray("items").lenientMap(CommunityMediaItem::from)
            return CommunityMediaPage(
                items = items,
                total = o.lenientInt("total"),
                hasOlder = o.lenientBool("hasOlder") ?: false,
                nextBefore = o.lenientInt("nextBefore") ?: items.minOfOrNull { it.messageId },
            )
        }
    }
}

/** 사진 한 장(격자 한 칸) — 같은 메시지의 사진 묶음과 그 안 번호(뷰어가 그 묶음을 넘겨 본다). */
data class CommunityPhoto(val messageId: Int, val url: String, val messageUrls: List<String>, val indexInMessage: Int) {
    val key: String get() = "$messageId-$indexInMessage"

    companion object {
        /** 메시지 묶음 → 칸(최근 것부터 — 묶음 안 순서는 그대로). */
        fun flatten(items: List<CommunityMediaItem>): List<CommunityPhoto> = items.flatMap { item ->
            item.urls.mapIndexed { i, u -> CommunityPhoto(item.messageId, u, item.urls, i) }
        }
    }
}

/** 링크 한 줄(GET /community-chats/:id/links). sender 는 방 안 모습. */
data class CommunityLinkItem(val url: String, val messageId: Int, val seq: Int?, val sender: CommunityMember?, val createdAt: String?) {
    companion object {
        fun from(o: JSONObject): CommunityLinkItem? {
            val url = o.lenientStr("url")?.takeIf { it.isNotBlank() } ?: return null
            return CommunityLinkItem(
                url = url,
                messageId = o.lenientInt("messageId") ?: 0,
                seq = o.lenientInt("seq"),
                sender = o.optJSONObject("sender")?.let { CommunityMember.from(it) },
                createdAt = o.lenientStr("createdAt"),
            )
        }
    }
}

data class CommunityLinkPage(val items: List<CommunityLinkItem>, val hasMore: Boolean, val nextBeforeSeq: Int?) {
    companion object {
        fun from(o: JSONObject): CommunityLinkPage = CommunityLinkPage(
            items = o.optJSONArray("items").lenientMap(CommunityLinkItem::from),
            hasMore = o.lenientBool("hasMore") ?: false,
            nextBeforeSeq = o.lenientInt("nextBeforeSeq"),
        )
    }
}

/** 목록 화면 하나의 상태(로딩·내용·빈 화면·오류) — 사진·링크·투표 목록이 같이 쓴다. */
sealed interface CommunityListUiState<out T> {
    data object Loading : CommunityListUiState<Nothing>
    data class Content<T>(val items: List<T>) : CommunityListUiState<T>
    data object Empty : CommunityListUiState<Nothing>
    data class Error(val error: CommunityError) : CommunityListUiState<Nothing>
}
