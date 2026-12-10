package com.muyeon.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.style.debug.StyleCropDebugActivity
import com.muyeon.app.ui.style.write.BitmapStyleCropExporter
import com.muyeon.app.ui.style.write.StyleCropState
import com.muyeon.app.ui.style.write.StylePick
import com.muyeon.app.ui.style.write.StyleRatio
import com.muyeon.app.ui.style.write.cropRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * 2026-12-10 스타일 사진 자르기 — 로그인·서버 없이(디버그 화면 StyleCropDebugActivity).
 *   1) 내보낸 사진의 모서리 색 = cropRect 가 가리키는 원본 색  2) 고르기 틀 = 태그 단계 사진 틀  3) 마지막 줄이 캡슐 위로 올라온다.
 */
@RunWith(AndroidJUnit4::class)
class StyleCropDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 20_000L
    private val exporter = BitmapStyleCropExporter(ctx)

    /** 자리마다 색이 다른 사진 — 빨강 = 가로 자리, 초록 = 세로 자리. */
    private fun gradient(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        val row = IntArray(w)
        for (y in 0 until h) {
            for (x in 0 until w) row[x] = Color.rgb(255 * x / (w - 1), 255 * y / (h - 1), 128)
            setPixels(row, 0, w, 0, y, w, 1)
        }
    }

    private fun save(b: Bitmap, name: String) = File(ctx.cacheDir, name).also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 98, it) } }

    private fun assertCorners(msg: String, out: File, aspect: Float, w: Int, h: Int, s: StyleCropState) {
        val b = BitmapFactory.decodeFile(out.path)
        val r = cropRect(w, h, aspect, s)
        assertTrue("$msg 긴 변", max(b.width, b.height) <= 2048)
        assertEquals("$msg 비율", aspect, b.width.toFloat() / b.height, 0.005f)
        for (fx in listOf(0.02f, 0.5f, 0.98f)) for (fy in listOf(0.02f, 0.5f, 0.98f)) {
            val px = b.getPixel((fx * (b.width - 1)).toInt(), (fy * (b.height - 1)).toInt())
            val ex = 255 * (r.left + fx * r.width)
            val ey = 255 * (r.top + fy * r.height)
            assertTrue("$msg ($fx,$fy) ${Color.red(px)},${Color.green(px)} != $ex,$ey", abs(Color.red(px) - ex) < 8 && abs(Color.green(px) - ey) < 8)
        }
    }

    @Test fun 내보낸_사진은_cropRect_그대로() {
        for ((w, h) in listOf(1536 to 2048, 2048 to 1536, 1200 to 1200, 2048 to 700)) {
            val src = save(gradient(w, h), "crop_src.jpg")
            for (r in StyleRatio.entries) for (s in listOf(StyleCropState.DEFAULT, StyleCropState(2f, 0f, 1f), StyleCropState(1.4f, 0.7f, 0.4f))) {
                val out = File(ctx.cacheDir, "crop_out.jpg")
                exporter.export(StylePick("0", src.path, w, h), r.aspect, s, out)!!
                assertCorners("${w}x$h ${r.label} $s", out, r.aspect, w, h, s)
            }
        }
    }

    @Test fun 확대하면_원본에서_같은_곳을_더_선명하게() {
        // 폰 사진처럼 누워 있는 파일(3000x2250) + 회전 90 → 바로 세우면 2250x3000
        val upright = gradient(2250, 3000)
        val lying = Bitmap.createBitmap(upright, 0, 0, 2250, 3000, android.graphics.Matrix().apply { postRotate(-90f) }, true)
        val origin = save(lying, "crop_origin.jpg")
        ExifInterface(origin.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()); saveAttributes() }
        val small = save(Bitmap.createScaledBitmap(upright, 1536, 2048, true), "crop_small.jpg")
        val s = StyleCropState(2f, 0.3f, 0.7f)
        val out = File(ctx.cacheDir, "crop_zoom.jpg")
        val (w, _) = exporter.export(StylePick("0", small.path, 1536, 2048, Uri.fromFile(origin).toString()), 0.75f, s, out)!!
        assertTrue("앱 안 사진(768)보다 크다: $w", w > 1000)
        assertCorners("회전 원본", out, 0.75f, 1536, 2048, s)
    }

    private fun open(photos: String, ratio: String? = null, repeat: Int = 1) {
        ctx.startActivity(Intent(ctx, StyleCropDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("photos", photos).putExtra("repeat", repeat).apply { ratio?.let { putExtra("ratio", it) } })
        find("style.pick.cell")
        Thread.sleep(1500)
    }

    private fun find(tag: String): UiObject2 = checkNotNull(device.wait(Until.findObject(By.res(tag)), timeout)) { tag }

    private fun assertSame(msg: String, a: Rect, b: Rect) {
        val dp = ctx.resources.displayMetrics.density
        for ((x, y) in listOf(a.left to b.left, a.top to b.top, a.right to b.right, a.bottom to b.bottom)) assertTrue("$msg $a != $b", abs(x - y) <= dp)
    }

    @Test fun 고르기_틀과_태그_단계_틀이_같다() {
        for (p in listOf("portrait", "tall", "landscape", "square")) for (r in StyleRatio.entries) {
            open(p, r.name)
            val before = find("style.pick.preview").visibleBounds
            find("style.pick.next").click()
            val photo = find("style.tag.photo")
            Thread.sleep(600)
            assertSame("$p ${r.label}", before, photo.visibleBounds)
        }
    }

    @Test fun 확대하고_다음() {
        open("portrait", "PORTRAIT")
        find("style.pick.preview").pinchOpen(0.6f)
        Thread.sleep(600)
        val before = find("style.pick.preview").visibleBounds
        find("style.pick.next").click()
        val photo = find("style.tag.photo")
        Thread.sleep(600)
        assertSame("확대", before, photo.visibleBounds)
    }

    @Test fun 마지막_줄은_캡슐_위로_올라온다() {
        open("all", "PORTRAIT", repeat = 5)
        val grid = find("style.pick.grid").visibleBounds
        repeat(6) { device.swipe(grid.centerX(), grid.bottom - grid.height() / 3, grid.centerX(), grid.top + 10, 20) }
        Thread.sleep(800)
        // 사진을 들여오는 중이면 칸이 다시 그려진다 — 찾은 칸이 사라지면 다시 찾는다.
        val last = generateSequence { 0 }.take(20).firstNotNullOf {
            instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo // 접근성 캐시 비우기
            runCatching { device.findObjects(By.res("style.pick.cell")).maxOf { it.visibleBounds.bottom } }.getOrElse { Thread.sleep(500); null }
        }
        val capsule = find("style.pick.ratio.capsule").visibleBounds.top
        assertTrue("마지막 줄 $last 이 캡슐 $capsule 아래에 걸린다", last <= capsule)
    }
}
