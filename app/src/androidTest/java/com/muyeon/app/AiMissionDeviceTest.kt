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
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-18 혜택 미션 [AI로 레슨 만들기] [참여] — 일반 개설이 아니라 AI 레슨 화면(가짜 서버 PointsStub + AiLessonStub, realOpen).
 *   프로필 미등록 → '프로필 등록 필요' 팝업 · 등록 → 레슨 템플릿 목록.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/aimission_aos_*.png
 */
@RunWith(AndroidJUnit4::class)
class AiMissionDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "aimission_aos_$name.png")) }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun find(s: BySelector, t: Long = 10_000): UiObject2 {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 700)?.let { return it }; fresh() }
        shot("fail_" + System.currentTimeMillis()); error("$s 없음")
    }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.8) return o
            device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 3, 20)
        }
        return find(s)
    }

    private fun openMission(profileReady: Boolean) {
        ctx.startActivity(
            Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("screen", "benefits").putExtra("benefits", "ok")
                .putExtra("realOpen", true).putExtra("profileReady", profileReady),
        )
        settle()
        find(By.res("benefits.content"))
        scrollTo(By.res("benefits.go.lesson_create"))
        settle() // 스크롤이 멈춘 뒤 다시 찾아 누른다(밀리는 중에 누르면 빗나간다).
        find(By.res("benefits.go.lesson_create")).click()
        settle()
    }

    @Test fun 프로필없음_AI화면_등록안내() {
        openMission(profileReady = false)
        find(By.text("프로필 등록 필요"))
        assertNull("시험용 빈 화면(일반 경로) 아님", device.findObject(By.res("debug.target")))
        Thread.sleep(400); shot("01_gate")
    }

    @Test fun 프로필있음_AI템플릿() {
        openMission(profileReady = true)
        find(By.text("레슨 템플릿"))
        assertNull("팝업 없음", device.findObject(By.text("프로필 등록 필요")))
        Thread.sleep(400); shot("02_templates")
    }
}
