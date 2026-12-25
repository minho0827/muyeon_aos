package com.muyeon.app.ui.bitconsult.room

import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.SendRequest
import com.muyeon.app.ui.bitconsult.model.SummaryState

/** [CLOSED] = 마감돼 다시 보낼 수 없다. */
enum class LocalState { SENDING, FAILED, CLOSED }

/** 대화 줄 — 서버 칸 또는 아직 답을 못 받은 내 말. [key] 는 보내는 중 → 방금 읽음으로 바뀌어도 같다(깜빡이지 않게). */
sealed interface ConsultRow {
    val key: String

    data class Server(val item: ConsultItem, override val key: String = item.id) : ConsultRow
    data class Local(val request: SendRequest, val text: String, val state: LocalState, /** 말풍선 아래 서버 안내. */ val notice: String? = null) : ConsultRow {
        override val key: String get() = request.clientMsgId
    }

    val isMine: Boolean get() = this is Local || (this is Server && item is ConsultItem.User)
}

/** 목록에 그리는 것 하나 — [gap] = 위 간격(보낸 사람이 바뀌면 넓게). */
sealed interface TimelineEntry {
    val key: String

    data class Date(val at: String?) : TimelineEntry { override val key get() = "date" }
    data class Row(val row: ConsultRow, val gap: RowGap) : TimelineEntry { override val key get() = row.key }
    data class Typing(val steps: List<String>) : TimelineEntry { override val key get() = "typing" }
    data class Chips(val chips: List<ConsultChip>) : TimelineEntry { override val key get() = "chips" }
    data object Resume : TimelineEntry { override val key get() = "resume" }
}

enum class RowGap { NONE, SAME, SWITCH }

/** 대화 줄 규칙 — 순수 함수(시험 대상). */
object ConsultTimeline {
    const val PREVIEW_CHARS = 18

    fun of(items: List<ConsultItem>): List<ConsultRow> = items.distinctBy { it.id }.map { ConsultRow.Server(it) }

    /** 새로 보내면 고르지 않은 선택 카드는 잠근다. */
    fun lockOpenChoices(rows: List<ConsultRow>): List<ConsultRow> = mapItems(rows) { if (it is ConsultItem.Choice && it.open) it.copy(locked = true) else it }

    fun select(rows: List<ConsultRow>, itemId: String, optionId: String): List<ConsultRow> =
        mapItems(rows) { if (it is ConsultItem.Choice && it.id == itemId) it.copy(selectedId = optionId, locked = true) else it }

    /** 같은 id 의 칸을 새 것으로(정리 카드 상태 등). */
    fun replace(rows: List<ConsultRow>, updated: List<ConsultItem>): List<ConsultRow> {
        if (updated.isEmpty()) return rows
        val byId = updated.associateBy { it.id }
        return mapItems(rows) { byId[it.id] ?: it }
    }

    fun rate(rows: List<ConsultRow>, itemId: String, rating: com.muyeon.app.ui.bitconsult.model.Rating?): List<ConsultRow> =
        mapItems(rows) { if (it is ConsultItem.Text && it.id == itemId) it.copy(rating = rating) else it }

    fun markRequested(rows: List<ConsultRow>, personId: Int): List<ConsultRow> = mapItems(rows) { item ->
        if (item is ConsultItem.People) item.copy(people = item.people.map { if (it.id == personId) it.copy(requested = true) else it }) else item
    }

    /** 아직 견적서에 넣지 않은 마지막 정리 — 없거나 이미 넣었으면 null. */
    fun openSummary(rows: List<ConsultRow>): ConsultItem.Summary? =
        rows.asReversed().firstNotNullOfOrNull { (it as? ConsultRow.Server)?.item as? ConsultItem.Summary }?.takeIf { it.state == SummaryState.OPEN && it.rows.isNotEmpty() }

    /** 이미 있는 id 는 다시 붙이지 않는다(같은 clientMsgId 로 다시 보낸 답). */
    fun append(rows: List<ConsultRow>, items: List<ConsultItem>): List<ConsultRow> = rows + unseen(rows, items).map { ConsultRow.Server(it) }

    fun unseen(rows: List<ConsultRow>, items: List<ConsultItem>): List<ConsultItem> {
        val seen = rows.mapNotNullTo(HashSet()) { (it as? ConsultRow.Server)?.item?.id }
        return items.filter { seen.add(it.id) }
    }

    /** 서버가 이미 저장한 내 말인가 — 앱을 다시 켰을 때 '전송 실패'로 남겨 둘지 정한다. */
    fun stored(rows: List<ConsultRow>, clientMsgId: String): Boolean =
        rows.any { ((it as? ConsultRow.Server)?.item as? ConsultItem.User)?.clientMsgId == clientMsgId }

    /** 보내는 중 말풍선 → 서버가 저장한 내 말. */
    fun confirm(rows: List<ConsultRow>, clientMsgId: String, userItem: ConsultItem.User?): List<ConsultRow> {
        val known = userItem != null && rows.any { it is ConsultRow.Server && it.item.id == userItem.id }
        val had = rows.any { it is ConsultRow.Local && it.key == clientMsgId }
        val swapped = rows.mapNotNull { r ->
            if (r is ConsultRow.Local && r.key == clientMsgId) userItem?.takeUnless { known }?.let { ConsultRow.Server(it, key = clientMsgId) } else r
        }
        return if (had || known || userItem == null) swapped else swapped + ConsultRow.Server(userItem, key = clientMsgId)
    }

    private inline fun mapItems(rows: List<ConsultRow>, change: (ConsultItem) -> ConsultItem): List<ConsultRow> =
        rows.map { r -> if (r is ConsultRow.Server) r.copy(item = change(r.item)) else r }

    /** 화면에 그릴 순서 — 날짜 · 대화 줄 · 점 세 개 · 이어서 답 듣기 · 칩. */
    fun entries(c: RoomUiState.Content): List<TimelineEntry> = buildList {
        add(TimelineEntry.Date((c.rows.firstOrNull() as? ConsultRow.Server)?.item?.meta?.at))
        c.rows.forEachIndexed { i, row ->
            val before = c.rows.getOrNull(i - 1)
            val gap = when {
                before == null -> RowGap.NONE
                before.isMine != row.isMine -> RowGap.SWITCH
                else -> RowGap.SAME
            }
            add(TimelineEntry.Row(row, gap))
        }
        c.typing?.let { add(TimelineEntry.Typing(it.steps)) }
        if (c.paused) add(TimelineEntry.Resume)
        if (c.chips.isNotEmpty() && !c.busy && !c.paused) add(TimelineEntry.Chips(c.chips))
    }

    /** 새 글 알약에 보일 한 줄 — 그림만 있는 칸은 없음. */
    fun preview(row: ConsultRow?): String? {
        val text = when (val item = (row as? ConsultRow.Server)?.item) {
            is ConsultItem.Text -> item.text
            is ConsultItem.Choice -> item.question
            is ConsultItem.Safety -> item.title
            is ConsultItem.Summary -> item.title
            is ConsultItem.People -> item.title
            is ConsultItem.User, is ConsultItem.Pose, null -> return null
        }.replace("**", "").replace('\n', ' ').trim()
        return if (text.length > PREVIEW_CHARS) text.take(PREVIEW_CHARS).trimEnd() + "…" else text.ifEmpty { null }
    }
}

/** 서버 글의 `**굵게**` 만 읽는다 — 짝이 안 맞는 별표는 글자 그대로. */
object BoldText {
    data class Part(val text: String, val bold: Boolean)
    private val token = Regex("\\*\\*(.+?)\\*\\*", RegexOption.DOT_MATCHES_ALL)

    fun parts(raw: String): List<Part> = buildList {
        var at = 0
        token.findAll(raw).forEach { m ->
            if (m.range.first > at) add(Part(raw.substring(at, m.range.first), false))
            add(Part(m.groupValues[1], true))
            at = m.range.last + 1
        }
        if (at < raw.length) add(Part(raw.substring(at), false))
    }
}
