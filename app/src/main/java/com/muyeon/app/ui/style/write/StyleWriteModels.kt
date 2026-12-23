package com.muyeon.app.ui.style.write

import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import org.json.JSONArray
import org.json.JSONObject

/*
 * ★ 2026-12-06 스타일 올리기 흐름(계획: Muyeon/docs/style-upload-flow-plan-2026-12-06.md)
 *   사진 고르기 → 상품 태그 → 글쓰기 → [등록](띠에서 올리기). 고치기는 태그 단계부터.
 */

enum class StyleWriteStep { PICK, TAG, COMPOSE }

/** 사진 틀 비율(폭/높이) — 첫 사진 비율이 글 전체 비율. 알약 글자는 서버·iOS 와 같은 "1:1·3:4·4:3". */
enum class StyleRatio(val aspect: Float, val label: String) {
    SQUARE(1f, "1:1"),
    PORTRAIT(3f / 4f, "3:4"),
    LANDSCAPE(4f / 3f, "4:3");

    companion object {
        fun of(name: String?): StyleRatio = entries.firstOrNull { it.name == name } ?: PORTRAIT

        /** 사진 하나에 가장 가까운 비율(고치기로 연 글의 틀). */
        fun nearest(aspect: Float): StyleRatio = entries.minBy { kotlin.math.abs(it.aspect - aspect) }
    }
}

/** 사진 고르기 격자 한 칸 — 시스템 사진 고르기로 받은 사진을 앱 캐시에 줄여 둔 것. [id] 는 이번 글 안에서 고유. */
data class StylePick(
    val id: String, val path: String, val width: Int, val height: Int,
    /** 시스템 고르기가 준 원본 주소 — 이번 실행 동안만 읽을 수 있어 쓰던 글에는 두지 않는다(확대해 자를 때만 쓴다). */
    val origin: String? = null,
) {
    val uri: String get() = fileUri(path)
}

fun fileUri(path: String): String = if (path.startsWith("file:")) path else "file://$path"

/** 기기 안 사진인가(아직 안 올림). */
fun isLocalPhoto(url: String): Boolean = url.startsWith("file:") || url.startsWith("content:") || url.startsWith("/")

/**
 * 사진 고르기 — 다음 [고르기] 결과.
 *   [multi] 가 꺼져 있으면 누른 사진 하나만. 켜져 있으면 번호 순서대로 최대 [max] 장.
 *   누른 사진은 늘 크게 보기([preview])로. 이미 고른 사진을 크게 보는 중에 다시 누르면 빼기.
 */
data class StylePickSelection(val selected: List<String>, val preview: String?, val multi: Boolean) {
    /** @return 새 상태와 한도에 걸렸는지. */
    fun tap(id: String, max: Int): Pair<StylePickSelection, Boolean> {
        if (!multi) return copy(selected = listOf(id), preview = id) to false
        return when {
            id !in selected -> if (selected.size >= max) copy(preview = id) to true else copy(selected = selected + id, preview = id) to false
            preview != id -> copy(preview = id) to false
            selected.size == 1 -> this to false // 마지막 한 장은 빼지 않는다(크게 보는 사진이 늘 있다)
            else -> {
                val rest = selected - id
                copy(selected = rest, preview = rest.last()) to false
            }
        }
    }

    fun setMulti(on: Boolean): StylePickSelection = when {
        on == multi -> this
        on -> copy(multi = true, selected = listOfNotNull(preview))
        else -> copy(multi = false, selected = listOfNotNull(preview ?: selected.lastOrNull()))
    }

    /** 시스템 고르기로 새로 들어온 사진들 — 여러 장이면 여러 장 고르기를 켜고 순서대로 넣는다. */
    fun added(ids: List<String>, max: Int): StylePickSelection {
        if (ids.isEmpty()) return this
        if (ids.size == 1 && !multi) return copy(selected = ids, preview = ids.first())
        val base = if (multi) selected else emptyList()
        val next = (base + ids).distinct().take(max)
        return copy(multi = true, selected = next, preview = ids.firstOrNull { it in next } ?: preview)
    }

    fun numberOf(id: String): Int? = selected.indexOf(id).takeIf { it >= 0 }?.plus(1)

    companion object {
        val EMPTY = StylePickSelection(emptyList(), null, false)
    }
}

/**
 * 기기에 임시 저장하는 쓰던 글 — 다음에 [+]를 누르면 이어 쓸지 묻는다(파일은 cacheDir, 값은 JSON).
 *   [sources] 는 [images] 와 같은 순서의 고르기 칸 id(사진 고르기로 돌아가 다시 [다음]을 눌러도 태그를 지킨다).
 */
data class StyleDraftSnapshot(
    val step: StyleWriteStep,
    val ratio: StyleRatio,
    val picks: List<StylePick>,
    val selection: StylePickSelection,
    val croppedRatio: StyleRatio?,
    val sources: List<String>,
    val images: List<StyleImage>,
    val title: String,
    val body: String,
    val genre: String?,
    val styles: List<String>,
    val heightCm: Int?,
    val weightKg: Int?,
    /** ★ 12-10 사진마다 지금 자르기 상태(고르기 칸 id → 상태). 없으면 기본. */
    val crops: Map<String, StyleCropState> = emptyMap(),
    /** ★ 12-10 [images] 를 자를 때 쓴 상태 — 지금 상태와 다르면 [다음]에서 다시 자른다. */
    val appliedCrops: Map<String, StyleCropState> = emptyMap(),
    /** ★ 12-23 카테고리("" = 스타일). */
    val section: String = "",
) {
    val hasContent: Boolean
        get() = picks.isNotEmpty() || images.isNotEmpty() || title.isNotBlank() || body.isNotBlank()

    /**
     * [다음]으로 넘긴 사진(잘라 둔 사진)이 하나라도 있나 — ★ 12-06 iOS a4b8a61 과 같게, 이것이 0장이면
     *   쓰던 글을 저장하지 않고(있던 것도 지움), 읽을 때도 없는 것으로 본다. 고르기만 한 사진(picks)은 세지 않는다.
     */
    val hasPhotos: Boolean get() = images.isNotEmpty()

    /** [나가기]로 쓰던 글을 남길 수 있나 — 새 글이고 넘긴 사진이 있을 때만. 아니면 "작성 중인 내용이 사라져요" 창. */
    fun canKeepDraft(isEdit: Boolean): Boolean = !isEdit && hasPhotos

    /**
     * 기기에서 사라진 사진(cacheDir 는 OS 가 지울 수 있다)을 뺀 쓰던 글. 넘긴 사진이 하나도 안 남으면 null(= 쓰던 글 없음).
     *   [pickExists] 는 고른 사진 파일 경로, [localImageExists] 는 기기 사진 주소(file://)를 받는다.
     */
    fun withoutMissing(pickExists: (String) -> Boolean, localImageExists: (String) -> Boolean): StyleDraftSnapshot? {
        val keptPicks = picks.filter { pickExists(it.path) }
        val keep = images.indices.filter { i -> images[i].photo.url.let { u -> !isLocalPhoto(u) || localImageExists(u) } }
        val d = copy(
            picks = keptPicks,
            selection = selection.copy(
                selected = selection.selected.filter { id -> keptPicks.any { it.id == id } },
                preview = selection.preview?.takeIf { id -> keptPicks.any { it.id == id } } ?: keptPicks.firstOrNull()?.id,
            ),
            images = keep.map { images[it] },
            sources = keep.mapNotNull { sources.getOrNull(it) },
        ).let { if (it.images.isEmpty() && it.step != StyleWriteStep.PICK) it.copy(step = StyleWriteStep.PICK) else it }
        return d.takeIf { it.hasPhotos }
    }

    fun toDraft() = StyleDraft(body, images, title.ifBlank { null }, genre, styles, heightCm, weightKg, section = section)
}

/** 쓰던 글 JSON — 기기 안에만 둔다(서버와 상관없는 모양). 못 읽으면 null. */
object StyleDraftCodec {
    private const val VERSION = 1

    fun encode(d: StyleDraftSnapshot): String = JSONObject().apply {
        put("v", VERSION)
        put("step", d.step.name)
        put("ratio", d.ratio.name)
        d.croppedRatio?.let { put("croppedRatio", it.name) }
        put("picks", JSONArray().apply { d.picks.forEach { p -> put(JSONObject().put("id", p.id).put("path", p.path).put("w", p.width).put("h", p.height)) } })
        put("selected", JSONArray(d.selection.selected))
        d.selection.preview?.let { put("preview", it) }
        put("multi", d.selection.multi)
        put("sources", JSONArray(d.sources))
        put("images", JSONArray().apply { d.images.forEach { put(imageJson(it)) } })
        put("title", d.title)
        put("body", d.body)
        d.genre?.let { put("genre", it) }
        put("styles", JSONArray(d.styles))
        d.heightCm?.let { put("heightCm", it) }
        d.weightKg?.let { put("weightKg", it) }
        put("section", d.section)
        put("crops", cropsJson(d.crops))
        put("appliedCrops", cropsJson(d.appliedCrops))
    }.toString()

    fun decode(json: String?): StyleDraftSnapshot? = runCatching {
        val o = JSONObject(json ?: return null)
        if (o.optInt("v") != VERSION) return null
        val picks = o.optJSONArray("picks").objects().mapNotNull { p ->
            val id = p.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val path = p.optString("path").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            StylePick(id, path, p.optInt("w"), p.optInt("h"))
        }
        StyleDraftSnapshot(
            step = runCatching { StyleWriteStep.valueOf(o.optString("step")) }.getOrDefault(StyleWriteStep.PICK),
            ratio = StyleRatio.of(o.optString("ratio")),
            picks = picks,
            selection = StylePickSelection(o.optJSONArray("selected").strings(), o.optString("preview").takeIf { it.isNotEmpty() }, o.optBoolean("multi")),
            croppedRatio = o.optString("croppedRatio").takeIf { it.isNotEmpty() }?.let { StyleRatio.of(it) },
            sources = o.optJSONArray("sources").strings(),
            images = o.optJSONArray("images").objects().mapNotNull { imageOf(it) },
            title = o.optString("title"),
            body = o.optString("body"),
            genre = o.optString("genre").takeIf { it.isNotEmpty() },
            styles = o.optJSONArray("styles").strings(),
            heightCm = if (o.has("heightCm")) o.optInt("heightCm") else null,
            weightKg = if (o.has("weightKg")) o.optInt("weightKg") else null,
            crops = cropsOf(o.optJSONObject("crops")),
            appliedCrops = cropsOf(o.optJSONObject("appliedCrops")),
            section = o.optString("section"),
        )
    }.getOrNull()

    private fun cropsJson(m: Map<String, StyleCropState>) = JSONObject().apply {
        m.forEach { (id, c) -> put(id, JSONObject().put("s", c.scale.toDouble()).put("x", c.cx.toDouble()).put("y", c.cy.toDouble())) }
    }

    /** 옛 쓰던 글에는 없다 — 빈 값(모두 기본 상태). */
    private fun cropsOf(o: JSONObject?): Map<String, StyleCropState> = buildMap {
        o?.keys()?.forEach { id ->
            val c = o.optJSONObject(id) ?: return@forEach
            put(id, StyleCropState(c.optDouble("s", 1.0).toFloat(), c.optDouble("x", 0.5).toFloat(), c.optDouble("y", 0.5).toFloat()))
        }
    }

    private fun imageJson(img: StyleImage) = JSONObject().apply {
        put("url", img.photo.url)
        put("w", img.photo.width)
        put("h", img.photo.height)
        put("tags", JSONArray().apply { img.tags.forEach { put(tagJson(it)) } })
    }

    private fun imageOf(o: JSONObject): StyleImage? {
        val url = o.optString("url").takeIf { it.isNotEmpty() } ?: return null
        return StyleImage(StylePhoto(url, o.optInt("w"), o.optInt("h")), o.optJSONArray("tags").objects().mapNotNull { tagOf(it) })
    }

    private fun tagJson(t: StyleTag) = JSONObject().apply {
        t.id?.let { put("id", it) }
        t.name?.let { put("name", it) }
        t.brand?.let { put("brand", it) }
        put("url", t.url)
        put("x", t.x.toDouble())
        put("y", t.y.toDouble())
        put("side", t.bubbleSide)
        t.brandLogoUrl?.let { put("logo", it) }
        t.newBrandLogo?.let { put("newLogo", it) }
        t.productImage?.let { put("productImage", it) }
        t.price?.let { put("price", it) }
        t.category?.let { put("category", it) }
    }

    private fun tagOf(o: JSONObject): StyleTag? {
        fun str(k: String) = o.optString(k).takeIf { o.has(k) && it.isNotEmpty() }
        return StyleTag(
            id = if (o.has("id")) o.optLong("id") else null,
            name = str("name"), brand = str("brand"), url = o.optString("url"),
            x = o.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f), y = o.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
            bubbleSide = str("side") ?: StyleTag.SIDE_AUTO,
            brandLogoUrl = str("logo"), newBrandLogo = str("newLogo"), productImage = str("productImage"),
            price = if (o.has("price")) o.optInt("price") else null, category = str("category"),
        )
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }
}

/**
 * ★ 12-06 쓰던 글 저장 문지기 — [삭제하고 나가기] 뒤에 늦게 오는 저장(화면 닫힘 중 ON_STOP, 끝나지 않은 사진 작업)이
 *   지운 글을 다시 만들지 않게 한다. 나간 뒤에는 어떤 저장도 하지 않는다.
 *   [owned] 는 프로세스가 죽었다 살아나도 이어지도록 밖(SavedStateHandle)에 둔다.
 */
class StyleDraftGate(private val readOwned: () -> Boolean, private val writeOwned: (Boolean) -> Unit) {
    enum class Action { SAVE, DELETE, NONE }

    var owned: Boolean
        get() = readOwned()
        set(v) = writeOwned(v)

    /** 나갔나 — 한 번 나가면 이 화면에서는 다시 저장하지 않는다. */
    var closed: Boolean = false
        private set

    /**
     * 백그라운드로 갈 때·단계 바꿀 때 저장. SAVE 는 saveDraft 로 — 넘긴 사진이 없으면 JSON 만 지운다
     *   (고르기 사진 파일은 지금 쓰는 중이라 폴더는 두고).
     */
    fun persistAction(isEdit: Boolean, @Suppress("UNUSED_PARAMETER") snap: StyleDraftSnapshot): Action =
        if (isEdit || closed || !owned) Action.NONE else Action.SAVE

    /** [나가기](keep) · [삭제하고 나가기]. 두 번째부터는 아무것도 하지 않는다. */
    fun leaveAction(isEdit: Boolean, keep: Boolean, snap: StyleDraftSnapshot): Action {
        if (closed) return Action.NONE
        closed = true
        if (isEdit || !owned) return Action.NONE
        owned = false
        return if (keep && snap.hasPhotos) Action.SAVE else Action.DELETE
    }
}
