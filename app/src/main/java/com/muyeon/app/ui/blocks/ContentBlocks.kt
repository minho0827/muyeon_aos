package com.muyeon.app.ui.blocks

import org.json.JSONArray
import org.json.JSONObject

/**
 * ★ 2026-12-17 글·사진 블록 글쓰기(PACERA CreatePostView 방식) — 레슨 쓰기 · 채용 쓰기 · AI 레슨 새 레슨이 같이 쓴다.
 *   글 칸은 칸 구분 없이 이어 쓰고, 사진은 글 사이에 들어간다. 서버에는 `contentBlocks` 배열로 쓴 순서 그대로 보낸다.
 *   설계: muyeon-backend docs/plans/content-blocks-plan.md §3.
 */
sealed interface ContentBlock {
    val id: String

    data class Text(override val id: String, val value: String) : ContentBlock

    /**
     * url = 서버 사진 주소, local = 앨범에서 고른 content/file uri(올리기 전).
     *   ★ 12-17 [beetId] = 비트 기본 이미지(AI 레슨 개설 전용) 번호 — 누르면 사진 시트([다른 비트 이미지]). 직접 고른 사진은 null.
     */
    data class Image(override val id: String, val url: String?, val local: String?, val beetId: Int? = null) : ContentBlock {
        val source: String get() = url ?: local.orEmpty()
    }
}

/** 사진 넣기 결과 — 새 목록 · 들어간 사진 id · 커서를 옮길 글 칸 id · 10장을 넘어 잘렸는지. */
data class BlockInsert(val blocks: List<ContentBlock>, val added: List<String>, val focusId: String?, val clipped: Boolean)

/** 순수 함수 모음 — 화면 · 시계 없음(단위 시험 대상). */
object ContentBlocks {
    const val MAX_PHOTOS = 10
    /** 서버 검사와 같은 값(블록 60개 · 글 한 칸 5,000자). */
    const val MAX_BLOCKS = 60
    const val TEXT_MAX = 5_000

    private var seq = 0L

    @Synchronized
    fun newId(): String = "b" + System.nanoTime().toString(36) + (++seq)

    fun isLocal(src: String) = src.startsWith("content:") || src.startsWith("file:")

    fun image(src: String): ContentBlock.Image =
        if (isLocal(src)) ContentBlock.Image(newId(), null, src) else ContentBlock.Image(newId(), src, null)

    fun text(value: String = "") = ContentBlock.Text(newId(), value)

    /** 새 글 — 빈 글 칸 하나. */
    fun empty(): List<ContentBlock> = listOf(text())

    fun imageCount(blocks: List<ContentBlock>) = blocks.count { it is ContentBlock.Image }

    fun room(blocks: List<ContentBlock>) = (MAX_PHOTOS - imageCount(blocks)).coerceAtLeast(0)

    /** 글이나 사진이 하나라도 있는지(빈 글 칸만 있으면 false). */
    fun hasContent(blocks: List<ContentBlock>) =
        blocks.any { it is ContentBlock.Image || (it is ContentBlock.Text && it.value.isNotBlank()) }

    /** 예전 칸 `description` — 글 칸을 빈 줄로 이어 붙인 것(서버도 같은 규칙으로 채운다). */
    fun bodyText(blocks: List<ContentBlock>): String =
        blocks.filterIsInstance<ContentBlock.Text>().map { it.value.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")

    /** 예전 칸 `detailImages` — 서버 주소만, 순서대로. */
    fun imageUrls(blocks: List<ContentBlock>): List<String> = blocks.filterIsInstance<ContentBlock.Image>().mapNotNull { it.url }

    /**
     * 사진 넣기(PACERA addMedia) — 커서가 있던 글 칸 바로 뒤, 커서가 없으면 맨 끝.
     *   그 뒤 빈 글 칸으로 커서를 옮긴다(없으면 만든다). 10장을 넘는 것은 자른다.
     */
    fun insertImages(blocks: List<ContentBlock>, cursorId: String?, sources: List<String>): BlockInsert {
        val room = room(blocks)
        val take = sources.take(room)
        if (take.isEmpty()) return BlockInsert(blocks, emptyList(), null, sources.isNotEmpty())
        val picks = take.map { image(it) }
        val list = blocks.toMutableList()
        val ci = list.indexOfFirst { it.id == cursorId }
        val at = if (ci >= 0) ci + 1 else list.size
        list.addAll(at, picks)
        val next = at + picks.size
        // PACERA addMedia — 바로 뒤가 빈 글 칸이면 그 칸을 쓰고, 아니면(글이 있거나 사진) 빈 글 칸을 새로 넣는다.
        val after = list.getOrNull(next)
        val focusId = if (after is ContentBlock.Text && after.value.isBlank()) after.id else {
            val t = text()
            list.add(next, t)
            t.id
        }
        return BlockInsert(list, picks.map { it.id }, focusId, take.size < sources.size)
    }

    /**
     * 블록 지우기(PACERA removeBlock) — 연달아 붙은 **빈** 글 칸만 하나로 접는다(쓴 글은 그대로 두 칸).
     *   글 칸이 하나도 없으면 빈 칸을 하나 둔다. 되돌리기는 지우기 전 목록을 그대로 쓴다.
     */
    fun remove(blocks: List<ContentBlock>, id: String): List<ContentBlock> {
        val out = mutableListOf<ContentBlock>()
        for (b in blocks) {
            if (b.id == id) continue
            val p = out.lastOrNull()
            if (b is ContentBlock.Text && b.value.isBlank() && p is ContentBlock.Text && p.value.isBlank()) continue
            out += b
        }
        return ensureTail(out)
    }

    /**
     * 이웃한 글 칸 합치기(시안 mergeTexts) — 빈 칸은 버리고, 앞 칸이 비었으면 뒤 칸 글로 채우고, 둘 다 있으면 줄바꿈으로 잇는다.
     *   끝은 늘 글 칸(이어 쓰기 자리).
     */
    fun mergeTexts(blocks: List<ContentBlock>): List<ContentBlock> {
        val out = mutableListOf<ContentBlock>()
        for (b in blocks) {
            val p = out.lastOrNull()
            if (p is ContentBlock.Text && b is ContentBlock.Text) {
                when {
                    b.value.isBlank() -> Unit
                    p.value.isBlank() -> out[out.lastIndex] = p.copy(value = b.value)
                    else -> out[out.lastIndex] = p.copy(value = p.value + "\n" + b.value)
                }
                continue
            }
            out += b
        }
        return ensureTail(out)
    }

    fun ensureTail(blocks: List<ContentBlock>): List<ContentBlock> =
        if (blocks.lastOrNull() is ContentBlock.Text) blocks else blocks + text()

    /** 예전 글 열기 — 글 한 칸 + 상세 이미지들 + 빈 글 칸. */
    fun fromLegacy(description: String?, images: List<String>?): List<ContentBlock> = buildList {
        add(text(description.orEmpty()))
        images.orEmpty().filter { it.isNotBlank() }.take(MAX_PHOTOS).forEach { add(ContentBlock.Image(newId(), it, null)) }
        if (size > 1) add(text())
    }

    /**
     * ★ 12-17 대표 사진 칸이 없는 글쓰기(레슨) — 대표 사진(images) 중 블록에 없는 것을 맨 앞 사진으로 넣는다(1번 = 대표).
     *   블록이 없으면(예전 글) 소개 글 · 블록에 없는 대표 사진 · 상세 이미지 · 빈 글 칸. 사진은 하나도 빠지지 않고 최대 10장.
     */
    fun withCovers(server: List<ContentBlock>?, description: String?, covers: List<String>?, detailImages: List<String>?): List<ContentBlock> {
        val base = server?.let { mergeTexts(it) }
        val inBlocks = (base?.filterIsInstance<ContentBlock.Image>()?.map { it.source } ?: detailImages.orEmpty()).toSet()
        val extra = covers.orEmpty().filter { it.isNotBlank() && it !in inBlocks }.distinct()
        if (base == null) {
            val photos = (extra + detailImages.orEmpty().filter { it.isNotBlank() }).take(MAX_PHOTOS)
            return buildList {
                add(text(description.orEmpty()))
                photos.forEach { add(ContentBlock.Image(newId(), it, null)) }
                if (photos.isNotEmpty()) add(text())
            }
        }
        if (extra.isEmpty()) return base
        val room = (MAX_PHOTOS - imageCount(base)).coerceAtLeast(0)
        val add = extra.take(room).map { ContentBlock.Image(newId(), it, null) }
        if (add.isEmpty()) return base
        // 첫 글 칸(소개) 뒤가 아니라 맨 앞 사진 자리 — 첫 사진이 대표가 되게 첫 사진 앞에, 사진이 없으면 첫 글 뒤에.
        val firstImg = base.indexOfFirst { it is ContentBlock.Image }
        val at = if (firstImg >= 0) firstImg else minOf(1, base.size)
        return ensureTail(base.toMutableList().apply { addAll(at, add) })
    }

    /** 서버 응답 `contentBlocks` — 없거나(null) 모양이 틀리면 null(예전 칸으로 연다). 모르는 type 은 건너뛴다. */
    fun fromServer(raw: Any?): List<ContentBlock>? {
        val arr = when (raw) {
            is JSONArray -> raw
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        } ?: return null
        val out = mutableListOf<ContentBlock>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            when (o.optString("type")) {
                "text" -> out += text(o.optString("text").takeUnless { o.isNull("text") }.orEmpty())
                "image" -> o.optString("url").takeIf { it.isNotBlank() && !o.isNull("url") }?.let { out += ContentBlock.Image(newId(), it, null) }
            }
        }
        return out.takeIf { it.isNotEmpty() }
    }

    /** 글쓰기 화면에서 열 모양 — 서버 블록이면 끝에 빈 글 칸을 붙인다. */
    fun forEditing(server: List<ContentBlock>?, description: String?, images: List<String>?): List<ContentBlock> =
        server?.let { mergeTexts(it) } ?: fromLegacy(description, images)

    /**
     * 보낼 `contentBlocks` — 빈 글 칸은 빼고 사진은 서버 주소만. [uploaded] = 올린 앨범 사진(블록 id → 주소).
     *   올리지 못한 사진이 남아 있으면 null(빠진 사진으로 보내지 않는다).
     */
    fun toServer(blocks: List<ContentBlock>, uploaded: Map<String, String> = emptyMap()): JSONArray? {
        val arr = JSONArray()
        for (b in blocks) when (b) {
            is ContentBlock.Text -> if (b.value.isNotBlank()) arr.put(JSONObject().put("type", "text").put("text", b.value.trimEnd()))
            is ContentBlock.Image -> {
                val url = b.url ?: uploaded[b.id] ?: return null
                arr.put(JSONObject().put("type", "image").put("url", url))
            }
        }
        return arr
    }

    /** 올린 주소로 바꾼 목록(올린 뒤 화면 · 임시 저장에 반영). */
    fun withUploaded(blocks: List<ContentBlock>, uploaded: Map<String, String>): List<ContentBlock> =
        blocks.map { b -> if (b is ContentBlock.Image && b.url == null) uploaded[b.id]?.let { b.copy(url = it, local = null) } ?: b else b }

    // ── 임시 저장(기기 안) 형식 — 서버 형식과 달리 id · 앨범 uri 까지 남긴다. ──

    fun encode(blocks: List<ContentBlock>): JSONArray = JSONArray().apply {
        blocks.forEach { b ->
            when (b) {
                is ContentBlock.Text -> put(JSONObject().put("id", b.id).put("t", "t").put("v", b.value))
                is ContentBlock.Image -> put(JSONObject().put("id", b.id).put("t", "i").put("u", b.url ?: JSONObject.NULL).put("l", b.local ?: JSONObject.NULL)
                    .apply { b.beetId?.let { put("bt", it) } })
            }
        }
    }

    fun decode(a: JSONArray?): List<ContentBlock> {
        if (a == null) return empty()
        fun JSONObject.str(k: String) = if (isNull(k)) null else optString(k).takeIf { it.isNotEmpty() }
        val list = (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").ifEmpty { newId() }
            if (o.optString("t") == "i") {
                val u = o.str("u"); val l = o.str("l")
                if (u == null && l == null) null else ContentBlock.Image(id, u, l, if (o.has("bt") && !o.isNull("bt")) o.optInt("bt") else null)
            } else ContentBlock.Text(id, o.optString("v"))
        }
        return list.ifEmpty { empty() }
    }

    fun encodeString(blocks: List<ContentBlock>): String = encode(blocks).toString()
    fun decodeString(s: String?): List<ContentBlock> = decode(s?.let { runCatching { JSONArray(it) }.getOrNull() })

    // ── ★ 12-17 비트 기본 이미지(AI 레슨 개설 전용) ──

    /** 첫 사진 자리를 비트 이미지로 — AI 초안에 사진이 없을 때만 부른다(서버 주소 그대로 · 올리지 않음). */
    fun aiPlanWithBeet(texts: List<String>, beetUrl: String, beetId: Int): List<ContentBlock> {
        val plan = aiPlan(texts, listOf(beetUrl))
        return plan.map { if (it is ContentBlock.Image) ContentBlock.Image(it.id, beetUrl, null, beetId) else it }
    }

    /** 비트 이미지 바꾸기 — 같은 자리 · 같은 id(자리 움직임 없음). */
    fun swapBeet(blocks: List<ContentBlock>, id: String, url: String, beetId: Int): List<ContentBlock> =
        blocks.map { if (it.id == id && it is ContentBlock.Image) ContentBlock.Image(id, url, null, beetId) else it }

    /** 비트 이미지 자리를 직접 고른 사진(앨범 · 촬영)으로 — 같은 자리, 비트 표시는 지운다. */
    fun replaceImage(blocks: List<ContentBlock>, id: String, src: String): List<ContentBlock> =
        blocks.map {
            if (it.id == id && it is ContentBlock.Image) {
                if (isLocal(src)) ContentBlock.Image(id, null, src) else ContentBlock.Image(id, src, null)
            } else it
        }

    /**
     * AI 초안 붙여넣기 순서 — 소개 → 1번 사진 → 이런 분께 → 2번 사진 → 커리큘럼 → 3번 사진 → 준비물 → 남은 사진 → 빈 글 칸(끝이 사진일 때).
     *   빈 글은 건너뛰되 사진 자리는 그대로(시안 register).
     */
    fun aiPlan(texts: List<String>, photos: List<String>): List<ContentBlock> = buildList {
        val ph = photos.take(MAX_PHOTOS)
        var used = 0
        texts.forEach { t ->
            if (t.isNotBlank()) {
                // 사진이 모자라 글이 이어지면 한 칸에 빈 줄로 잇는다(서버도 붙은 글 칸은 합친다).
                val p = lastOrNull()
                if (p is ContentBlock.Text) set(lastIndex, p.copy(value = p.value + "\n\n" + t)) else add(text(t))
            }
            ph.getOrNull(used)?.let { add(image(it)); used++ }
        }
        ph.drop(used).forEach { add(image(it)) }
        if (lastOrNull() !is ContentBlock.Text) add(text())
    }
}
