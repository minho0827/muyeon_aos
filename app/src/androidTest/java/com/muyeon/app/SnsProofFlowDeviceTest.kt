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
import com.muyeon.app.ui.benefits.debug.PointsStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-18 SNS 캡처 인증 1안 — 운영 서버 없이(PointsDebugActivity + PointsStub).
 *   캡처 고르기 → 같은 시트 미리 보기([다시 고르기][확인]) → [확인] → 토스트 → "관리자 확인 중" 칩 ·
 *   반려 줄 = "반려 · 까닭" + [다시 올리기] → 같은 시트.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/sns_*.png
 */
@RunWith(AndroidJUnit4::class)
class SnsProofFlowDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "sns_$name.png")) }

    private fun find(s: BySelector, t: Long = timeout): UiObject2 {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) {
            device.wait(Until.findObject(s), 500)?.let { return it }
            fresh()
        }
        shot("fail_" + System.currentTimeMillis())
        error("$s 없음")
    }
    private fun maybe(s: BySelector, t: Long = 2_000): UiObject2? {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { fresh(); device.findObject(s)?.let { return it }; Thread.sleep(200) }
        return null
    }
    private fun tap(s: BySelector) {
        repeat(5) { try { find(s).click(); settle(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() } }
        find(s).click(); settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }

    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.75).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
        Thread.sleep(500)
    }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.8) return o
            swipeUp()
        }
        return find(s)
    }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) ->
            when (v) {
                is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Long -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v)
            }
        }
        ctx.startActivity(i)
        settle()
        find(res("benefits.content"))
    }

    /** 안드로이드 사진 선택기 — 첫 사진(왼쪽 위 칸). */
    private fun pickFirstPhoto() {
        Thread.sleep(3_000)
        device.click((device.displayWidth * 0.16).toInt(), (device.displayHeight * 0.55).toInt())
        settle()
        maybe(By.text(Pattern.compile("추가|Add|완료|Done")), 1_500)?.click()
        settle()
    }

    @Test fun 캡처고르면_미리보기_확인눌러야_올림_관리자확인중() {
        open("sns" to "go", "proofFail" to 1)
        scrollTo(res("benefits.go.sns_instagram"))
        tap(res("benefits.go.sns_instagram"))
        find(res("benefits.snsSheet"))
        tap(res("benefits.snsUpload"))
        pickFirstPhoto()
        // 같은 시트가 미리 보기로 — 아직 안 올림.
        find(res("benefits.snsPreview"), 15_000)
        find(By.text("인스타그램 팔로우 인증"))
        find(By.text("팔로우 표시가 보이는 화면인지 확인"))
        val repick = find(res("benefits.snsRepick"))
        val confirm = find(res("benefits.snsConfirm"))
        assertEquals("두 버튼 같은 너비", repick.visibleBounds.width(), confirm.visibleBounds.width())
        assertEquals("두 버튼 같은 높이", repick.visibleBounds.height(), confirm.visibleBounds.height())
        assertEquals(0, PointsStub.count("POST /benefits/sns/"))
        Thread.sleep(800)
        shot("01_preview")
        // 첫 [확인] 은 가짜 서버 500 → 실패 토스트 · 미리 보기에 그대로.
        tap(res("benefits.snsConfirm"))
        find(By.text("올리기 실패 · 다시 시도"))
        find(res("benefits.snsPreview"))
        assertEquals(1, PointsStub.count("POST /benefits/sns/sns_instagram/proof"))
        // 다시 [확인] → 성공 → 시트 닫힘 · 토스트 · "관리자 확인 중".
        tap(res("benefits.snsConfirm"))
        find(By.text("캡처 접수 완료 · SNS 포인트 이벤트는 관리자 확인 후 24시간 안에 지급"))
        assertNull(maybe(res("benefits.snsSheet"), 1_000))
        val chip = find(res("benefits.waiting.sns_instagram"))
        assertEquals("관리자 확인 중", chip.text)
        assertEquals(2, PointsStub.count("POST /benefits/sns/sns_instagram/proof"))
        shot("02_waiting")
    }

    @Test fun 반려줄_사유와_다시올리기_같은시트() {
        open("sns" to "rejected")
        val retry = scrollTo(res("benefits.retry.sns_instagram"))
        assertEquals("다시 올리기", retry.text)
        find(By.text("반려 · 팔로우 표시가 안 보임"))
        assertNull(maybe(res("benefits.go.sns_instagram"), 500))
        // 관리자 확인 중 칩과 같은 너비인지 — 확인 중 화면에서 따로 잰다(높이는 누르는 칸 48dp 로 커져 너비만 비교).
        val w = retry.visibleBounds.width()
        shot("03_rejected")
        tap(res("benefits.retry.sns_instagram"))
        find(res("benefits.snsSheet"))
        find(res("benefits.snsUpload"))
        device.pressBack(); settle()
        // 확인 중 칩 크기 = [다시 올리기] 크기.
        open("sns" to "waiting")
        val chip = scrollTo(res("benefits.waiting.sns_instagram"))
        assertEquals("관리자 확인 중", chip.text)
        assertEquals(w, chip.visibleBounds.width())
        assertTrue(!chip.isClickable)
    }
}
