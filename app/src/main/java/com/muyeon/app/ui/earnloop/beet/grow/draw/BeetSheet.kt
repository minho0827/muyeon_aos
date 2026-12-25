package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetSolid
import com.muyeon.app.ui.earnloop.beet.grow.motion.RowEnds

/** 읽어 둔 그림 한 장과 그 윤곽 · 두께. */
internal class BeetPicture(val bitmap: Bitmap, val ends: RowEnds?, val solid: BeetSolid?)

/** 비트 하나의 그림들. */
internal class BeetSheet(val look: BeetLook, val body: BeetPicture, val half: BeetPicture?) { val halfRight = half?.ends?.mirrored() }

/** 그림 창고 — 읽기와 윤곽 · 두께 계산은 뒤에서 한 번만. */
internal object BeetSheets {
    private val cache = object : LruCache<Int, BeetPicture>(40 * 1024) { override fun sizeOf(key: Int, value: BeetPicture) = value.bitmap.byteCount / 1024 }

    fun cached(look: BeetLook): BeetSheet? {
        val body = cache.get(look.body) ?: return null
        return BeetSheet(look, body, look.half?.let { cache.get(it) ?: return null })
    }

    fun load(context: Context, look: BeetLook): BeetSheet = BeetSheet(look, read(context, look.body, look), look.half?.let { read(context, it, look) })

    @Synchronized private fun read(context: Context, @DrawableRes id: Int, look: BeetLook): BeetPicture = cache.get(id) ?: run {
        val bitmap = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        val alpha = outline(bitmap)
        val solid = { i: Int, j: Int -> alpha[j * RowEnds.COLS + i] > 105 }
        BeetPicture(bitmap, if (look.half != null) RowEnds.of(solid) else null, if (look.half == null) BeetSolid.of(solid) else null).also { cache.put(id, it) }
    }

    /** 190×210 칸의 진하기(0~255). */
    private fun outline(b: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(b, RowEnds.COLS, RowEnds.ROWS, true)
        val px = IntArray(RowEnds.COLS * RowEnds.ROWS); small.getPixels(px, 0, RowEnds.COLS, 0, 0, RowEnds.COLS, RowEnds.ROWS)
        if (small !== b) small.recycle()
        return IntArray(px.size) { px[it] ushr 24 }
    }
}
