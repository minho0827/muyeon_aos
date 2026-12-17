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
import com.muyeon.app.ui.postingdetail.debug.PostingDetailStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 12-17 채용 2계층 [←][채용][대타공고][공간] — [공간] 칸이 앱 공간 목록을 열고, 카드 → 앱 공간 상세, 뒤로 오면 [공간] 그대로.
 *   가짜 서버(PostingDetailStub) — 운영 서버로 나가는 요청 없음.
 *   adb shell am instrument -w -e class com.muyeon.app.JobsTabSpaceDeviceTest com.muyeon.app.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class JobsTabSpaceDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun settle(ms: Long = 900) { Thread.sleep(ms); fresh() }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "jobs_$name.png")) }
    private fun find(s: BySelector): UiObject2 {
        repeat(20) { fresh(); device.wait(Until.findObject(s), 500)?.let { return it } }
        shot("fail"); throw AssertionError("$s 없음")
    }
    private fun part(t: String) = By.text(Pattern.compile(".*" + Pattern.quote(t) + ".*", Pattern.DOTALL))
    /** 탭바 칸 — 고른 칸은 selected. */
    private fun barItem(label: String) = By.clickable(true).hasDescendant(By.text(label))
    /** 탭바 칸 노드 — 글이 칸에 합쳐진 경우(text 자체가 칸)와 자식 글인 경우 둘 다. 화면 아래 30% 안. */
    private fun bar(label: String): UiObject2 {
        repeat(20) {
            fresh()
            val low = device.displayHeight * 0.7
            (device.findObjects(By.text(label)) + device.findObjects(barItem(label))).forEach { o ->
                var n: UiObject2? = o
                while (n != null && !n.isClickable && !n.isSelected) n = n.parent
                if (n != null && n.visibleBounds.centerY() > low) return n
            }
            Thread.sleep(400)
        }
        shot("fail")
        throw AssertionError("탭바 $label 없음")
    }

    @Test fun 채용탭_공간칸_목록_상세_뒤로() {
        instr.runOnMainSync { PostingDetailStub.install(); PostingDetailStub.reset(PostingDetailStub.Config()) }
        ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_PATH, "/jobs").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        settle(3000)
        // 채용 2계층 — [채용][대타공고][공간]
        bar("대타공고")
        assertEquals(true, bar("채용").isSelected)
        bar("공간").click(); settle(1500)
        // 공간 목록(앱)
        find(By.text("시험 공간 1"))
        assertEquals(true, bar("공간").isSelected)
        assertNotNull(PostingDetailStub.calls.firstOrNull { it.startsWith("GET /spaces") })
        shot("tab_space")
        // 카드 → 앱 공간 상세
        find(By.text("시험 공간 2")).click(); settle(2000)
        find(By.text("공간 상세")); find(By.text("예약하기"))
        assertNotNull(PostingDetailStub.calls.firstOrNull { it.startsWith("GET /spaces/702") })
        shot("space_detail")
        // 뒤로 → [공간] 그대로
        device.pressBack(); settle(1500)
        find(By.text("시험 공간 1"))
        assertEquals(true, bar("공간").isSelected)
        assertEquals(false, bar("채용").isSelected)
    }
}
