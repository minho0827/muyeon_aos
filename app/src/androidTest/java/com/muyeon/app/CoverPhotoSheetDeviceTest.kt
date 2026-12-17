package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.benefits.debug.PointsDebugActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 비트 기본 이미지는 AI 레슨 개설에만 — 채용 · 대타 · 캐스팅 · 레슨 쓰기 화면은 예전 대표 사진 칸 그대로.
 *   대표 사진 칸을 누르면 사진 시트(앨범 · 촬영(카메라 있는 기기만) · 삭제(사진 있을 때) · 취소), [다른 비트 이미지] 없음.
 *   사진 없는 채용 공고 목록 카드 = 예전 '○○ 강사 구해요!' 썸네일(서버가 coverDefault 를 붙여도).
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/cover_*.png
 */
@RunWith(AndroidJUnit4::class)
class CoverPhotoSheetDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "cover_$name.png")) }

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
    private fun doubleTap(s: BySelector) {
        val c = find(s).visibleCenter
        device.click(c.x, c.y); device.click(c.x, c.y)
        settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun back() { device.pressBack(); settle() }
    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.72).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
        Thread.sleep(500)
    }
    private fun swipeDown() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.75).toInt(), 25)
        Thread.sleep(500)
    }
    private fun toTop() { repeat(4) { swipeDown() }; fresh() }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.85) return o
            swipeUp()
        }
        return find(s)
    }



    private fun open(screen: String, vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("screen", screen)
        extras.forEach { (k, v) -> when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v) } }
        ctx.startActivity(i)
        settle()
    }


    private val hasCamera get() = ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)

    /** 시트 — 안내 · [앨범에서 선택] · [사진 촬영](카메라 있을 때) · [취소], 비트 버튼 없음 · 빈 칸이면 [삭제] 없음. 시스템 뒤로 = 시트만 닫힘. */
    private fun checkPlainSheet(name: String) {
        find(res("cover.sheet"))
        find(By.text("운영정책에 어긋나는 이미지 등록 시 이용이 제한될 수 있음"))
        find(res("cover.album"))
        if (hasCamera) find(res("cover.camera")) else assertNull(maybe(res("cover.camera"), 300))
        find(res("cover.cancel"))
        assertNull(maybe(res("cover.next"), 500))
        assertNull(maybe(By.text("다른 비트 이미지"), 300))
        assertNull(maybe(res("cover.delete"), 300))
        shot(name)
        back()
        gone(res("cover.sheet"))
    }

    @Test fun 채용_예전대표이미지칸_시트에비트없음() {
        open("coverJob")
        find(By.text("채용 공고 등록"))
        toTop(); find(By.text("발레")).click(); settle()
        val card = scrollTo(By.text("이미지 업로드"))
        assertNull(maybe(res("cover.slot"), 800))
        shot("01_job_original")
        card.click(); settle()
        checkPlainSheet("02_job_sheet")
        tap(By.text("이미지 업로드")); tap(res("cover.cancel")); gone(res("cover.sheet"))
        find(By.text("채용 공고 등록"))
    }

    @Test fun 대타_예전칸_사진고르기_시트에비트없음() {
        open("coverSub")
        assertNull(maybe(res("cover.slot"), 1_500))
        scrollTo(By.text("사진 고르기")).click(); settle()
        checkPlainSheet("03_sub_sheet")
    }

    @Test fun 캐스팅_예전포스터칸_시트에비트없음() {
        open("coverCasting")
        find(By.text("발레")).click(); settle()
        assertNull(maybe(res("cover.slot"), 800))
        scrollTo(By.text("이미지 올리기")).click(); settle()
        checkPlainSheet("04_casting_sheet")
    }

    /** ★ 12-17 레슨 소개·사진 — 대표 사진 칸 없음(비트 칸도 없음), 글 사이 첫 사진 = 대표. */
    @Test fun 레슨_사진단계_대표사진칸없음() {
        open("coverLesson")
        val title = find(By.clazz("android.widget.EditText"))
        title.text = "성인 취미 발레"
        settle()
        tap(By.text("장르를 선택하세요"))
        tap(By.text("발레"))
        tap(By.text("다음"))
        find(By.text("소개·사진"))
        assertNull(maybe(res("cover.slot"), 1_000))
        find(By.text("첫 사진 = 대표 사진"))
        assertNull(maybe(By.text("대표 사진"), 500))
        assertNull(maybe(By.desc("사진 추가"), 300))
        shot("05_lesson_original")
    }

    @Test fun 채용목록_사진없는공고_예전썸네일_비트없음() {
        // 가짜 서버는 사진 없는 줄에 coverDefault(비트)를 붙여 보낸다 — 앱은 쓰지 않고 '○○ 강사 구해요!' 썸네일.
        open("hire")
        find(has("발레 강사 모집"))
        find(res("job.thumb.default"))
        shot("06_hire_list_thumb")
    }
}
