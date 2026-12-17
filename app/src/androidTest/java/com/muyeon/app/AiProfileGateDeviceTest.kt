package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.ailesson.debug.AiLessonDebugActivity
import com.muyeon.app.ui.resume.ResumeActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-18 AI 레슨 프로필 게이트 — 가짜 서버(AiLessonStub profileReady).
 *   false → 템플릿 대신 [프로필 등록 필요] 팝업 → [프로필 등록] = 이력서 목록 화면.  true → 템플릿 목록(팝업 없음).
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/aigate_*.png
 */
@RunWith(AndroidJUnit4::class)
class AiProfileGateDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "aigate_$name.png")) }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun find(s: BySelector, t: Long = 10_000): UiObject2 {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 700)?.let { return it }; fresh() }
        shot("fail_" + System.currentTimeMillis()); error("$s 없음")
    }
    /** 팝업 버튼(누를 수 있는 칸 전체). */
    private fun btn(label: String): BySelector = By.clickable(true).hasDescendant(By.text(label))
    private fun tap(s: BySelector) { find(s).click(); settle() }

    private fun toAi(ready: Boolean) {
        val i = Intent(ctx, AiLessonDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("profileReady", ready)
        ctx.startActivity(i); settle()
        tap(By.res("lesson.ai.entry"))
        tap(By.text("AI로 만들기"))
    }

    private fun resumed(): List<android.app.Activity> {
        var list: List<android.app.Activity> = emptyList()
        instr.runOnMainSync { list = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).toList() }
        return list
    }

    @Test fun notReadyShowsPopupAndOpensProfile() {
        toAi(ready = false)
        find(By.text("프로필 등록 필요"))
        find(By.text("AI 레슨은 내 프로필 정보를 불러와 만들어요. 강사 프로필이나 무용수 프로필을 등록한 뒤 이용할 수 있어요."))
        // 팝업 창에는 testTag 가 리소스 id 로 안 나온다 — 글자로 찾는다.
        val register = find(btn("프로필 등록"))
        val close = find(btn("닫기"))
        assertEquals("버튼 크기 같음", register.visibleBounds.width(), close.visibleBounds.width())
        assertEquals("버튼 크기 같음", register.visibleBounds.height(), close.visibleBounds.height())
        assertNull("템플릿 목록 안 보임", device.findObject(By.res("ai.templates.use")))
        Thread.sleep(400); shot("01_popup")

        // [닫기] → 내 레슨으로 돌아온다.
        tap(btn("닫기"))
        find(By.res("lesson.ai.entry"))

        // 다시 열어 [프로필 등록] → 이력서 목록(ResumeActivity).
        tap(By.res("lesson.ai.entry"))
        tap(By.text("AI로 만들기"))
        tap(btn("프로필 등록"))
        val end = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < end && resumed().none { it is ResumeActivity }) Thread.sleep(300)
        val top = resumed().firstOrNull { it is ResumeActivity }
        assertTrue("이력서 화면 열림: ${resumed()}", top != null)
        val mode = top!!.intent.getStringExtra("mode")
        assertTrue("mode=$mode", mode == "teacher" || mode == "dancer")
        settle(); shot("01b_profile")
    }

    @Test fun readyShowsTemplates() {
        toAi(ready = true)
        find(By.text("레슨 템플릿"))
        find(By.res("ai.template.101"))
        assertNull("팝업 없음", device.findObject(By.text("프로필 등록 필요")))
        Thread.sleep(400); shot("02_ready")
    }
}
