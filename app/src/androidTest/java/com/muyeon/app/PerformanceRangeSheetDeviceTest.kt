package com.muyeon.app

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.performance.components.PerformanceDateSheet
import com.muyeon.app.ui.performance.components.PerformanceRangeRow
import com.muyeon.app.ui.performance.components.PerformanceRegionSheet
import com.muyeon.app.ui.review.quick.QuickReviewActivity
import com.muyeon.domain.model.performance.PerformanceRangeFilter
import com.muyeon.domain.model.performance.PerformanceRegion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * ★ 2026-12-20 공연 날짜 · 지역 시트 실기기 점검 — 서버를 부르지 않는다.
 *   1) 날짜를 고른 뒤에도 [적용] 이 보이고(주황으로 칠해짐) 오른쪽에 있다 — 켜지는 순간 사라지던 문제.
 *   2) 안 고른 [날짜] · [지역] 칩에 빈 ✕ 자리가 없다(칩 너비 = 글자 + 좌우 12).
 *   캡처 /sdcard/prs_*.png.
 */
@RunWith(AndroidJUnit4::class)
class PerformanceRangeSheetDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L
    private var host: ComponentActivity? = null

    private var range by mutableStateOf(PerformanceRangeFilter())
    private var sheet by mutableStateOf<String?>(null)
    private var applied: Any? = null

    private val regions = listOf(
        PerformanceRegion("11", "서울", 12, listOf("강남구" to 4, "종로구" to 8)),
        PerformanceRegion("26", "부산", 4, listOf("남구" to 3, "해운대구" to 1)),
    )

    private fun show() {
        val ctx = instr.targetContext
        val a = instr.startActivitySync(
            QuickReviewActivity.intent(ctx, teacherId = 1, teacherName = "무용연", lessonLine = "발레 레슨")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        ) as ComponentActivity
        host = a
        instr.runOnMainSync {
            a.setContent {
                Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().semantics { testTagsAsResourceId = true }) {
                    PerformanceRangeRow(
                        range = range, onChange = { range = it }, onQuick = {},
                        onOpenDate = { sheet = "date" }, onOpenRegion = { sheet = "region" },
                    )
                }
                when (sheet) {
                    "date" -> PerformanceDateSheet(range, onApply = { f, t -> applied = f to t; sheet = null; range = range.copy(from = f, to = t) }, onDismiss = { sheet = null })
                    "region" -> PerformanceRegionSheet(regions, range, onApply = { r, g -> applied = r?.sido to g; sheet = null }, onDismiss = { sheet = null })
                }
            }
        }
        instr.waitForIdleSync()
    }

    @After fun close() { host?.let { a -> instr.runOnMainSync { a.finish() } } }

    private fun snap(name: String) { Thread.sleep(500); device.executeShellCommand("screencap -p /sdcard/prs_$name.png") }

    private fun byTag(tag: String): UiObject2 = assertNotNullR(tag, device.wait(Until.findObject(By.res(tag)), timeout))
    private fun <T> assertNotNullR(msg: String, v: T?): T { assertNotNull(msg, v); return v!! }

    /** [적용] 이 오른쪽 반에 있고, 가운데 점이 주황(바탕이 실제로 그려짐)인지. */
    private fun assertApplyVisible(step: String) {
        Thread.sleep(500)
        val apply = byTag("perf.sheet.apply")
        val cancel = byTag("perf.sheet.cancel")
        val b = apply.visibleBounds
        val w = device.displayWidth
        assertTrue("$step: [적용] 이 오른쪽이 아님 $b", b.left > w / 2 - 20)
        assertTrue("$step: [닫기] 가 [적용] 왼쪽이 아님", cancel.visibleBounds.right < b.left)
        assertEquals("$step: [닫기][적용] 너비 다름", cancel.visibleBounds.width().toFloat(), b.width().toFloat(), 3f)
        assertTrue("$step: [적용] 이 화면 아래로 잘림", b.bottom <= device.displayHeight)
        val shot: Bitmap = instr.uiAutomation.takeScreenshot()
        val px = shot.getPixel(b.left + b.width() / 6, b.centerY())
        val r = (px shr 16) and 0xFF; val g = (px shr 8) and 0xFF; val bl = px and 0xFF
        assertTrue("$step: [적용] 바탕이 안 그려짐 rgb=($r,$g,$bl)", r > 220 && g in 100..160 && bl < 90)
    }

    @Test
    fun dateSheet_applyStaysVisibleOnRight() {
        show()
        byTag("perf.range.date").click()
        assertNotNull("날짜 시트 안 열림", device.wait(Until.findObject(By.res("perf.dateSheet")), timeout))
        snap("1_date_open")
        val today = LocalDate.now(ZoneId.of("Asia/Seoul"))
        val h = device.displayHeight
        // 날짜 칸은 접근성 트리에 안 나와서(머티리얼 달력) 요일 머리 칸 자리로 계산해 누른다 — 이번 달이 맨 위.
        val density = instr.targetContext.resources.displayMetrics.density
        val heads = listOf("일요일", "월요일", "화요일", "수요일", "목요일", "금요일", "토요일")
            .map { assertNotNullR(it, device.findObject(By.desc(it))).visibleBounds }
        val lead = today.withDayOfMonth(1).dayOfWeek.value % 7
        fun dayCell(d: Int): android.graphics.Point {
            val i = lead + d - 1
            val y = heads[0].centerY() + ((96 + 48 * (i / 7)) * density).toInt()
            return android.graphics.Point(heads[i % 7].centerX(), y)
        }
        fun UiDevice.tapDay(d: Int) { val p = dayCell(d); click(p.x, p.y) }
        val start = today.dayOfMonth
        device.tapDay(start)
        assertNotNull(device.wait(Until.findObject(By.res("perf.date.hint").textContains("종료 날짜")), timeout))
        snap("2_date_start")
        assertApplyVisible("시작만 고름")
        val end = if (today.plusDays(2).monthValue == today.monthValue) start + 2 else start
        device.tapDay(end)
        snap("3_date_range")
        assertApplyVisible("시작~끝 고름")
        byTag("perf.sheet.apply").click()
        assertTrue("적용 뒤 시트가 안 닫힘", device.wait(Until.gone(By.res("perf.dateSheet")), timeout))
        assertEquals(today to today.withDayOfMonth(end), applied)
        snap("4_date_applied")
    }

    @Test
    fun regionSheet_applyStaysVisibleOnRight() {
        show()
        byTag("perf.range.region").click()
        assertNotNull("지역 시트 안 열림", device.wait(Until.findObject(By.res("perf.regionSheet")), timeout))
        byTag("perf.region.26").click()
        assertNotNull(device.wait(Until.findObject(By.text("‹ 부산")), timeout))
        snap("5_region_gu")
        assertApplyVisible("시 · 도 고름")
        byTag("perf.gu.남구").click()
        assertApplyVisible("구 고름")
        byTag("perf.sheet.apply").click()
        assertTrue(device.wait(Until.gone(By.res("perf.regionSheet")), timeout))
        assertEquals("26" to "남구", applied)
    }

    @Test
    fun unselectedChipHasNoEmptyXSlot() {
        show()
        val density = instr.targetContext.resources.displayMetrics.density
        val res = instr.targetContext.resources
        val paint = android.graphics.Paint().apply {
            typeface = androidx.core.content.res.ResourcesCompat.getFont(instr.targetContext, R.font.pretendard_semibold)
            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 13f, res.displayMetrics)
        }
        for ((tag, label) in listOf("perf.range.date" to "날짜", "perf.range.region" to "지역")) {
            val chip = byTag(tag)
            val extra = (chip.visibleBounds.width() - paint.measureText(label)) / density
            // 좌우 여백 12 + 12 = 24dp. 빈 ✕ 자리(사이 4 + ✕ 글자)가 남아 있으면 32dp 넘음.
            assertTrue("$label 칩에 빈 자리 — 글자 밖 ${extra}dp", abs(extra - 24f) <= 3f)
        }
        snap("6_chips")
    }
}
