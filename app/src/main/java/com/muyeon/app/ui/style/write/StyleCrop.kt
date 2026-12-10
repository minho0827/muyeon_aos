package com.muyeon.app.ui.style.write

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * ★ 2026-12-10 보이는 그대로 자르기 — 미리보기와 내보내기가 함께 쓰는 계산(화면·파일과 상관없는 순수 함수, iOS 와 같은 값).
 *   자르는 곳은 [cropRect] 하나뿐이다. 미리보기는 이 사각형을 그리고, 내보내기는 이 사각형을 자른다.
 */

/** 사진 한 장의 자르기 상태 — 확대 배율과 가운데 점(방향을 바로 세운 원본 안의 비율 0~1). */
data class StyleCropState(val scale: Float = 1f, val cx: Float = 0.5f, val cy: Float = 0.5f) {
    companion object {
        val DEFAULT = StyleCropState()
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 3f
        /** 손가락을 대고 있는 동안만 — 떼면 [MIN_SCALE] 로 되돌아간다. */
        const val UNDER_SCALE = 0.7f
    }
}

/** 원본 안의 비율 사각형(0~1). */
data class StyleCropRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    /** 원본 [w]×[h] 의 픽셀 — (left, top, width, height). 늘 사진 안. */
    fun toPixels(w: Int, h: Int): IntArray {
        val pw = (width * w).roundToInt().coerceIn(1, max(1, w))
        val ph = (height * h).roundToInt().coerceIn(1, max(1, h))
        return intArrayOf((left * w).roundToInt().coerceIn(0, max(0, w - pw)), (top * h).roundToInt().coerceIn(0, max(0, h - ph)), pw, ph)
    }

    /** 방향을 바로 세운 사진의 사각형 → 파일에 누워 있는 원본의 사각형. [rotation] = 바로 세우려고 시계 방향으로 돌리는 각도. */
    fun toRaw(rotation: Int): StyleCropRect = when (rotation) {
        90 -> StyleCropRect(top, 1f - left - width, height, width)
        180 -> StyleCropRect(1f - left - width, 1f - top - height, width, height)
        270 -> StyleCropRect(1f - top - height, left, height, width)
        else -> this
    }

    companion object {
        val FULL = StyleCropRect(0f, 0f, 1f, 1f)
    }
}

/** 배율 1 의 크기(비율) — 사진 안에 들어가는 [aspect](폭/높이) 의 가장 큰 사각형. */
private fun baseSize(imgW: Int, imgH: Int, aspect: Float): Pair<Float, Float> {
    val cur = imgW.toFloat() / imgH
    return if (cur > aspect) (aspect / cur) to 1f else 1f to (cur / aspect)
}

private fun known(imgW: Int, imgH: Int, aspect: Float) = imgW > 0 && imgH > 0 && aspect > 0f

/** 쓸 수 있는 상태로 — 배율 1~3, 사각형이 사진 밖으로 나가지 않게 가운데를 민다. */
fun StyleCropState.valid(imgW: Int, imgH: Int, aspect: Float): StyleCropState {
    if (!known(imgW, imgH, aspect)) return StyleCropState.DEFAULT
    val s = scale.coerceIn(StyleCropState.MIN_SCALE, StyleCropState.MAX_SCALE)
    val (bw, bh) = baseSize(imgW, imgH, aspect)
    val hw = bw / s / 2f
    val hh = bh / s / 2f
    return StyleCropState(s, cx.coerceIn(hw, max(hw, 1f - hw)), cy.coerceIn(hh, max(hh, 1f - hh)))
}

/** 잘라 낼 사각형(원본 안의 비율). */
fun cropRect(imgW: Int, imgH: Int, aspect: Float, state: StyleCropState): StyleCropRect {
    if (!known(imgW, imgH, aspect)) return StyleCropRect.FULL
    val v = state.valid(imgW, imgH, aspect)
    val (bw, bh) = baseSize(imgW, imgH, aspect)
    val w = bw / v.scale
    val h = bh / v.scale
    return StyleCropRect(v.cx - w / 2f, v.cy - h / 2f, w, h)
}

/** 미리보기 틀에 사진을 그리는 자리 — 배율 1 의 크기(px)와 확대·이동. 가운데는 틀 가운데. */
data class StyleCropPlacement(val imageW: Float, val imageH: Float, val scale: Float, val dx: Float, val dy: Float)

/** 배율 1 에서 틀을 꽉 채우는 사진 크기(px). */
fun cropImageSize(imgW: Int, imgH: Int, frameW: Float, frameH: Float): Pair<Float, Float> {
    if (imgW <= 0 || imgH <= 0) return frameW to frameH
    val a = imgW.toFloat() / imgH
    val w = max(frameW, frameH * a)
    return w to w / a
}

fun cropPlacement(imgW: Int, imgH: Int, frameW: Float, frameH: Float, state: StyleCropState): StyleCropPlacement {
    val (w, h) = cropImageSize(imgW, imgH, frameW, frameH)
    return StyleCropPlacement(w, h, state.scale, (0.5f - state.cx) * w * state.scale, (0.5f - state.cy) * h * state.scale)
}

/**
 * 손가락 한 번 움직임 — [gx]·[gy] 는 틀 가운데에서 잰 앞 손가락 중심(px). 그 아래 사진 점이 손가락을 따라간다.
 *   누르는 동안은 밖으로 조금 나가거나(가운데 0~1) 작아져도(0.7) 되고, 떼면 [valid] 로 되돌린다.
 */
fun StyleCropState.moved(
    imgW: Int, imgH: Int, frameW: Float, frameH: Float, zoom: Float, panX: Float, panY: Float, gx: Float, gy: Float,
): StyleCropState {
    val (w, h) = cropImageSize(imgW, imgH, frameW, frameH)
    if (w <= 0f || h <= 0f) return this
    val s = (scale * zoom).coerceIn(StyleCropState.UNDER_SCALE, StyleCropState.MAX_SCALE)
    val px = cx + gx / (w * scale)
    val py = cy + gy / (h * scale)
    return StyleCropState(s, (px - (gx + panX) / (w * s)).coerceIn(0f, 1f), (py - (gy + panY) / (h * s)).coerceIn(0f, 1f))
}

/** 자르기가 바뀐 뒤 태그 자리(0~1) — 사진 속 같은 점. 틀 밖으로 나가면 가장자리로(태그는 지우지 않는다). */
fun remapTagPoint(x: Float, y: Float, old: StyleCropRect, new: StyleCropRect): Pair<Float, Float> {
    fun one(v: Float, o: Float, os: Float, n: Float, ns: Float) = if (ns <= 0f) v else ((o + v * os - n) / ns).coerceIn(0f, 1f)
    return one(x, old.left, old.width, new.left, new.width) to one(y, old.top, old.height, new.top, new.height)
}

/** 접근성·시험이 읽는 배율 글자 — "1.0". */
fun StyleCropState.scaleLabel(): String = String.format(java.util.Locale.US, "%.1f", abs(scale))
