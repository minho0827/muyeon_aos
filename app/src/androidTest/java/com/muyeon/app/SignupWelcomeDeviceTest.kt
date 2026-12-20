package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.main.MainActivity
import com.muyeon.app.ui.quote.debug.QuoteGateStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-20 B안 가입 축하 시트 — 디버그 실행 값 `debugSignupWelcome` 로 서버 없이 띄운다.
 *   네이티브 OkHttp 는 가짜 서버(QuoteGateStub)로 막아 운영 서버의 seen 기록을 건드리지 않는다.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/welcome_*.png
 */
@RunWith(AndroidJUnit4::class)
class SignupWelcomeDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 15_000L

    private val title = By.text("첫 가입을 축하드립니다")
    private val ok = By.res("signupWelcome.ok")
    private val history = By.res("signupWelcome.history")

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun settle() { device.waitForIdle(); Thread.sleep(800); fresh() }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "welcome_$name.png")) }
    private fun find(s: BySelector): UiObject2 {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 700)?.let { return it }; fresh() }
        shot("fail"); error("$s 없음")
    }

    private fun open(amount: Int) {
        instr.runOnMainSync { QuoteGateStub.install() }
        ctx.startActivity(
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(MainActivity.EXTRA_DEBUG_SIGNUP_WELCOME, amount),
        )
    }

    @Test fun 시트_문구와_확인() {
        open(1000)
        find(title); find(By.text("1,000P 지급")); settle()
        val o = find(ok); val h = find(history)
        assertEquals("[확인] [포인트 내역] 같은 너비", o.visibleBounds.width(), h.visibleBounds.width())
        // 접근성 범위는 시트 노드 경계에 아래가 잘려 보인다(화면에는 온전히 그려짐) — 화면 비트맵에서 버튼 바탕 높이를 잰다.
        val px52 = Math.round(52 * ctx.resources.displayMetrics.density)
        assertTrue("[확인] 52dp", Math.abs(paintedHeight(o) - px52) <= 3)
        assertTrue("[포인트 내역] 52dp", Math.abs(paintedHeight(h) - px52) <= 3)
        assertEquals("한 줄", o.visibleBounds.top, h.visibleBounds.top)
        assertTrue("[확인]이 왼쪽", o.visibleBounds.right <= h.visibleBounds.left)
        shot("sheet")
        o.click()
        assertTrue("확인 누르면 닫힘", device.wait(Until.gone(title), timeout))
    }

    @Test fun 포인트_내역으로() {
        open(1000)
        find(title); settle()
        find(history).click()
        assertTrue("닫힘", device.wait(Until.gone(title), timeout))
        settle(); shot("history")
    }

    /** 버튼 가운데 세로줄에서, 위 끝 바탕색과 같은 색이 이어지는 높이(px). 글자를 피해 왼쪽 1/6 지점에서 잰다. */
    private fun paintedHeight(o: UiObject2): Int {
        val r = o.visibleBounds
        val bmp = instr.uiAutomation.takeScreenshot() ?: return -1
        try {
            val x = r.left + r.width() / 6
            val y0 = r.top + 4
            val bg = bmp.getPixel(x, y0)
            var top = y0; while (top > 0 && near(bmp.getPixel(x, top - 1), bg)) top--
            var bottom = y0; while (bottom < bmp.height - 1 && near(bmp.getPixel(x, bottom + 1), bg)) bottom++
            return bottom - top + 1
        } finally { bmp.recycle() }
    }

    private fun near(a: Int, b: Int): Boolean =
        Math.abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) < 12 &&
            Math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) < 12 &&
            Math.abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b)) < 12
}
