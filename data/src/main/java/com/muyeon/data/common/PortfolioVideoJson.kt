package com.muyeon.data.common

import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.PortfolioVideoLimits
import com.muyeon.domain.model.video.ThumbFit
import com.muyeon.domain.model.video.VideoRatios
import com.muyeon.domain.model.video.VideoScrap
import org.json.JSONArray
import org.json.JSONObject

/** ★ 2026-12-23 포트폴리오 영상 읽기·쓰기 — 이력서 data.portfolioVideos · 공개 프로필 · 찜 목록이 같이 쓴다. */
object PortfolioVideoJson {
    const val KEY = "portfolioVideos"

    /** 배열이 없으면 빈 목록. 필수 값(id·url·posterUrl·길이)이 없는 줄은 버린다. */
    fun list(o: JSONObject?): List<PortfolioVideo> = o?.optJSONArray(KEY)?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::from) }.take(PortfolioVideoLimits.MAX_COUNT)
    }.orEmpty()

    /** 칸 자체가 없으면 null(기존 값을 건드리지 않아야 할 때 구분). */
    fun listOrNull(o: JSONObject?): List<PortfolioVideo>? = if (o?.optJSONArray(KEY) == null) null else list(o)

    fun from(o: JSONObject): PortfolioVideo? {
        val id = o.text("id") ?: return null
        val url = o.text("url") ?: return null
        val poster = o.text("posterUrl") ?: return null
        val duration = o.num("duration", 0.0)
        if (duration <= 0) return null
        val start = o.num("start", 0.0)
        return PortfolioVideo(
            id = id, url = url, posterUrl = poster, title = o.text("title").orEmpty(),
            duration = duration, start = start, end = o.num("end", duration), coverAt = o.num("coverAt", start),
            width = o.num("width", 9.0).toInt(), height = o.num("height", 16.0).toInt(),
            ratio = o.text("ratio")?.takeIf { VideoRatios.aspect(it) != null },
            cropX = o.num("cropX", 0.5), cropY = o.num("cropY", 0.5),
            thumbX = o.num("thumbX", 0.5), thumbY = o.num("thumbY", 0.3), thumbZoom = o.num("thumbZoom", 1.0),
            thumbFit = if (o.optString("thumbFit") == "FIT") ThumbFit.FIT else ThumbFit.FILL,
            hidden = o.optBoolean("hidden", false),
            createdAt = o.text("createdAt").orEmpty(),
        ).normalized()
    }

    fun toJson(list: List<PortfolioVideo>): JSONArray = JSONArray().apply { list.forEach { put(toJson(it)) } }

    fun toJson(video: PortfolioVideo): JSONObject {
        val v = video.normalized()
        return JSONObject()
            .put("id", v.id).put("url", v.url).put("posterUrl", v.posterUrl).put("title", v.title)
            .put("duration", v.duration).put("start", v.start).put("end", v.end).put("coverAt", v.coverAt)
            .put("width", v.width).put("height", v.height).put("ratio", v.ratio ?: JSONObject.NULL)
            .put("cropX", v.cropX).put("cropY", v.cropY)
            .put("thumbX", v.thumbX).put("thumbY", v.thumbY).put("thumbZoom", v.thumbZoom).put("thumbFit", v.thumbFit.name)
            .put("hidden", v.hidden).put("createdAt", v.createdAt)
    }

    fun scraps(body: String): List<VideoScrap> {
        val t = body.trim()
        val a = if (t.startsWith("[")) JSONArray(t) else JSONObject(t.ifEmpty { "{}" }).optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.text("videoId") ?: return@mapNotNull null
            val video = o.optJSONObject("video")?.let(::from)
            VideoScrap(
                ownerId = o.optLong("ownerId"), videoId = id, ownerName = o.text("ownerName").orEmpty(),
                ownerImage = o.text("ownerImage"), ownerRole = o.text("ownerRole") ?: "TEACHER",
                genre = o.text("genre"), region = o.text("region"),
                hidden = o.optBoolean("hidden", false) || video == null, video = video,
            )
        }
    }

    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else opt(key)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    private fun JSONObject.num(key: String, default: Double): Double = optDouble(key, default).takeIf { it.isFinite() } ?: default
}
