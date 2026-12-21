package com.muyeon.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.resume.ProfileSnsSection
import com.muyeon.app.ui.review.quick.QuickReviewActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-21 강사·무용수 상세 SNS — 누르면 이동하지 않고 [복사]만. 서버를 부르지 않는다. 캡처 /sdcard/sns_*.png.
 */
@RunWith(AndroidJUnit4::class)
class ProfileSnsCopyDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instr)
    private var host: ComponentActivity? = null
    private val url = "https://www.instagram.com/cherish_ksy"

    @After fun close() { host?.let { a -> instr.runOnMainSync { a.finish() } } }

    @Test
    fun snsRow_copiesOnly() {
        val ctx = instr.targetContext
        val a = instr.startActivitySync(
            QuickReviewActivity.intent(ctx, teacherId = 1, teacherName = "무용연", lessonLine = "발레 레슨")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        ) as ComponentActivity
        host = a
        instr.runOnMainSync {
            a.setContent {
                Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(20.dp).semantics { testTagsAsResourceId = true }) {
                    ProfileSnsSection(listOf(url))
                }
            }
        }
        instr.waitForIdleSync()
        val text = device.wait(Until.findObject(By.res("publicProfile.sns.text")), 10_000)
        assertNotNull("SNS 줄이 없음", text)
        assertEquals("instagram.com/cherish_ksy", text.text)
        val copy = device.findObject(By.res("publicProfile.sns.copy"))
        assertNotNull(copy.findObject(By.text("복사")))
        device.executeShellCommand("screencap -p /sdcard/sns_1_before.png")
        copy.click()
        assertNotNull("'복사됨' 안 바뀜", device.wait(Until.findObject(By.text("복사됨")), 3_000))
        device.executeShellCommand("screencap -p /sdcard/sns_2_copied.png")
        var clip: String? = null
        instr.runOnMainSync {
            clip = (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString()
        }
        assertEquals(url, clip)
        // 링크 글자를 눌러도 다른 앱(인스타·브라우저)으로 가지 않는다.
        text.click()
        Thread.sleep(1000)
        assertEquals(ctx.packageName, device.currentPackageName)
        assertNotNull("1.5초 뒤 '복사'로 돌아오지 않음", device.wait(Until.findObject(By.text("복사")), 3_000))
    }
}
