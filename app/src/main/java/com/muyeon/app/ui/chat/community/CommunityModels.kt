package com.muyeon.app.ui.chat.community

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.app.ui.chat.community.poll.CommunityPoll
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-04 무용 커뮤니티 오픈채팅 — 서버 /community-chats 응답 모양(muyeon-backend community-chat.service.ts).
 *  iOS `CommunityModels.swift` 이식.
 *   - 익명 참여자는 회원 id·사진·실명이 오지 않는다(memberId 만). 내 글 판단은 sender.memberId == me.memberId.
 *   - 메시지 sender 는 방 안 모습(memberView)이라 1:1 ChatMessage 로 읽히지 않는다 → [CommunityMessage].
 *   - 모양이 조금 틀려도 목록 전체가 깨지지 않게 너그럽게 읽는다(한 줄이 깨지면 그 줄만 뺀다).
 */

/** 방 주제 — 서버 COMMUNITY_TOPICS 와 같은 값. */
enum class CommunityTopic(@StringRes val title: Int) {
    BALLET(R.string.community_topic_ballet),
    KOREAN(R.string.community_topic_korean),
    CONTEMPORARY(R.string.community_topic_contemporary),
    STREET(R.string.community_topic_street),
    PILATES(R.string.community_topic_pilates),
    EXAM(R.string.community_topic_exam),
    CONTEST(R.string.community_topic_contest),
    STAGE(R.string.community_topic_stage),
    FREE(R.string.community_topic_free);

    companion object {
        fun from(s: String?): CommunityTopic = entries.firstOrNull { it.name == s?.uppercase() } ?: FREE
    }
}

/** 내가 고른 입장 모습. */
enum class CommunityDisplayMode { ANON, PROFILE }

/** 방이 허용하는 입장 방식(ANON·PROFILE·BOTH). */
enum class CommunityEntryMode(@StringRes val title: Int) {
    BOTH(R.string.community_entry_both),
    ANON(R.string.community_entry_anon),
    PROFILE(R.string.community_entry_profile);

    fun allows(display: CommunityDisplayMode): Boolean = this == BOTH || name == display.name

    /** 고를 수 있는 모습 — 익명 먼저. */
    val displayModes: List<CommunityDisplayMode> get() = CommunityDisplayMode.entries.filter { allows(it) }

    companion object {
        fun from(s: String?): CommunityEntryMode = entries.firstOrNull { it.name == s?.uppercase() } ?: BOTH
    }
}

/** 서버 ANON_AVATARS(c1~c8) — 그림은 res/drawable-*dpi/anon_c1..8. */
object CommunityAvatarKey {
    val all = listOf("c1", "c2", "c3", "c4", "c5", "c6", "c7", "c8")

    fun normalized(key: String?): String = if (key in all) key!! else "c1"

    fun random(): String = all.random()
}

// ───────── 너그러운 읽기 도우미 ─────────

/** 숫자·숫자 글자 모두 정수로. 없거나 null 이면 null. */
internal fun JSONObject.lenientInt(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    return when (val v = opt(key)) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: v.trim().toDoubleOrNull()?.toInt()
        else -> null
    }
}

/** 글자만. 없거나 null·"null" 이면 null. */
internal fun JSONObject.lenientStr(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val v = opt(key)
    return (v as? String)?.takeIf { it != "null" }
}

/** true/false · 1/0 · "true"/"1" 모두. */
internal fun JSONObject.lenientBool(key: String): Boolean? {
    if (!has(key) || isNull(key)) return null
    return when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> when (v.lowercase()) { "true", "1" -> true; "false", "0" -> false; else -> null }
        else -> null
    }
}

/** 배열 안 한 줄이 깨져도 나머지를 살린다. */
internal fun <T> JSONArray?.lenientMap(parse: (JSONObject) -> T?): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i -> optJSONObject(i)?.let { runCatching { parse(it) }.getOrNull() } }
}

// ───────── 방 카드(내 방·둘러보기·커버) ─────────

data class CommunityRoomCard(
    val roomId: Int,
    val name: String,
    val intro: String? = null,
    val topic: CommunityTopic = CommunityTopic.FREE,
    val coverUrl: String? = null,
    val memberCount: Int = 1,
    val maxMembers: Int = 100,
    val entryMode: CommunityEntryMode = CommunityEntryMode.BOTH,
    val lastMessage: String? = null,
    val lastMessageAt: String? = null,
    val joined: Boolean = false,
    val kicked: Boolean = false,
    // 내 방에서만
    val unreadCount: Int = 0,
    val muted: Boolean = false,
    val lastSeq: Int = 0,
    // 커버에서만
    val owner: CommunityMember? = null,
    /** 들어갈 수 없는 이유(CLOSED·KICKED·FULL). null 이면 들어갈 수 있다. */
    val blockedReason: String? = null,
) {
    val isFull: Boolean get() = maxMembers > 0 && memberCount >= maxMembers

    companion object {
        /** roomId 가 없거나 0 이하면 null(그 줄만 뺀다). */
        fun from(o: JSONObject): CommunityRoomCard? {
            val id = o.lenientInt("roomId")?.takeIf { it > 0 } ?: return null
            return CommunityRoomCard(
                roomId = id,
                name = o.lenientStr("name").orEmpty(),
                intro = o.lenientStr("intro"),
                topic = CommunityTopic.from(o.lenientStr("topic")),
                coverUrl = o.lenientStr("coverUrl"),
                memberCount = o.lenientInt("memberCount") ?: 0,
                maxMembers = o.lenientInt("maxMembers") ?: 0,
                entryMode = CommunityEntryMode.from(o.lenientStr("entryMode")),
                lastMessage = o.lenientStr("lastMessage"),
                lastMessageAt = o.lenientStr("lastMessageAt"),
                joined = o.lenientBool("joined") ?: false,
                kicked = o.lenientBool("kicked") ?: false,
                unreadCount = o.lenientInt("unreadCount") ?: 0,
                muted = o.lenientBool("muted") ?: false,
                lastSeq = o.lenientInt("lastSeq") ?: 0,
                owner = o.optJSONObject("owner")?.let { CommunityMember.from(it) },
                blockedReason = o.lenientStr("blockedReason"),
            )
        }
    }
}

/**
 * 방 안에서 보이는 사람(서버 memberView). 익명이면 userId·profileImage 가 null.
 *  이름이 비어 오면 화면이 '알 수 없음'(community_unknown_member)으로 보인다.
 */
data class CommunityMember(
    val memberId: Int,
    val name: String,
    val isAnon: Boolean = true,
    val avatar: String? = "c1",
    val isOwner: Boolean = false,
    val isMe: Boolean = false,
    val role: String = if (isOwner) "OWNER" else "MEMBER",
    val profileImage: String? = null,
    val userId: Int? = null,
) {
    companion object {
        fun from(o: JSONObject): CommunityMember {
            val role = o.lenientStr("role") ?: "MEMBER"
            return CommunityMember(
                memberId = o.lenientInt("memberId") ?: 0,
                role = role,
                isOwner = o.lenientBool("isOwner") ?: (role == "OWNER"),
                isMe = o.lenientBool("isMe") ?: false,
                isAnon = o.lenientBool("isAnon") ?: true,
                name = o.lenientStr("name").orEmpty(),
                avatar = o.lenientStr("avatar"),
                profileImage = o.lenientStr("profileImage"),
                userId = o.lenientInt("userId"),
            )
        }
    }
}

/** 방 화면 정보(GET /community-chats/:id/room). me 가 없으면 읽지 못한 것으로 본다. */
data class CommunityRoomState(
    val roomId: Int,
    val name: String,
    val intro: String?,
    val topic: CommunityTopic,
    val coverUrl: String?,
    val memberCount: Int,
    val maxMembers: Int,
    val entryMode: CommunityEntryMode,
    val lastSeq: Int,
    val me: CommunityMember,
    val notice: CommunityMessage?,
    /** ★ 12-05 방장(서버가 아직 안 주면 null). */
    val owner: CommunityMember? = null,
    /** ★ 12-05 방을 만든 때(ISO) — 서랍 맨 아래 "…에 만든 방이에요". */
    val createdAt: String? = null,
    /** ★ 12-05 이 순번까지는 안 보인다(입장 경계). 들어온 뒤 afterSeq 로 채우는 기준. */
    val visibleFromSeq: Int? = null,
    /** ★ 12-05 참여자별 마지막 읽은 순번(memberId → seq) — 읽음 숫자 시작값. 서버가 안 주면 비어 숫자를 보이지 않는다. */
    val reads: Map<Int, Int> = emptyMap(),
) {
    val amOwner: Boolean get() = me.isOwner

    companion object {
        fun from(o: JSONObject): CommunityRoomState? {
            val me = o.optJSONObject("me")?.let { CommunityMember.from(it) } ?: return null
            return CommunityRoomState(
                roomId = o.lenientInt("roomId") ?: 0,
                name = o.lenientStr("name").orEmpty(),
                intro = o.lenientStr("intro"),
                topic = CommunityTopic.from(o.lenientStr("topic")),
                coverUrl = o.lenientStr("coverUrl"),
                memberCount = o.lenientInt("memberCount") ?: 0,
                maxMembers = o.lenientInt("maxMembers") ?: 0,
                entryMode = CommunityEntryMode.from(o.lenientStr("entryMode")),
                lastSeq = o.lenientInt("lastSeq") ?: 0,
                me = me,
                notice = o.optJSONObject("notice")?.let { CommunityMessage.from(it) },
                owner = o.optJSONObject("owner")?.let { CommunityMember.from(it) },
                createdAt = o.lenientStr("createdAt"),
                visibleFromSeq = o.optJSONObject("me")?.lenientInt("visibleFromSeq") ?: o.lenientInt("visibleFromSeq"),
                reads = o.optJSONArray("reads").lenientMap { r ->
                    val mid = r.lenientInt("memberId") ?: return@lenientMap null
                    mid to (r.lenientInt("seq") ?: 0)
                }.toMap(),
            )
        }
    }
}

/** 커뮤니티 방 메시지 — 보낸 사람이 방 안 모습(sender = memberView). SYSTEM 은 sender 가 없다. */
data class CommunityMessage(
    val id: Int,
    val roomId: Int,
    val type: String = "TEXT",
    val content: String = "",
    val imageUrl: String? = null,
    val createdAt: String? = null,
    val seq: Int? = null,
    val clientMsgId: String? = null,
    val sender: CommunityMember? = null,
    val deleted: Boolean = false,
    val hidden: Boolean = false,
    /** 내가 차단한(또는 나를 차단한) 사람의 글 — 서버가 내용을 비운다. */
    val blocked: Boolean = false,
    /** ★ 12-05 답장 원문(서버 replyTo). */
    val replyTo: CommunityReplyRef? = null,
    /** ★ 12-05 반응 칩 — 수와 내 것만(누가 눌렀는지는 오지 않는다). */
    val reactions: List<com.muyeon.app.ui.chat.ChatReaction> = emptyList(),
    /** ★ 12-05 투표 메시지(type POLL)의 투표. */
    val poll: CommunityPoll? = null,
    /** ★ 12-05 보내는 중 사진 말풍선의 내 기기 사진(content Uri 글자). 저장되면 비어 있다. */
    val localUris: List<String> = emptyList(),
) {
    val isSystem: Boolean get() = type == "SYSTEM"
    val isImage: Boolean get() = type == "IMAGE"
    val isPoll: Boolean get() = type == "POLL"

    /** IMAGE 의 쉼표 주소(최대 10장). */
    val imageUrls: List<String>
        get() = imageUrl.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(CommunityAttach.MAX_IMAGES)

    val replyName: String? get() = replyTo?.senderName
    val replyContent: String? get() = replyTo?.content

    /** 보내는 중·실패(서버 저장 전) 말풍선 — 음수 id. */
    val isPending: Boolean get() = id < 0

    companion object {
        /** id 가 없으면 null(그 줄만 뺀다). */
        fun from(o: JSONObject): CommunityMessage? {
            val id = o.lenientInt("id") ?: return null
            val type = o.lenientStr("type") ?: "TEXT"
            val reply = o.optJSONObject("replyTo")
            return CommunityMessage(
                id = id,
                roomId = o.lenientInt("roomId") ?: 0,
                type = type,
                content = o.lenientStr("content").orEmpty(),
                imageUrl = o.lenientStr("imageUrl"),
                createdAt = o.lenientStr("createdAt"),
                seq = o.lenientInt("seq"),
                clientMsgId = o.lenientStr("clientMsgId"),
                sender = if (type == "SYSTEM") null else o.optJSONObject("sender")?.let { CommunityMember.from(it) },
                deleted = o.lenientStr("deletedAt") != null,
                hidden = o.lenientBool("hidden") ?: false,
                blocked = o.lenientBool("blocked") ?: false,
                replyTo = reply?.let { CommunityReplyRef.from(it) },
                reactions = o.optJSONArray("reactions").lenientMap { r ->
                    com.muyeon.app.ui.chat.ChatReaction.from(r).takeIf { it.emoji.isNotEmpty() && it.count > 0 }
                },
                poll = o.optJSONObject("poll")?.let { CommunityPoll.from(it) },
            )
        }

        /** 낙관적 전송 말풍선(서버 응답 전). 사진이면 type IMAGE + 내 기기 사진. */
        fun pending(
            pendingId: Int, roomId: Int, content: String, me: CommunityMember, clientMsgId: String, nowIso: String,
            type: String = "TEXT", localUris: List<String> = emptyList(), replyTo: CommunityReplyRef? = null,
        ) = CommunityMessage(
            id = pendingId, roomId = roomId, type = type, content = content, createdAt = nowIso,
            clientMsgId = clientMsgId, sender = me, localUris = localUris, replyTo = replyTo,
        )

        /** 보이는 순서 — 순번, 순번이 없으면 보내는 중(음수 id)은 맨 아래. */
        val displayOrder: Comparator<CommunityMessage> = Comparator { a, b ->
            val sa = a.seq
            val sb = b.seq
            when {
                sa != null && sb != null && sa != sb -> sa.compareTo(sb)
                (a.id < 0) != (b.id < 0) -> if (a.id < 0) 1 else -1
                else -> kotlin.math.abs(a.id).compareTo(kotlin.math.abs(b.id))
            }
        }
    }
}

/** 커서 목록 한 쪽(둘러보기·참여자). total = 전체 수(참여자, 12-05 서버부터 — 없으면 null). */
data class CommunityPage<T>(val items: List<T>, val hasMore: Boolean, val nextCursor: String?, val total: Int? = null) {
    companion object {
        fun <T> from(o: JSONObject, parse: (JSONObject) -> T?): CommunityPage<T> = CommunityPage(
            items = o.optJSONArray("items").lenientMap(parse),
            hasMore = o.lenientBool("hasMore") ?: false,
            nextCursor = o.lenientStr("nextCursor")?.takeIf { it.isNotBlank() },
            total = o.lenientInt("total"),
        )
    }
}

/** GET /community-chats/mine. */
data class CommunityMine(val items: List<CommunityRoomCard>, val unreadTotal: Int) {
    companion object {
        fun from(o: JSONObject) = CommunityMine(
            items = o.optJSONArray("items").lenientMap(CommunityRoomCard::from),
            unreadTotal = o.lenientInt("unreadTotal") ?: 0,
        )
    }
}

/** GET /chat/rooms/:id/messages(순번 방식) — 오름차순. */
data class CommunityMessagePage(val messages: List<CommunityMessage>, val hasMore: Boolean, val lastSeq: Int) {
    companion object {
        fun from(o: JSONObject) = CommunityMessagePage(
            messages = o.optJSONArray("messages").lenientMap(CommunityMessage::from),
            hasMore = o.lenientBool("hasMore") ?: false,
            lastSeq = o.lenientInt("lastSeq") ?: 0,
        )
    }
}

/**
 * 채팅 목록 신호 community-room-updated — 새 메시지 묶음 {roomId,lastMessage,lastMessageAt,lastSeq,unreadDelta}
 *  또는 읽음 {roomId, unreadCount:0}(절대값).
 */
data class CommunityRoomUpdate(
    val roomId: Int,
    val lastMessage: String? = null,
    val lastMessageAt: String? = null,
    val lastSeq: Int? = null,
    val unreadDelta: Int? = null,
    val unreadCount: Int? = null,
) {
    companion object {
        fun from(o: JSONObject): CommunityRoomUpdate? {
            val rid = o.lenientInt("roomId")?.takeIf { it > 0 } ?: return null
            return CommunityRoomUpdate(
                roomId = rid,
                lastMessage = o.lenientStr("lastMessage"),
                lastMessageAt = o.lenientStr("lastMessageAt"),
                lastSeq = o.lenientInt("lastSeq"),
                unreadDelta = o.lenientInt("unreadDelta"),
                unreadCount = o.lenientInt("unreadCount"),
            )
        }
    }
}

/** 화면 상태 하나(규칙: 로딩·내용·빈 화면·오류+다시 시도). */
sealed interface CommunityUiState {
    data object Loading : CommunityUiState
    data object Content : CommunityUiState
    data object Empty : CommunityUiState
    data class Error(val error: CommunityError) : CommunityUiState
}

/**
 * 서버가 돌려준 거절(code) + 화면에 그대로 보일 서버 문구(있을 때만).
 *  알려진 사유·5xx·알 수 없는 응답은 serverMessage 가 null — 화면이 앱 문구([textRes])를 쓴다.
 */
class CommunityError(val code: String, val serverMessage: String? = null) : Exception(serverMessage ?: code) {
    companion object {
        const val FULL = "COMMUNITY_FULL"
        const val KICKED = "COMMUNITY_KICKED"
        const val CLOSED = "COMMUNITY_CLOSED"
        const val NOT_FOUND = "COMMUNITY_NOT_FOUND"
        const val NOT_MEMBER = "COMMUNITY_NOT_MEMBER"
        const val NETWORK = "NETWORK"
        // ★ 12-05 사진·투표·고치기 거절(서버 CONTRACT_DELTAS) — 사유마다 앱 문구.
        const val IMAGE_INVALID = "COMMUNITY_IMAGE_INVALID"
        const val POLL_INVALID = "COMMUNITY_POLL_INVALID"
        const val POLL_IMAGE_INVALID = "COMMUNITY_POLL_IMAGE_INVALID"
        const val POLL_VOTE_INVALID = "COMMUNITY_POLL_VOTE_INVALID"
        const val POLL_CLOSED = "COMMUNITY_POLL_CLOSED"
        const val POLL_ADD_NOT_ALLOWED = "COMMUNITY_POLL_ADD_NOT_ALLOWED"
        const val POLL_OPTION_DUPLICATE = "COMMUNITY_POLL_OPTION_DUPLICATE"
        const val POLL_CLOSE_FORBIDDEN = "COMMUNITY_POLL_CLOSE_FORBIDDEN"
        const val POLL_NOT_FOUND = "COMMUNITY_POLL_NOT_FOUND"
        const val EDIT_NOT_ALLOWED = "COMMUNITY_EDIT_NOT_ALLOWED"
        val KNOWN = setOf(
            FULL, KICKED, CLOSED, NOT_FOUND, NOT_MEMBER, IMAGE_INVALID,
            POLL_INVALID, POLL_IMAGE_INVALID, POLL_VOTE_INVALID, POLL_CLOSED, POLL_ADD_NOT_ALLOWED,
            POLL_OPTION_DUPLICATE, POLL_CLOSE_FORBIDDEN, POLL_NOT_FOUND, EDIT_NOT_ALLOWED,
        )

        /** 비2xx 응답 → 거절. 알려진 사유는 앱 문구로(서버 문구가 바뀌어도 화면이 같게), 4xx 그 밖은 서버 문구, 5xx 는 연결 실패. */
        fun from(status: Int, body: String?): CommunityError {
            val o = runCatching { JSONObject(body ?: "") }.getOrNull()
            val code = o?.let { it.lenientStr("code") ?: it.optJSONObject("data")?.lenientStr("code") } ?: "HTTP_$status"
            val message = o?.let { j ->
                j.optJSONArray("message")?.let { arr -> arr.optString(0).takeIf { it.isNotBlank() } }
                    ?: j.lenientStr("message")
                    ?: j.optJSONObject("message")?.lenientStr("message")
            }
            val show = message?.takeIf { status in 400..499 && code !in KNOWN && it.isNotBlank() }
            return CommunityError(code, show)
        }

        /** 사유 코드 → 화면 문구. */
        @StringRes
        fun textRes(code: String?): Int = when (code) {
            FULL, "FULL" -> R.string.community_err_full
            KICKED, "KICKED" -> R.string.community_err_kicked
            CLOSED, "CLOSED", NOT_FOUND -> R.string.community_err_closed
            NOT_MEMBER, "NOT_MEMBER" -> R.string.community_err_not_member
            "RATE_LIMITED" -> R.string.community_err_rate
            "SEND_FAILED" -> R.string.community_err_send
            IMAGE_INVALID -> R.string.community_err_image_invalid
            POLL_INVALID -> R.string.community_err_poll_invalid
            POLL_IMAGE_INVALID -> R.string.community_err_poll_image_invalid
            POLL_VOTE_INVALID -> R.string.community_err_poll_vote_invalid
            POLL_CLOSED -> R.string.community_err_poll_closed
            POLL_ADD_NOT_ALLOWED -> R.string.community_err_poll_add_not_allowed
            POLL_OPTION_DUPLICATE -> R.string.community_err_poll_option_duplicate
            POLL_CLOSE_FORBIDDEN -> R.string.community_err_poll_close_forbidden
            POLL_NOT_FOUND -> R.string.community_err_poll_not_found
            EDIT_NOT_ALLOWED -> R.string.community_err_edit_not_allowed
            else -> R.string.community_err_network
        }
    }
}

/** Throwable → 거절(모르는 예외는 연결 실패). */
fun Throwable.asCommunityError(): CommunityError = this as? CommunityError ?: CommunityError(CommunityError.NETWORK)
