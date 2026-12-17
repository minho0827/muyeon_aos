package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.ailesson.debug.AiLessonDebugActivity
import com.muyeon.app.ui.ailesson.debug.AiLessonStub
import com.muyeon.app.ui.cover.debug.CoverStub
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 AI 레슨 개설 · 비트 기본 이미지(A안) — 가짜 서버(AiLessonStub · beet=on/off)로 기기에서 돈다.
 *   사진 없는 AI 초안 → 첫 사진 자리에 고른 분야(발레) 비트 → 누르면 사진 시트 → [다른 비트 이미지] 차례대로(5장 · 처음으로 돌아옴)
 *   → [앨범에서 선택] = 같은 자리 내 사진. 저장 본문 images[0] · contentBlocks. 스위치 꺼짐 · 사진 고른 초안 = 비트 없음.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/aibeet_*.png
 */
@RunWith(AndroidJUnit4::class)
class AiBeetCoverDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    /** 발레 5장 = 파일 00 · 02 · 03 · 04 · 05 → id 1000 · 1002 · 1003 · 1004 · 1005. */
    private val ballet = listOf(0, 2, 3, 4, 5)

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "aibeet_$name.png")) }

    private fun find(s: BySelector, t: Long = timeout): UiObject2 {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) {
            device.wait(Until.findObject(s), 700)?.let { return it }
            fresh()
        }
        shot("fail_" + System.currentTimeMillis())
        error("$s 없음")
    }
    private fun maybe(s: BySelector, t: Long = 2_000): UiObject2? {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { fresh(); device.findObject(s)?.let { return it }; Thread.sleep(250) }
        return null
    }
    private fun gone(s: BySelector) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(s) == null) return; Thread.sleep(300) }
        shot("notgone"); error("$s 남아 있음")
    }
    private fun tap(s: BySelector) {
        repeat(5) { try { find(s).click(); settle(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() } }
        find(s).click(); settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }

    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(12) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.86) return o
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
            Thread.sleep(400)
        }
        return find(s)
    }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, AiLessonDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) ->
            when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v) }
        }
        ctx.startActivity(i)
        settle()
    }

    private fun toDraft(vararg extras: Pair<String, Any>) {
        open(*extras)
        tap(res("lesson.ai.entry"))
        tap(By.text("AI로 만들기"))
        tap(res("ai.template.101"))
        tap(res("ai.templates.use"))
        find(res("ai.chip.career"))
        scrollTo(res("ai.price.50000")); tap(res("ai.price.50000"))
        tap(res("ai.make"))
        find(res("ai.edit"), 20_000)
    }

    private fun register() {
        tap(res("ai.register"))
        if (maybe(res("ai.pasting"), 1_200) != null) {
            val end = System.currentTimeMillis() + 30_000
            while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(res("ai.pasting")) == null) break; Thread.sleep(300) }
        }
        settle()
        repeat(8) {
            fresh(); if (device.findObject(res("ai.compose.title")) != null) return
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), 20)
            Thread.sleep(300)
        }
    }

    private fun beetTag(n: Int) = res("beet.${CoverStub.idOf(n)}")

    /** 사진 칸 누르기 → 사진 시트. */
    private fun openSheet() {
        scrollTo(res("ai.compose.image.0")).click()
        find(res("cover.sheet"), 3_000)
        Thread.sleep(300)
    }

    private fun submit(): JSONObject {
        tap(res("ai.submit"))
        find(has("레슨 등록 +300P"), 15_000)
        return checkNotNull(AiLessonStub.lastCreateBody())
    }

    private fun imageUrls(body: JSONObject): List<String> {
        val cb = body.getJSONArray("contentBlocks")
        return (0 until cb.length()).map { cb.getJSONObject(it) }.filter { it.getString("type") == "image" }.map { it.getString("url") }
    }

    @Test fun 사진없는_AI초안_첫사진자리_비트_저장본문() {
        toDraft("beet" to "on")
        register()
        find(beetTag(ballet[0]))
        assertEquals("1/10", find(res("ai.compose.count")).text)
        scrollTo(res("ai.compose.image.0")); shot("01_beet_filled")
        val body = submit()
        val url = CoverStub.urlOf(ballet[0])
        assertEquals(url, body.getJSONArray("images").getString(0))
        assertEquals(listOf(url), imageUrls(body))
        // 순서: 소개 → 비트 → 나머지 글
        val cb = body.getJSONArray("contentBlocks")
        assertEquals("text", cb.getJSONObject(0).getString("type"))
        assertEquals("image", cb.getJSONObject(1).getString("type"))
        // 비트는 올리지 않는다(서버 주소 그대로)
        assertEquals(0, AiLessonStub.count("POST /uploads/image"))
    }

    @Test fun 다른비트이미지_차례대로_돌고_앨범으로_바꿈() {
        toDraft("beet" to "on", "picks" to 1)
        register()
        find(beetTag(ballet[0]))
        openSheet()
        find(res("cover.album")); find(res("cover.next")); find(res("cover.delete")); find(res("cover.cancel"))
        // 같은 크기 버튼
        val hs = listOf("cover.album", "cover.next", "cover.delete", "cover.cancel").map { find(res(it)).visibleBounds }
        assertTrue("버튼 높이 같음 $hs", hs.map { it.height() }.distinct().size == 1)
        assertTrue("버튼 너비 같음 $hs", hs.map { it.width() }.distinct().size == 1)
        shot("02_sheet")
        // [취소] → 그대로
        tap(res("cover.cancel")); gone(res("cover.sheet"))
        find(beetTag(ballet[0]))
        // [다른 비트 이미지] 다섯 번 → 02 · 03 · 04 · 05 → 다시 00
        for (k in 1..5) {
            openSheet()
            find(res("cover.next")).click()
            val want = ballet[k % ballet.size]
            assertNotNull("${k}번째 = ${CoverStub.idOf(want)}", device.wait(Until.findObject(beetTag(want)), 3_000))
            gone(res("cover.sheet"))
            if (k == 1) { scrollTo(res("ai.compose.image.0")); shot("03_next_beet") }
        }
        // [앨범에서 선택] → 같은 자리 내 사진(비트 표시 없음)
        openSheet()
        tap(res("cover.album"))
        gone(res("cover.sheet"))
        assertNull(maybe(By.res(Pattern.compile("beet\\..*")), 1_500))
        assertEquals("1/10", find(res("ai.compose.count")).text)
        scrollTo(res("ai.compose.image.0")); shot("04_album_replaced")
        // 내 사진이 된 칸은 눌러도 시트 없음
        find(res("ai.compose.image.0")).click(); settle()
        assertNull(maybe(res("cover.sheet"), 1_200))
        val body = submit()
        assertEquals("https://stub.invalid/up.jpg", body.getJSONArray("images").getString(0))
        assertEquals(listOf("https://stub.invalid/up.jpg"), imageUrls(body))
        assertFalse(body.toString().contains("android_asset/beet"))
    }

    @Test fun 비트_삭제하면_사진없이() {
        toDraft("beet" to "on")
        register()
        find(beetTag(ballet[0]))
        openSheet()
        tap(res("cover.delete"))
        gone(res("ai.compose.image.0"))
        assertNull(maybe(res("ai.compose.count"), 1_000))
        tap(By.text("되돌리기"))
        find(beetTag(ballet[0]))
    }

    @Test fun 스위치꺼짐_비트없음_지금과같음() {
        toDraft("beet" to "off")
        register()
        assertTrue(find(res("ai.compose.body")).text.isNotBlank())
        assertNull(maybe(res("ai.compose.image.0"), 1_500))
        assertNull(maybe(By.res(Pattern.compile("beet\\..*")), 500))
        assertNull(maybe(res("ai.compose.count"), 500))
        shot("05_switch_off")
        val body = submit()
        assertEquals(0, body.getJSONArray("images").length())
        assertTrue(imageUrls(body).isEmpty())
    }

    @Test fun 사진고른_초안은_비트없음() {
        toDraft("beet" to "on")
        tap(res("ai.tab.1")); tap(res("ai.photo.0"))
        register()
        find(res("ai.compose.image.0"))
        assertNull(maybe(By.res(Pattern.compile("beet\\..*")), 1_500))
        // 보통 사진은 눌러도 시트 없음
        scrollTo(res("ai.compose.image.0")).click(); settle()
        assertNull(maybe(res("cover.sheet"), 1_200))
    }
}
