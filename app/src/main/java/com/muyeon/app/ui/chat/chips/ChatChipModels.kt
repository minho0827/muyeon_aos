package com.muyeon.app.ui.chat.chips

import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-19 채팅방 AI 추천 칩 다시 만들기(기획안 5절 시안 · 6절 서버 구조).
 *   칩은 서버가 글 저장 때 미리 계산해 둔다 — 앱은 따로 묻지 않고 방 정보(hints) · 소켓 'chat:hints' 로 받기만 한다.
 *   옛 서버(방 정보에 hints 칸 자체가 없음)만 예전 POST /assistant/chat-replies 로 한 번 묻는다.
 */

/** 칩 종류 — 글 칩(누르면 입력창에 채움) / 기능 칩(그 기능을 기존 경로로 연다). */
enum class ChatChipKind { TEXT, ACTION }

/** 기능 칩이 여는 기능 — 앱에 이미 있는 기능만. 모르는 코드는 버린다(옛 앱이 새 기능 칩을 받아도 안전). */
enum class ChatChipAction(val code: String) {
    LESSON_PROPOSAL("LESSON_PROPOSAL"),
    RESUME("RESUME");

    companion object {
        fun of(code: String?): ChatChipAction? = entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

/**
 * [이력서] 기능 칩의 열기 정보(서버 params) — 지원자 이력서 보기(ResumeActivity.startApplicant)에 쓴다.
 *  공고 번호 · 지원 번호가 다 있어야 그 화면을 연다(없으면 상대 프로필).
 */
data class ChatChipParams(
    val postingId: Int? = null,
    val applicationId: Int? = null,
    val applicantId: Int? = null,
    val resumeId: Int? = null,
) {
    companion object {
        fun from(o: JSONObject?): ChatChipParams? = o?.let {
            ChatChipParams(it.int("postingId") ?: it.int("jobId"), it.int("applicationId"), it.int("applicantId"), it.int("resumeId"))
        }
    }
}

/**
 * 칩 하나(계약: muyeon-backend docs/plans/chat-ai-chips-api.md 1절).
 * @param id 서버 칩 번호 — 누름 기록(POST /assistant/chat-chips/tap)에 그대로. 옛 응답은 null.
 * @param text 글 칩은 입력창에 채울 글, 기능 칩은 서버가 준 이름(비면 앱의 기존 이름).
 * @param primary 1순위 글 칩(주황 테두리). 서버가 안 주면(옛 응답) 줄의 첫 글 칩.
 * @param intent 옛 chat-replies 의 종류(옛 서버 사용 기록용).
 */
data class ChatChip(
    val kind: ChatChipKind,
    val text: String,
    val action: ChatChipAction? = null,
    val intent: String? = null,
    val id: String? = null,
    val primary: Boolean? = null,
    val params: ChatChipParams? = null,
) {
    /** 같은 줄 안에서 칩을 구별하는 값(Compose key). */
    val key: String get() = id ?: if (kind == ChatChipKind.ACTION) "a:" + action?.code else "t:$text"

    companion object {
        /** 항목은 문자열 또는 {text, kind|type, action, intent}. 기능 코드를 모르거나 글이 비면 null. */
        fun from(any: Any?, fallbackIntent: String?): ChatChip? = when (any) {
            is String -> any.trim().takeIf { it.isNotEmpty() && it != "null" }?.let { ChatChip(ChatChipKind.TEXT, it, intent = fallbackIntent) }
            is JSONObject -> {
                val kindRaw = (any.str("kind") ?: any.str("type"))?.lowercase()
                val action = ChatChipAction.of(any.str("action"))
                val isAction = kindRaw in ACTION_KINDS || (kindRaw == null && action != null)
                val intent = any.str("intent") ?: fallbackIntent
                val id = any.str("id")
                val primary = if (any.has("primary") && !any.isNull("primary")) any.optBoolean("primary") else null
                if (isAction) {
                    action?.let { ChatChip(ChatChipKind.ACTION, any.str("text") ?: "", it, intent, id, false, ChatChipParams.from(any.optJSONObject("params"))) }
                } else {
                    any.str("text")?.let { ChatChip(ChatChipKind.TEXT, it, intent = intent, id = id, primary = primary) }
                }
            }
            else -> null
        }

        private val ACTION_KINDS = setOf("action", "feature", "function")
    }
}

/**
 * 서버가 미리 만들어 둔 칩(방 정보의 hints · 소켓 chat:hints · 옛 chat-replies 응답).
 * @param enabled false 면 칩 없음(옛 응답 enabled · 칩 없는 방 표시 칸).
 * @param lastMessageId 이 칩을 계산한 기준 글 번호 — 이미 받은 것보다 작으면 옛 칩이라 버린다.
 */
data class ChatHints(
    val chips: List<ChatChip>,
    val enabled: Boolean = true,
    val stage: String? = null,
    val lastMessageId: Int? = null,
    val intent: String? = null,
) {
    companion object {
        val EMPTY = ChatHints(emptyList(), enabled = false)

        /** {enabled, stage, lastMessageId, intent, chips:[...]} — 옛 응답의 replies:[{text}] 도 받는다. */
        fun from(o: JSONObject?): ChatHints? {
            o ?: return null
            val intent = o.str("intent")
            val arr: JSONArray? = o.optJSONArray("chips") ?: o.optJSONArray("replies")
            val chips = arr?.let { a -> (0 until a.length()).mapNotNull { ChatChip.from(a.opt(it), intent) } }.orEmpty()
            return ChatHints(
                chips = chips,
                enabled = listOf("enabled", "chipsRoom", "available").none { k -> o.has(k) && !o.isNull(k) && !o.optBoolean(k, true) } &&
                    !(o.has("noChips") && o.optBoolean("noChips", false)),
                stage = o.str("stage"),
                lastMessageId = if (o.has("lastMessageId") && !o.isNull("lastMessageId")) o.optInt("lastMessageId") else null,
                intent = intent,
            )
        }
    }
}

/** 칩 줄 상태 — 하나의 UiState. 줄은 늘 자리를 차지하고, [Content] 일 때만 보인다(그 밖은 투명). */
sealed interface ChatChipsUiState {
    data object Loading : ChatChipsUiState
    data object Empty : ChatChipsUiState
    data object Error : ChatChipsUiState
    data class Content(val chips: List<ChatChip>) : ChatChipsUiState
}

/** 칩 줄 규칙 — 화면 · 시험이 같이 쓰는 순수 함수. */
object ChatChipRules {
    const val MAX_TEXT_CHIPS = 3

    /**
     * 한 줄에 보일 칩 — 서버 순서 그대로, 글 칩 최대 3개 + 쓸 수 있는 기능 칩 1개.
     *  [allowed] 에 없는 기능(꺼짐 · 이 유형이 못 씀)은 뺀다.
     */
    fun line(chips: List<ChatChip>, allowed: Set<ChatChipAction>): List<ChatChip> {
        var texts = 0
        var action = false
        return chips.filter { c ->
            when (c.kind) {
                ChatChipKind.TEXT -> (texts < MAX_TEXT_CHIPS).also { if (it) texts++ }
                ChatChipKind.ACTION -> (!action && c.action != null && c.action in allowed).also { if (it) action = true }
            }
        }.distinctBy { it.key }
    }

    /** 1순위 표시(주황 테두리) — 서버 primary 가 있으면 그것, 없으면(옛 응답) 줄의 첫 글 칩. */
    fun firstTextKey(line: List<ChatChip>): String? {
        val texts = line.filter { it.kind == ChatChipKind.TEXT }
        return if (texts.any { it.primary != null }) texts.firstOrNull { it.primary == true }?.key else texts.firstOrNull()?.key
    }

    /**
     * 칩 줄 자리를 둘 방인가 — 새 서버는 방 정보 hints 가 있는 방만(null = 칩이 생길 수 없는 방 · 스위치 꺼짐).
     *  옛 서버(hints 칸 없음)는 예전처럼 레슨 주는 쪽(myRole=pro)만. 빠른 답변이 있는 방도 그 줄 자리가 필요하다.
     */
    fun slotReserved(hintsSupported: Boolean?, hints: ChatHints?, myRole: String?, hasQuickReplies: Boolean): Boolean = when {
        hasQuickReplies -> true
        hintsSupported == null -> false
        hintsSupported -> hints != null && hints.enabled
        else -> myRole == "pro"
    }

    /**
     * 칩 줄이 보이나 — 칩이 있고, 입력창이 비고, 고치는 중이 아니고, 마지막 글이 상대 글일 때만(시안 E: 내가 마지막이면 칩 없음).
     */
    fun visible(state: ChatChipsUiState, inputEmpty: Boolean, editing: Boolean, lastIsMine: Boolean?): Boolean =
        state is ChatChipsUiState.Content && state.chips.isNotEmpty() && inputEmpty && !editing && lastIsMine == false
}

private fun JSONObject.str(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).trim().takeIf { it.isNotEmpty() && it != "null" } else null

private fun JSONObject.int(key: String): Int? =
    if (has(key) && !isNull(key)) (opt(key) as? Number)?.toInt() ?: optString(key).toIntOrNull() else null
