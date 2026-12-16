package com.muyeon.app.ui.ailesson

import org.json.JSONArray
import org.json.JSONObject

/** 서버 응답 읽기 · 화면 상태 저장(SavedStateHandle · 임시 저장) 공용 JSON. */
object AiLessonJson {

    private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) optString(k).takeIf { it.isNotEmpty() } else null
    private fun JSONObject.strs(k: String): List<String> = optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } } } ?: emptyList()
    private fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
    private fun idOf(o: JSONObject, k: String): String = o.opt(k)?.takeIf { it != JSONObject.NULL }?.toString().orEmpty()

    /** 숫자 id 는 숫자로 보낸다. */
    fun idValue(id: String): Any = id.toLongOrNull() ?: id

    // ── 서버 응답 ──

    fun catalog(text: String): TemplateCatalog {
        val o = JSONObject(text)
        return TemplateCatalog(
            enabled = o.optBoolean("enabled", false),
            version = o.optInt("version", 0),
            genres = (o.optJSONArray("genres") ?: JSONArray()).objs().map { g ->
                TemplateGenre(
                    code = g.str("code").orEmpty(),
                    name = g.str("name").orEmpty(),
                    templates = (g.optJSONArray("templates") ?: JSONArray()).objs().map(::template),
                )
            },
        )
    }

    fun template(t: JSONObject) = LessonTemplate(
        id = idOf(t, "id"),
        title = t.str("title").orEmpty(),
        summary = t.str("summary").orEmpty(),
        badge = t.str("badge"),
        level = t.str("level"),
        targets = t.strs("targets"),
        format = t.str("format"),
        durationMin = t.optInt("durationMin", 60).takeIf { it > 0 } ?: 60,
        made = t.optBoolean("made", false),
    )

    fun myInfo(text: String, defaultMinutes: Int): MyInfo {
        val o = JSONObject(text)
        return MyInfo(
            chips = (o.optJSONArray("chips") ?: JSONArray()).objs().mapNotNull { c ->
                val key = c.str("key") ?: return@mapNotNull null
                InfoChip(key, c.str("label").orEmpty(), c.str("value").orEmpty())
            },
            photos = o.strs("photos"),
            schedule = (o.optJSONArray("schedule") ?: JSONArray()).objs().mapNotNull { s ->
                val day = s.optInt("dayOfWeek", -1).takeIf { it in 0..6 } ?: return@mapNotNull null
                val start = AiLessonSchedule.snap(s.str("startTime") ?: return@mapNotNull null)
                TimeRow(day, start, AiLessonSchedule.addMinutes(start, defaultMinutes))
            },
        )
    }

    fun draft(text: String): AiDraft {
        val o = JSONObject(text)
        val promo = o.optJSONObject("promo")
        return AiDraft(
            draftId = idOf(o, "draftId"),
            redoLeft = o.optInt("redoLeft", 0),
            title = o.str("title").orEmpty(),
            description = o.str("description").orEmpty(),
            recommendFor = o.strs("recommendFor"),
            curriculum = o.strs("curriculum"),
            preparation = o.str("preparation").orEmpty(),
            promoText = promo?.str("text").orEmpty(),
            hashtags = promo?.strs("hashtags") ?: emptyList(),
        )
    }

    /** 다시 쓰기 응답 { value } — 글자 또는 배열. 배열은 한 줄에 하나. */
    fun rewriteValue(text: String): String {
        val v = JSONObject(text).opt("value")
        return when (v) {
            is JSONArray -> (0 until v.length()).joinToString("\n") { v.optString(it) }
            null, JSONObject.NULL -> ""
            else -> v.toString()
        }
    }

    /** 등록 응답 reward { points } 또는 null. */
    fun rewardPoints(text: String): Int? = runCatching {
        JSONObject(text).optJSONObject("reward")?.optInt("points", 0)?.takeIf { it > 0 }
    }.getOrNull()

    // ── 상태 저장 ──

    fun encodeTemplate(t: LessonTemplate): JSONObject = JSONObject()
        .put("id", t.id).put("title", t.title).put("summary", t.summary).put("badge", t.badge ?: JSONObject.NULL)
        .put("level", t.level ?: JSONObject.NULL).put("targets", JSONArray(t.targets)).put("format", t.format ?: JSONObject.NULL)
        .put("durationMin", t.durationMin).put("made", t.made)

    fun encodeRows(rows: List<TimeRow>): JSONArray = JSONArray().apply {
        rows.forEach { put(JSONObject().put("d", it.day).put("s", it.start).put("e", it.end)) }
    }

    fun decodeRows(a: JSONArray?): List<TimeRow> = a?.objs()?.map { TimeRow(it.optInt("d"), it.optString("s"), it.optString("e")) } ?: emptyList()

    fun encodeRepeat(r: RepeatSpec): String {
        val end = when (val e = r.end) {
            is RepeatEnd.Weeks -> "w${e.weeks}"
            is RepeatEnd.OnDate -> "d${e.ymd}"
            RepeatEnd.Never -> "never"
        }
        return "${r.mode.name}|$end"
    }

    fun decodeRepeat(s: String?): RepeatSpec {
        val p = s?.split("|") ?: return RepeatSpec()
        val mode = runCatching { RepeatMode.valueOf(p[0]) }.getOrDefault(RepeatMode.NONE)
        val e = p.getOrNull(1).orEmpty()
        val end = when {
            e == "never" -> RepeatEnd.Never
            e.startsWith("w") -> RepeatEnd.Weeks(e.drop(1).toIntOrNull() ?: 4)
            e.startsWith("d") -> RepeatEnd.OnDate(e.drop(1))
            else -> RepeatEnd.Weeks(4)
        }
        return RepeatSpec(mode, end)
    }

    fun encodePrice(p: PriceChoice): String = when (p) {
        PriceChoice.None -> "none"
        PriceChoice.Skip -> "skip"
        is PriceChoice.Preset -> "p${p.won}"
        is PriceChoice.Custom -> "c${p.raw}"
    }

    fun decodePrice(s: String?): PriceChoice = when {
        s == null || s == "none" -> PriceChoice.None
        s == "skip" -> PriceChoice.Skip
        s.startsWith("p") -> s.drop(1).toIntOrNull()?.let { PriceChoice.Preset(it) } ?: PriceChoice.None
        s.startsWith("c") -> PriceChoice.Custom(s.drop(1))
        else -> PriceChoice.None
    }

    fun encodeInfo(i: MyInfo): JSONObject = JSONObject()
        .put("chips", JSONArray().apply { i.chips.forEach { put(JSONObject().put("key", it.key).put("label", it.label).put("value", it.value)) } })
        .put("photos", JSONArray(i.photos))
        .put("rows", encodeRows(i.schedule))

    fun decodeInfo(o: JSONObject): MyInfo = MyInfo(
        chips = (o.optJSONArray("chips") ?: JSONArray()).objs().map { InfoChip(it.optString("key"), it.optString("label"), it.optString("value")) },
        photos = o.strs("photos"),
        schedule = decodeRows(o.optJSONArray("rows")),
    )

    fun encodeDraft(d: AiDraft): JSONObject = JSONObject()
        .put("draftId", d.draftId).put("redoLeft", d.redoLeft).put("title", d.title).put("description", d.description)
        .put("recommendFor", JSONArray(d.recommendFor)).put("curriculum", JSONArray(d.curriculum)).put("preparation", d.preparation)
        .put("promo", JSONObject().put("text", d.promoText).put("hashtags", JSONArray(d.hashtags)))

    fun encodeCompose(c: ComposeState): JSONObject = JSONObject()
        .put("draftId", c.draftId).put("title", c.title).put("public", c.isPublic).put("req", c.acceptRequests).put("dirty", c.dirty)
        .put("blocks", JSONArray().apply {
            c.blocks.forEach { b ->
                when (b) {
                    is ComposeBlock.Text -> put(JSONObject().put("id", b.id).put("t", "t").put("v", b.value))
                    is ComposeBlock.Image -> put(JSONObject().put("id", b.id).put("t", "i").put("u", b.url ?: JSONObject.NULL).put("l", b.local ?: JSONObject.NULL))
                }
            }
        })

    fun decodeCompose(o: JSONObject): ComposeState = ComposeState(
        draftId = o.optString("draftId"),
        title = o.optString("title"),
        isPublic = o.optBoolean("public", true),
        acceptRequests = o.optBoolean("req", true),
        dirty = o.optBoolean("dirty", false),
        blocks = (o.optJSONArray("blocks") ?: JSONArray()).objs().map { b ->
            if (b.optString("t") == "i") ComposeBlock.Image(b.optString("id"), b.str("u"), b.str("l"))
            else ComposeBlock.Text(b.optString("id"), b.optString("v"))
        },
    )
}
