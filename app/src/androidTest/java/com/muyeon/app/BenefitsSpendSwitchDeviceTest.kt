package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.benefits.debug.PointsDebugActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-18 혜택 '포인트 쓰는 곳' 줄 스위치 — 운영 서버 없이(PointsDebugActivity + 가짜 서버 PointsStub).
 *   ★ 2026-12-19 모든 유형에서 숨김(사용자 결정) — 서버가 showSpend=true 를 보내도 줄 없음.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/spendrow_aos_*.png
 */
@RunWith(AndroidJUnit4::class)
class BenefitsSpendSwitchDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "spendrow_aos_$name.png")) }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun find(s: BySelector, t: Long = 10_000): UiObject2? {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) {
            device.wait(Until.findObject(s), 700)?.let { return it }
            fresh()
        }
        return null
    }

    /** 혜택 화면을 열고 맨 아래까지 내린 뒤 끝 줄(bottom 여백 위)을 본다. */
    private fun openToBottom(showSpend: Boolean): UiObject2? {
        ctx.startActivity(
            Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("benefits", "ok").putExtra("showSpend", showSpend),
        )
        settle()
        val list = find(By.res("benefits.content")) ?: error("혜택 화면 없음")
        repeat(12) { list.scroll(Direction.DOWN, 1f); fresh() }
        settle()
        return device.findObject(By.res("benefits.spend"))
    }

    @Test fun 켜짐이어도_쓰는곳_줄_없음() {
        assertNull(openToBottom(true))
        shot("01_on_hidden")
    }

    @Test fun 꺼짐_쓰는곳_줄_없음() {
        assertNull(openToBottom(false))
        // 화면은 정상(내용 목록 있음).
        assertNotNull(device.findObject(By.res("benefits.content")))
        shot("02_off")
    }
}
