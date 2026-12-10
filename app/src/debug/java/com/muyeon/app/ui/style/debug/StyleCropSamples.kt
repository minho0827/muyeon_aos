package com.muyeon.app.ui.style.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File

/**
 * ★ 2026-12-10 디버그 전용 시험 사진 — 네 칸 색(1 빨강 · 2 초록 · 3 파랑 · 4 노랑) + 10% 격자 + 모서리 번호 1~4 + 흰 테두리.
 *   원본이 2048 보다 커서 확대해 자를 때 원본을 읽는 길도 지난다.
 */
object StyleCropSamples {
    enum class Kind(val w: Int, val h: Int) {
        PORTRAIT(2400, 3200), TALL(1800, 3200), LANDSCAPE(3200, 2400), SQUARE(2400, 2400), PANORAMA(4800, 1600)
    }

    val QUADRANTS = intArrayOf(Color.rgb(220, 60, 60), Color.rgb(60, 170, 80), Color.rgb(60, 90, 220), Color.rgb(235, 200, 50))

    fun kinds(name: String): List<Kind> = Kind.entries.filter { name == "all" || it.name.equals(name, ignoreCase = true) }.ifEmpty { Kind.entries }

    fun file(cacheDir: File, kind: Kind): File {
        val f = File(File(cacheDir, "style_crop_samples").apply { mkdirs() }, "${kind.name.lowercase()}_v1.jpg")
        if (f.exists()) return f
        val bmp = draw(kind.w, kind.h)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        bmp.recycle()
        return f
    }

    private fun draw(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..3) {
            p.color = QUADRANTS[i]
            val x = (i % 2) * w / 2f
            val y = (i / 2) * h / 2f
            c.drawRect(x, y, x + w / 2f, y + h / 2f, p)
        }
        p.color = Color.argb(150, 255, 255, 255)
        p.strokeWidth = 6f
        for (i in 1..9) {
            c.drawLine(w * i / 10f, 0f, w * i / 10f, h.toFloat(), p)
            c.drawLine(0f, h * i / 10f, w.toFloat(), h * i / 10f, p)
        }
        p.color = Color.WHITE
        p.style = Paint.Style.STROKE
        p.strokeWidth = 24f
        c.drawRect(12f, 12f, w - 12f, h - 12f, p)
        p.style = Paint.Style.FILL
        p.textSize = minOf(w, h) / 7f
        p.isFakeBoldText = true
        p.textAlign = Paint.Align.CENTER
        val m = p.textSize
        listOf(m to m * 1.3f, w - m to m * 1.3f, m to h - m * 0.6f, w - m to h - m * 0.6f).forEachIndexed { i, (x, y) -> c.drawText("${i + 1}", x, y, p) }
        c.drawText("${w}x$h", w / 2f, h / 2f, p)
        return bmp
    }
}
