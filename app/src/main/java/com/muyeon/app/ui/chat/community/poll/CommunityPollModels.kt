package com.muyeon.app.ui.chat.community.poll

import com.muyeon.app.ui.chat.community.CommunityMember
import com.muyeon.app.ui.chat.community.lenientBool
import com.muyeon.app.ui.chat.community.lenientInt
import com.muyeon.app.ui.chat.community.lenientMap
import com.muyeon.app.ui.chat.community.lenientStr
import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-05 커뮤니티 방 투표 — 서버 PollView 모양(COMMUNITY_ROOM_CONTRACT "Polls").
 *  PACERA ChatPollKit(Models) 를 무용연 계약(question·kind TEXT/DATE/IMAGE·myOptionIds·canClose)에 맞춰 옮겼다.
 *  익명 규칙: 만든 사람·투표한 사람은 방 안 모습(memberView)만 — 회원 id·실명·사진은 오지 않는다.
 */
enum class CommunityPollKind { TEXT, DATE, IMAGE;

    companion object {
        /** 모르는 종류(새 서버)는 글 투표로 — 카드 하나 때문에 방이 깨지지 않게. */
        fun from(s: String?): CommunityPollKind = entries.firstOrNull { it.name == s?.uppercase() } ?: TEXT
    }
}

data class CommunityPollOption(
    val id: Int,
    val text: String = "",
    /** YYYY-MM-DD (날짜 투표) */
    val date: String? = null,
    val imageUrl: String? = null,
    val voteCount: Int = 0,
) {
    companion object {
        fun from(o: JSONObject): CommunityPollOption? {
            val id = o.lenientInt("id") ?: return null
            return CommunityPollOption(
                id = id,
                text = o.lenientStr("text").orEmpty(),
                date = o.lenientStr("date"),
                imageUrl = o.lenientStr("imageUrl"),
                voteCount = o.lenientInt("voteCount") ?: 0,
            )
        }
    }
}

data class CommunityPoll(
    val id: Int,
    val roomId: Int = 0,
    val messageId: Int? = null,
    val question: String = "",
    val kind: CommunityPollKind = CommunityPollKind.TEXT,
    val multiple: Boolean = false,
    val allowAdd: Boolean = false,
    val endsAt: String? = null,
    val closedAt: String? = null,
    val creator: CommunityMember? = null,
    val voterCount: Int = 0,
    /** 내 표 — 방송(poll-updated)에는 비어 온다(앱이 가진 값을 지킨다). */
    val myOptionIds: List<Int> = emptyList(),
    val canClose: Boolean = false,
    val options: List<CommunityPollOption> = emptyList(),
) {
    val closed: Boolean get() = closedAt != null
    val hasVoted: Boolean get() = myOptionIds.isNotEmpty()

    companion object {
        fun from(o: JSONObject): CommunityPoll? {
            val id = o.lenientInt("id") ?: return null
            val mine = o.optJSONArray("myOptionIds")
            return CommunityPoll(
                id = id,
                roomId = o.lenientInt("roomId") ?: 0,
                messageId = o.lenientInt("messageId"),
                question = o.lenientStr("question").orEmpty(),
                kind = CommunityPollKind.from(o.lenientStr("kind")),
                multiple = o.lenientBool("multiple") ?: false,
                allowAdd = o.lenientBool("allowAdd") ?: false,
                endsAt = o.lenientStr("endsAt"),
                closedAt = o.lenientStr("closedAt"),
                creator = o.optJSONObject("creator")?.let { CommunityMember.from(it) },
                voterCount = o.lenientInt("voterCount") ?: 0,
                myOptionIds = mine?.let { a -> (0 until a.length()).mapNotNull { i -> a.opt(i)?.toString()?.toDoubleOrNull()?.toInt() } }.orEmpty(),
                canClose = o.lenientBool("canClose") ?: false,
                options = o.optJSONArray("options").lenientMap(CommunityPollOption::from),
            )
        }
    }
}

/** GET /community-chats/:id/polls — 최근 것부터. */
data class CommunityPollPage(val items: List<CommunityPoll>, val nextCursor: String?) {
    companion object {
        fun from(o: JSONObject) = CommunityPollPage(
            items = o.optJSONArray("items").lenientMap(CommunityPoll::from),
            nextCursor = o.lenientStr("nextCursor")?.takeIf { it.isNotBlank() }
                ?: o.lenientInt("nextCursor")?.toString(),
        )
    }
}

/** 만들기 응답 { poll, message } — message 는 방에 붙일 POLL 메시지. */
data class CommunityPollCreated(val poll: CommunityPoll, val message: com.muyeon.app.ui.chat.community.CommunityMessage?)

/** 사진 항목 초안 — 올리는 중이면 remoteUrl 이 null. */
data class CommunityPollImageDraft(val key: String, val localUri: String?, val remoteUrl: String? = null, val failed: Boolean = false)

/**
 * 만들기 초안(PACERA PollDraft). 종류를 바꾸면 항목을 비운다(화면이 먼저 확인을 받는다).
 *  endAtMs 가 null 이면 마감 없음.
 */
data class CommunityPollDraft(
    val question: String = "",
    val kind: CommunityPollKind = CommunityPollKind.TEXT,
    val texts: List<String> = listOf("", ""),
    val dates: Set<String> = emptySet(),
    val images: List<CommunityPollImageDraft> = emptyList(),
    val multiple: Boolean = false,
    val allowAdd: Boolean = true,
    val endAtMs: Long? = null,
) {
    /** 지금 종류에 입력한 항목이 있나(종류 바꾸기 확인 여부). */
    val hasOptions: Boolean
        get() = when (kind) {
            CommunityPollKind.TEXT -> texts.any { it.isNotBlank() }
            CommunityPollKind.DATE -> dates.isNotEmpty()
            CommunityPollKind.IMAGE -> images.isNotEmpty()
        }

    fun changeKind(k: CommunityPollKind): CommunityPollDraft =
        if (k == kind) this else copy(kind = k, texts = listOf("", ""), dates = emptySet(), images = emptyList())

    /** 보낼 항목(빈 글·중복 제외). */
    val optionKeys: List<String>
        get() = when (kind) {
            CommunityPollKind.TEXT -> texts.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            CommunityPollKind.DATE -> dates.sorted()
            CommunityPollKind.IMAGE -> images.mapNotNull { it.remoteUrl }.distinct()
        }

    /** 보낼 수 있나 — 제목(100자 이하) + 항목 2~20개 + 올리는 중인 사진 없음 + 마감이 지금보다 뒤이고 31일 안. */
    fun isReady(nowMs: Long): Boolean {
        val q = question.trim()
        if (q.isEmpty() || q.length > CommunityPollRules.QUESTION_MAX) return false
        val n = optionKeys.size
        if (n < CommunityPollRules.OPTIONS_MIN || n > CommunityPollRules.OPTIONS_MAX) return false
        if (kind == CommunityPollKind.IMAGE && images.any { it.remoteUrl == null }) return false
        val end = endAtMs
        return end == null || (end > nowMs && end <= nowMs + CommunityPollRules.END_MAX_DAYS * 86_400_000L)
    }

    /** POST /community-chats/:id/polls 본문. */
    fun requestJson(isoOf: (Long) -> String): JSONObject {
        val opts = JSONArray()
        optionKeys.forEach { v ->
            opts.put(
                when (kind) {
                    CommunityPollKind.TEXT -> JSONObject().put("text", v)
                    CommunityPollKind.DATE -> JSONObject().put("date", v)
                    CommunityPollKind.IMAGE -> JSONObject().put("imageUrl", v)
                },
            )
        }
        return JSONObject()
            .put("question", question.trim())
            .put("kind", kind.name)
            .put("options", opts)
            .put("multiple", multiple)
            .put("allowAdd", allowAdd)
            .apply { endAtMs?.let { put("endsAt", isoOf(it)) } }
    }
}
