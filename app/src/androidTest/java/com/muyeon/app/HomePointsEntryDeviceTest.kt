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

/**
 * ★ 2026-12-17 홈 위 바 P 동전 — 운영 서버 없이(PointsDebugActivity screen=home + 가짜 서버 PointsStub).
 *   켜짐: 종 왼쪽 P(종과 같은 크기) → 누르면 혜택 화면 · 뒤로 = 홈. 꺼짐: P 없음.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/home_p_aos_*.png
 */
@RunWith(AndroidJUnit4::class)
class HomePointsEntryDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "home_p_aos_$name.png")) }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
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

    private fun open(benefits: String) {
        ctx.startActivity(
            Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("screen", "home").putExtra("benefits", benefits),
        )
        settle()
    }

    @Test fun 켜짐_P동전_보이고_누르면_혜택() {
        open("ok")
        val p = find(res("home.points"))
        // 읽는 이름(동전 칸 안).
        assertTrue(p.contentDescription == "포인트 혜택" || p.findObject(By.desc("포인트 혜택")) != null)
        val bell = find(By.desc("알림")).parent.visibleBounds
        val pb = p.visibleBounds
        // 종 왼쪽 · 같은 줄 · 같은 크기.
        assertTrue(pb.right <= bell.left)
        assertEquals(bell.width(), pb.width()); assertEquals(bell.height(), pb.height())
        assertEquals(bell.centerY(), pb.centerY())
        shot("01_on")
        // 두 번 눌러도 혜택은 한 장.
        p.click(); runCatching { p.click() }
        find(res("benefits.pickup"))
        settle()
        device.pressBack(); settle()
        find(res("home.points"))
        assertNull(maybe(res("benefits.pickup"), 800))
    }

    @Test fun 꺼짐_P동전_없음() {
        open("off")
        find(By.desc("알림"))
        settle()
        assertTrue(PointsStub.calls.any { it.startsWith("GET /points/me") })
        assertNull(maybe(res("home.points"), 1_500))
        shot("02_off")
    }
}
