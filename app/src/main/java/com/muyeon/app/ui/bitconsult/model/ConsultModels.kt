package com.muyeon.app.ui.bitconsult.model

import androidx.compose.runtime.Immutable
import com.muyeon.app.ui.bit.character.BitMood

/*
 * ★ 2026-12-25 견적 보낸 뒤 비트 상담 — 서버 계약(muyeon-backend/docs/bit-consult-api.md) 모델.
 *   앱은 서버가 준 문장·칩·카드를 그리기만 한다.
 */

@Immutable data class ConsultChip(val id: String, val label: String)
@Immutable data class LabeledText(val label: String, val text: String)

/** 정리 한 줄(정리 카드 · 견적서 정리 · 기억). */
@Immutable data class NoteRow(val key: String, val label: String, val value: String)

/** 견적서에 넣은 정리 — `quote.consultNote` · 입구 `note`. */
@Immutable data class ConsultNote(val title: String, val sub: String?, val rows: List<NoteRow>, val updatedAt: String?)

// ── 1. 입구 ──

@Immutable data class EntryPopup(val title: String, val body: String, val yes: String, val later: String)
@Immutable data class EntryButton(val title: String, val sub: String?)
@Immutable data class EntryConsent(val title: String, val body: String?, val items: List<LabeledText>, val agree: String, val cancel: String)

@Immutable
data class ConsultEntry(
    val enabled: Boolean,
    val popup: EntryPopup? = null,
    val button: EntryButton? = null,
    val consent: EntryConsent? = null,
    val conversationId: Int? = null,
    val note: ConsultNote? = null,
)

enum class PopupAction { SHOWN, LATER, YES }

// ── 2. 방 ──

@Immutable
data class ConsultWelcome(val title: String, val body: String?, val label: String?, val chips: List<ConsultChip>, val moreLabel: String?, val more: List<ConsultChip>)

@Immutable
data class ConsultQuota(val limit: Int, val used: Int) {
    val remaining: Int get() = (limit - used).coerceAtLeast(0)
}

@Immutable
data class ConsultRoom(
    val id: Int,
    val quoteId: Int,
    val name: String,
    val welcome: ConsultWelcome?,
    val items: List<ConsultItem>,
    val chips: List<ConsultChip>,
    val quota: ConsultQuota,
    val placeholder: String,
    val canSend: Boolean,
)

// ── 4. 대화 한 칸 ──

/** 모든 칸 공통 — [delayMs] 동안 점 세 개와 머리 상태 글자 [status], [steps] 는 기다리는 동안 하나씩, [mood] 는 답이 나온 뒤 잠깐 짓는 표정. */
@Immutable
data class ItemMeta(val id: String, val at: String? = null, val delayMs: Long = 0, val status: String? = null, val steps: List<String> = emptyList(), val mood: BitMood? = null)

enum class Rating { UP, DOWN }
enum class SummaryState { OPEN, ADDED, OLD }
enum class PeopleKind { TEACHER, ACADEMY }

/** 모르는 type 은 파서가 건너뛴다. */
@Immutable
sealed interface ConsultItem {
    val meta: ItemMeta
    val id: String get() = meta.id

    data class User(override val meta: ItemMeta, val text: String, val heart: Boolean, val clientMsgId: String? = null) : ConsultItem
    data class Text(override val meta: ItemMeta, val text: String, val rateable: Boolean, val rating: Rating?) : ConsultItem
    data class Choice(override val meta: ItemMeta, val question: String, val options: List<ConsultChip>, val selectedId: String?, val locked: Boolean) : ConsultItem {
        val open: Boolean get() = !locked && selectedId == null
    }
    data class Safety(override val meta: ItemMeta, val title: String, val body: String) : ConsultItem
    data class Summary(override val meta: ItemMeta, val title: String, val rows: List<NoteRow>, val state: SummaryState, val editLabel: String, val addLabel: String) : ConsultItem
    data class People(override val meta: ItemMeta, val title: String, val note: String?, val kind: PeopleKind, val people: List<ConsultPerson>) : ConsultItem
    data class Pose(override val meta: ItemMeta, val pose: BitMood? = null) : ConsultItem
}

@Immutable
data class ConsultPerson(
    val id: Int,
    val name: String,
    val title: String,
    val imageUrl: String?,
    val sub: String?,
    val reason: String?,
    val detail: List<LabeledText>,
    val missing: LabeledText?,
    val requested: Boolean,
    val requestLabel: String,
    val askLabel: String,
    val profilePath: String?,
)

// ── 3. 보내기 ──

enum class ReplyAction { OPEN_QUOTE }

@Immutable
data class ConsultReply(
    val userItem: ConsultItem.User?,
    val items: List<ConsultItem>,
    val chips: List<ConsultChip>,
    val quota: ConsultQuota?,
    val action: ReplyAction?,
    val updated: List<ConsultItem>,
)

/** 비트가 기억하는 내용. */
@Immutable
data class ConsultMemory(val title: String, val body: String?, val rows: List<NoteRow>, val empty: String?, val okLabel: String, val clearLabel: String?)
