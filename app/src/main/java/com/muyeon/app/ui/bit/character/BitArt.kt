package com.muyeon.app.ui.bit.character

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

/** 비트 그림 조각 — 앱 한 벌 캐시(목록에 얼굴이 여럿이어도 한 번만 푼다). 작게 그릴 때는 반으로 줄여 푼다. */
internal object BitArt {
    private const val BOARD_PX = 496
    private const val CACHE_KB = 16 * 1024
    private val cache = object : LruCache<Long, ImageBitmap>(CACHE_KB) {
        override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }

    fun load(res: Resources, @DrawableRes id: Int, sizePx: Int): ImageBitmap {
        val sample = if (sizePx * 2 <= BOARD_PX) 2 else 1
        val key = id.toLong() shl 2 or sample.toLong()
        return cache.get(key) ?: BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inSampleSize = sample; inScaled = false })
            .asImageBitmap().also { cache.put(key, it) }
    }
}

@Composable
internal fun rememberBitArt(@DrawableRes id: Int, sizePx: Int): ImageBitmap {
    val res = LocalContext.current.resources
    return remember(id, sizePx) { BitArt.load(res, id, sizePx) }
}
