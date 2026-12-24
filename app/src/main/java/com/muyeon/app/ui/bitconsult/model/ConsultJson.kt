package com.muyeon.app.ui.bitconsult.model

import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.common.jBool
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jObjects
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.jStrings
import org.json.JSONObject

/** 서버 글 → 모델. 본문이 깨졌으면 null, 모르는 item type 은 건너뛴다. */
object ConsultJson {
    fun entry(raw: String): ConsultEntry? = parse(raw) { o ->
        ConsultEntry(
            enabled = o.jBool("enabled"),
            popup = o.optJSONObject("popup")?.let { p -> EntryPopup(p.jStr("title") ?: return@let null, p.text("body"), p.text("yes"), p.text("later")) },
            button = o.optJSONObject("button")?.let { b -> EntryButton(b.jStr("title") ?: return@let null, b.jStr("sub")) },
            consent = o.optJSONObject("consent")?.let { c ->
                EntryConsent(c.text("title"), c.jStr("body"), c.labeled("items"), c.jStr("agree") ?: return@let null, c.text("cancel"))
            },
            conversationId = o.jInt("conversationId")?.takeIf { it > 0 },
            note = note(o.optJSONObject("note")),
        )
    }

    /** 견적서 정리 — 줄이 없으면 없는 것으로 본다. */
    fun note(o: JSONObject?): ConsultNote? {
        val rows = o?.rows() ?: return null
        if (rows.isEmpty()) return null
        return ConsultNote(o.text("title"), o.jStr("sub"), rows, o.jStr("updatedAt"))
    }

    fun room(raw: String): ConsultRoom? = parse(raw) { o ->
        ConsultRoom(
            id = o.jInt("id") ?: return@parse null,
            quoteId = o.jInt("quoteId") ?: 0,
            name = o.text("name"),
            welcome = o.optJSONObject("welcome")?.let { w ->
                ConsultWelcome(w.text("title"), w.jStr("body"), w.jStr("label"), w.chips("chips"), w.jStr("moreLabel"), w.chips("more"))
            },
            items = o.items("items"),
            chips = o.chips("chips"),
            quota = quota(o.optJSONObject("quota")) ?: ConsultQuota(0, 0),
            placeholder = o.text("placeholder"),
            canSend = o.jBool("canSend", true),
        )
    }

    fun reply(raw: String): ConsultReply? = parse(raw) { o ->
        ConsultReply(
            userItem = o.optJSONObject("userItem")?.let(::item) as? ConsultItem.User,
            items = o.items("items"),
            chips = o.chips("chips"),
            quota = quota(o.optJSONObject("quota")),
            action = ReplyAction.entries.firstOrNull { it.name == o.jStr("action") },
            updated = o.items("updated"),
        )
    }

    /** `{ "item": Item }` — 정리 고치기 답. */
    fun editedItem(raw: String): ConsultItem? = parse(raw) { it.optJSONObject("item")?.let(::item) }

    fun memory(raw: String): ConsultMemory? = parse(raw) { o ->
        ConsultMemory(o.jStr("title") ?: return@parse null, o.jStr("body"), o.rows(), o.jStr("empty"), o.text("okLabel"), o.jStr("clearLabel"))
    }

    fun item(o: JSONObject): ConsultItem? {
        val meta = ItemMeta(
            id = o.jStr("id") ?: return null,
            at = o.jStr("at"),
            delayMs = (o.jInt("delayMs") ?: 0).toLong().coerceIn(0, MAX_DELAY_MS),
            status = o.jStr("status"),
            steps = o.jStrings("steps"),
            mood = BitMood.of(o.jStr("mood")),
        )
        return readers[o.jStr("type")]?.invoke(o, meta)
    }

    /** type 마다 읽는 법 하나. */
    private val readers: Map<String, (JSONObject, ItemMeta) -> ConsultItem?> = mapOf(
        "user" to { o, m -> ConsultItem.User(m, o.text("text"), o.jBool("heart"), o.jStr("clientMsgId")) },
        "text" to { o, m -> ConsultItem.Text(m, o.text("text"), o.jBool("rateable"), Rating.entries.firstOrNull { it.name == o.jStr("rating") }) },
        "choice" to { o, m -> ConsultItem.Choice(m, o.text("question"), o.chips("options"), o.jStr("selectedId"), o.jBool("locked")) },
        "safety" to { o, m -> ConsultItem.Safety(m, o.text("title"), o.text("body")) },
        "summary" to { o, m ->
            ConsultItem.Summary(
                m, o.text("title"), o.rows(), SummaryState.entries.firstOrNull { it.name == o.jStr("state") } ?: SummaryState.OLD,
                o.text("editLabel"), o.text("addLabel"),
            )
        },
        "people" to { o, m ->
            ConsultItem.People(
                m, o.text("title"), o.jStr("note"), PeopleKind.entries.firstOrNull { it.name == o.jStr("kind") } ?: PeopleKind.TEACHER,
                o.optJSONArray("people")?.jObjects().orEmpty().mapNotNull(::person),
            )
        },
        "pose" to { o, m -> ConsultItem.Pose(m, BitMood.entries.firstOrNull { it.key == o.jStr("pose") }) },
    )

    private fun person(o: JSONObject): ConsultPerson? = o.jInt("id")?.let { id -> ConsultPerson(
        id = id,
        name = o.text("name"),
        title = o.jStr("title") ?: o.text("name"),
        imageUrl = o.jStr("imageUrl"),
        sub = o.jStr("sub"),
        reason = o.jStr("reason"),
        detail = o.labeled("detail"),
        missing = o.optJSONObject("missing")?.let { LabeledText(it.text("label"), it.text("text")) },
        requested = o.jBool("requested"),
        requestLabel = o.text("requestLabel"),
        askLabel = o.text("askLabel"),
        profilePath = o.jStr("profilePath"),
    ) }

    private fun quota(o: JSONObject?) = o?.let { ConsultQuota(it.jInt("limit") ?: 0, it.jInt("used") ?: 0) }

    private inline fun <T> parse(raw: String, block: (JSONObject) -> T?): T? = try {
        block(JSONObject(raw))
    } catch (_: org.json.JSONException) {
        null
    }

    private fun JSONObject.text(key: String) = jStr(key).orEmpty()
    private fun JSONObject.items(key: String) = optJSONArray(key)?.jObjects().orEmpty().mapNotNull(::item)
    private fun JSONObject.labeled(key: String) = optJSONArray(key)?.jObjects().orEmpty().map { LabeledText(it.text("label"), it.text("text")) }
    private fun JSONObject.chips(key: String) = optJSONArray(key)?.jObjects().orEmpty()
        .mapNotNull { c -> ConsultChip(c.jStr("id") ?: return@mapNotNull null, c.jStr("label") ?: return@mapNotNull null) }
    private fun JSONObject.rows() = optJSONArray("rows")?.jObjects().orEmpty()
        .map { NoteRow(it.text("key"), it.text("label"), it.text("value")) }.filter { it.value.isNotEmpty() }

    /** 서버 값이 이상해도 한 칸이 화면을 붙잡지 않게. */
    private const val MAX_DELAY_MS = 10_000L
}
