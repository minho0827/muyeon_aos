package com.muyeon.domain.model.video

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * ★ 2026-12-23 프로필 포트폴리오 영상(강사·무용수) — 한 사람 최대 3개(숨긴 것 포함).
 *  서버 portfolio-videos.rules.ts · iOS PortfolioVideo.swift 와 같은 필드·기본값이다. 이름을 바꾸면 셋 다 바꾼다.
 *  구간·비율·썸네일은 숫자로만 저장한다 — 영상 파일은 그대로라 고쳐도 다시 올리지 않는다.
 */
data class PortfolioVideo(
    val id: String,
    val url: String,
    /** 표지 — 고른 장면을 [ratio]·[cropX]·[cropY] 대로 자른 그림. 썸네일 자리(thumb*)는 이 그림 위에서 계산한다. */
    val posterUrl: String,
    val title: String = "",
    /** 올린 파일 전체 길이(초). start·end 는 이 안에서만 움직인다. */
    val duration: Double,
    val start: Double = 0.0,
    val end: Double = duration,
    /** 표지로 고른 장면(올린 파일 기준 초). 직접 고르지 않았으면 start 와 같다. */
    val coverAt: Double = start,
    val width: Int = 9,
    val height: Int = 16,
    /** 재생 화면 비율. null = 원본 그대로. */
    val ratio: String? = null,
    /** 비율을 바꿨을 때 남길 자리(0=왼쪽·위, 1=오른쪽·아래). */
    val cropX: Double = 0.5,
    val cropY: Double = 0.5,
    val thumbX: Double = 0.5,
    val thumbY: Double = 0.3,
    val thumbZoom: Double = 1.0,
    val thumbFit: ThumbFit = ThumbFit.FILL,
    val hidden: Boolean = false,
    val createdAt: String = "",
) {
    /** 재생에 쓰는 길이(초). */
    val playSeconds: Double get() = (end - start).coerceAtLeast(0.0)

    /** 올린 영상의 원래 가로÷세로. */
    val sourceAspect: Double get() = if (width > 0 && height > 0) width.toDouble() / height else 9.0 / 16

    /** 재생 화면·표지의 가로÷세로. */
    val frameAspect: Double get() = VideoRatios.aspect(ratio) ?: sourceAspect

    /** 저장 전 정리 — 서버 normalize 와 같은 범위·반올림(소수 셋째 자리). */
    fun normalized(): PortfolioVideo {
        val d = duration.coerceIn(0.0, PortfolioVideoLimits.MAX_SECONDS + 1.0)
        val minLen = min(PortfolioVideoLimits.MIN_SECONDS, d)
        val s = start.coerceIn(0.0, d - minLen)
        val e = end.coerceIn(s + minLen, d)
        return copy(
            title = cleanTitle(title),
            duration = r3(d), start = r3(s), end = r3(e), coverAt = r3(coverAt.coerceIn(0.0, d)),
            ratio = ratio.takeIf { VideoRatios.aspect(it) != null },
            cropX = r3(cropX.coerceIn(0.0, 1.0)), cropY = r3(cropY.coerceIn(0.0, 1.0)),
            thumbX = r3(thumbX.coerceIn(0.0, 1.0)), thumbY = r3(thumbY.coerceIn(0.0, 1.0)),
            thumbZoom = r3(thumbZoom.coerceIn(1.0, PortfolioVideoLimits.MAX_ZOOM)),
        )
    }

    /** 새 표지를 올려야 하나 — 표지 장면·비율·남길 자리가 바뀌었을 때만(썸네일 값·제목은 아니다). */
    fun coverDiffers(o: PortfolioVideo): Boolean =
        r3(coverAt) != r3(o.coverAt) || ratio != o.ratio || r3(cropX) != r3(o.cropX) || r3(cropY) != r3(o.cropY)

    companion object {
        fun r3(n: Double): Double = round(n * 1000) / 1000

        /** 제목 — 빈칸 여러 개는 하나로, 30자(이모지 등 두 칸짜리 글자는 하나로 센다). */
        fun cleanTitle(s: String): String = limitTitle(s.replace(Regex("\\s+"), " ").trim())

        fun limitTitle(s: String): String {
            val max = PortfolioVideoLimits.TITLE_MAX
            return if (s.codePointCount(0, s.length) <= max) s else s.substring(0, s.offsetByCodePoints(0, max))
        }
    }
}

enum class ThumbFit { FILL, FIT }

object PortfolioVideoLimits {
    const val MAX_COUNT = 3
    const val MIN_SECONDS = 3.0
    const val MAX_SECONDS = 60.0
    const val TITLE_MAX = 30
    const val MAX_ZOOM = 3.0
}

/** 비율 고르기 — 화면 순서 그대로(null = 원본). */
object VideoRatios {
    val OPTIONS: List<String?> = listOf(null, "9:16", "3:4", "1:1", "16:9")

    fun aspect(ratio: String?): Double? = when (ratio) {
        "9:16" -> 9.0 / 16
        "3:4" -> 3.0 / 4
        "1:1" -> 1.0
        "16:9" -> 16.0 / 9
        else -> null
    }
}

/** 찜한 영상 한 줄(GET /me/video-scraps). 숨겼거나 지운 영상이면 [hidden] 이고 [video] 가 없다. */
data class VideoScrap(
    val ownerId: Long,
    val videoId: String,
    val ownerName: String,
    val ownerImage: String?,
    /** TEACHER | DANCER */
    val ownerRole: String,
    val genre: String?,
    val region: String?,
    val hidden: Boolean,
    val video: PortfolioVideo?,
)

/** 화면 안 네모 자리(px 또는 dp — 넣은 단위 그대로). */
data class VideoBox(val left: Double, val top: Double, val width: Double, val height: Double)

/** 비율·자리 계산 — 시제품 app.js place()·fitR() 와 같은 식. 썸네일·표지·재생 화면이 모두 이것만 쓴다. */
object VideoGeometry {
    /** [aspect] 네모를 W×H 안에 남김없이 넣는다(가운데). */
    fun fit(aspect: Double, w: Double, h: Double): VideoBox {
        val bw = min(w, h * aspect)
        val bh = bw / aspect
        return VideoBox((w - bw) / 2, (h - bh) / 2, bw, bh)
    }

    /** [aspect] 그림으로 W×H 를 꽉 채운다. x·y = 남길 자리(0~1), zoom = 더 키우기. 넘친 만큼 왼쪽·위로 민다. */
    fun cover(aspect: Double, w: Double, h: Double, x: Double, y: Double, zoom: Double = 1.0): VideoBox {
        val bw = max(w, h * aspect) * zoom
        val bh = bw / aspect
        return VideoBox(-(bw - w) * x, -(bh - h) * y, bw, bh)
    }

    /** 원본(sw×sh)에서 [aspect] 로 잘라 낼 자리 — 표지 만들기. */
    fun crop(sw: Double, sh: Double, aspect: Double, x: Double, y: Double): VideoBox {
        val w = min(sw, sh * aspect)
        val h = w / aspect
        return VideoBox((sw - w) * x, (sh - h) * y, w, h)
    }

    /** 끌기 — 움직일 여유([room])가 1 넘게 있을 때만 자리를 옮긴다. */
    fun drag(origin: Double, delta: Double, room: Double): Double =
        if (room > 1) (origin + delta / room).coerceIn(0.0, 1.0) else origin
}

/** 구간(초) — [lo]~[hi] 안에서 3~60초. 손잡이 끌기·가운데 끌기 규칙. */
data class TrimRange(val lo: Double, val hi: Double, val start: Double, val end: Double) {
    val length: Double get() = end - start
    private val minLen: Double get() = min(PortfolioVideoLimits.MIN_SECONDS, hi - lo)
    /** 올린 파일은 인코딩 때문에 60.02초쯤일 수 있다 — 그 전체는 그대로 쓰게 둔다. */
    private val maxLen: Double get() = if (hi - lo <= PortfolioVideoLimits.MAX_SECONDS + 1) hi - lo else PortfolioVideoLimits.MAX_SECONDS

    fun moveStart(to: Double): TrimRange = copy(start = to.coerceIn(max(lo, end - maxLen), end - minLen))
    fun moveEnd(to: Double): TrimRange = copy(end = to.coerceIn(start + minLen, min(hi, start + maxLen)))
    fun slide(toStart: Double): TrimRange {
        val len = length
        val s = toStart.coerceIn(lo, max(lo, hi - len))
        return copy(start = s, end = s + len)
    }

    companion object {
        /** 새로 고른 영상 — 앞에서부터 최대 60초. */
        fun initial(duration: Double) = TrimRange(0.0, duration, 0.0, min(duration, PortfolioVideoLimits.MAX_SECONDS))
    }
}
