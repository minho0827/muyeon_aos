package com.muyeon.app.ui.style.write

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** 고른 사진에서 [cropRect] 를 잘라 파일로 — 시험에서는 가짜로 바꾼다. */
fun interface StyleCropExporter {
    /** @return 저장한 사진의 (폭, 높이). 실패면 null. */
    fun export(pick: StylePick, aspect: Float, state: StyleCropState, out: File): Pair<Int, Int>?
}

/**
 * ★ 2026-12-10 자르기 — 긴 변 2048 이하 JPEG.
 *   확대했으면 고른 원본(JPEG)에서 그 부분만 읽는다(앱에 둔 사진은 긴 변 2048 로 줄인 것이라 확대하면 흐리다).
 *   원본을 못 읽으면(앱을 다시 켜 권한이 사라짐 · HEIC) 앱에 둔 사진에서 자른다 — 자리는 같다.
 */
class BitmapStyleCropExporter(private val context: Context?) : StyleCropExporter {
    override fun export(pick: StylePick, aspect: Float, state: StyleCropState, out: File): Pair<Int, Int>? {
        val rect = cropRect(pick.width, pick.height, aspect, state)
        val zoomed = if (state.scale > 1f) runCatching { fromOrigin(pick, rect) }.getOrNull() else null
        val bmp = zoomed ?: fromFile(pick, rect) ?: return null
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        return (bmp.width to bmp.height).also { bmp.recycle() }
    }

    private fun fromFile(pick: StylePick, rect: StyleCropRect): Bitmap? {
        val src = BitmapFactory.decodeFile(pick.path) ?: return null
        val r = rect.toPixels(src.width, src.height)
        return finish(src, r, 0)
    }

    private fun fromOrigin(pick: StylePick, rect: StyleCropRect): Bitmap? {
        val resolver = (context ?: return null).contentResolver
        val uri = Uri.parse(pick.origin ?: return null)
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
        if (b.outMimeType != "image/jpeg" || b.outWidth <= 0 || b.outHeight <= 0) return null
        if (max(b.outWidth, b.outHeight) <= max(pick.width, pick.height)) return null
        val rotation = resolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        val turned = rotation == 90 || rotation == 270
        val aspect = if (turned) b.outHeight.toFloat() / b.outWidth else b.outWidth.toFloat() / b.outHeight
        if (abs(aspect / (pick.width.toFloat() / pick.height) - 1f) > ASPECT_TOLERANCE) return null // 같은 사진이 아니면 쓰지 않는다
        val r = rect.toRaw(rotation).toPixels(b.outWidth, b.outHeight)
        var sample = 1
        while (max(r[2], r[3]) / (sample * 2) >= MAX_PIXEL) sample *= 2
        return resolver.openInputStream(uri)?.use { s ->
            @Suppress("DEPRECATION")
            val decoder = BitmapRegionDecoder.newInstance(s, false) ?: return null
            try {
                val part = decoder.decodeRegion(
                    Rect(r[0], r[1], r[0] + r[2], r[1] + r[3]), BitmapFactory.Options().apply { inSampleSize = sample },
                ) ?: return null
                finish(part, intArrayOf(0, 0, part.width, part.height), rotation)
            } finally { decoder.recycle() }
        }
    }

    /** 잘라 내고(+ 바로 세우고) 긴 변을 [MAX_PIXEL] 이하로. */
    private fun finish(src: Bitmap, r: IntArray, rotation: Int): Bitmap {
        val m = Matrix()
        if (rotation != 0) m.postRotate(rotation.toFloat())
        val cut = Bitmap.createBitmap(src, r[0], r[1], r[2], r[3], m, true)
        if (cut !== src) src.recycle()
        val long = max(cut.width, cut.height)
        if (long <= MAX_PIXEL) return cut
        val k = MAX_PIXEL.toFloat() / long
        val small = Bitmap.createScaledBitmap(cut, (cut.width * k).roundToInt(), (cut.height * k).roundToInt(), true)
        if (small !== cut) cut.recycle()
        return small
    }

    private companion object {
        const val MAX_PIXEL = 2048
        const val JPEG_QUALITY = 90
        const val ASPECT_TOLERANCE = 0.01f
    }
}
