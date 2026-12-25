package com.muyeon.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.muyeon.app.ui.lessonstyle.LessonStylePicker
import com.muyeon.app.ui.lessonstyle.LessonStyleStore
import com.muyeon.app.ui.lessonstyle.TeacherLessonInfo
import com.muyeon.app.ui.lessonstyle.rememberLessonStyleLabels
import com.muyeon.app.ui.review.quick.QuickReviewActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

/** ★ 2026-12-24 레슨 스타일 200개 — 고르기(새로고침 · 전체 보기 · 3개 제한) · 회원이 보는 두 줄. 서버를 부르지 않는다. 캡처 /sdcard/ls_*.png. */
@RunWith(AndroidJUnit4::class)
class LessonStyleDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instr)
    private val json = instr.context.assets.open("lesson-styles.json").bufferedReader().readText()
    private lateinit var before: LessonStyleStore
    private var host: ComponentActivity? = null
    private var fail = false
    private var picked by mutableStateOf(listOf<String>())
    private var genres by mutableStateOf(listOf("발레"))

    @Before fun fake() {
        before = GlobalContext.get().get()
        val store = LessonStyleStore { if (fail) Result.failure(Exception("off")) else Result.success(json) }
        loadKoinModules(module { single { store } })
    }

    @After fun restore() {
        loadKoinModules(module { single { before } })
        host?.let { a -> instr.runOnMainSync { a.finish() } }
    }

    private fun show(content: @Composable () -> Unit) {
        val a = instr.startActivitySync(
            QuickReviewActivity.intent(instr.targetContext, teacherId = 1, teacherName = "무용연", lessonLine = "발레 레슨")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        ) as ComponentActivity
        host = a
        instr.runOnMainSync {
            a.setContent {
                Column(
                    Modifier.fillMaxSize().background(Color.White).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)
                        .semantics { testTagsAsResourceId = true },
                ) { content() }
            }
        }
    }

    private fun picker() = show { LessonStylePicker(picked, { picked = it }, genres) }
    private fun id(s: String) = device.wait(Until.findObject(By.res(s)), 5_000).also { assertNotNull("$s 없음", it) }
    private fun chips() = device.findObjects(By.res(java.util.regex.Pattern.compile("lessonStyle\\.chip\\..*"))).map { it.resourceName }
    private fun shot(n: String) { device.waitForIdle(); device.executeShellCommand("screencap -p /sdcard/ls_$n.png") }

    @Test fun a_새로고침하면_바뀌고_고른_것은_남는다() {
        picker()
        id("lessonStyle.chip.BALLET_01").click()
        id("lessonStyle.chip.KIND").click()
        device.waitForIdle()
        assertEquals(listOf("BALLET_01", "KIND"), picked)
        val first = chips()
        assertEquals(8, first.size)
        shot("1_pick")
        id("lessonStyle.refresh").click()
        device.waitForIdle()
        val second = chips()
        assertNotEquals(first, second)
        assertEquals(listOf("lessonStyle.chip.BALLET_01", "lessonStyle.chip.KIND"), second.take(2))
        shot("2_refresh")
    }

    @Test fun b_전체_보기에서_고르고_3개면_나머지는_눌리지_않는다() {
        picker()
        id("lessonStyle.all").click()
        id("lessonStyle.sheet")
        listOf("BALLET_05", "BALLET_06", "BALLET_07").forEach { id("lessonStyle.sheetChip.$it").click() }
        device.waitForIdle()
        assertFalse(id("lessonStyle.sheetChip.BALLET_01").isEnabled)
        shot("3_sheet")
        id("lessonStyle.done").click()
        assertTrue(device.wait(Until.gone(By.res("lessonStyle.sheet")), 5_000))
        assertEquals(listOf("BALLET_05", "BALLET_06", "BALLET_07"), picked)
        assertEquals(listOf("lessonStyle.chip.BALLET_05", "lessonStyle.chip.BALLET_06", "lessonStyle.chip.BALLET_07"), chips().take(3))
        shot("4_done")
    }

    @Test fun c_전공을_바꾸면_문구가_바뀐다() {
        picker()
        id("lessonStyle.chip.BALLET_01")
        instr.runOnMainSync { genres = listOf("필라테스") }
        id("lessonStyle.chip.PILATES_01")
        assertNull(device.findObject(By.res("lessonStyle.chip.BALLET_01")))
        shot("5_pilates")
    }

    @Test fun d_목록을_못_받아도_기본_7개로_고를_수_있다() {
        fail = true
        picker()
        id("lessonStyle.chip.PASSION").click()
        device.waitForIdle()
        assertEquals(7, chips().size)
        assertEquals(listOf("PASSION"), picked)
        fail = false
        id("lessonStyle.refresh").click() // 다시 받는다
        id("lessonStyle.chip.BALLET_01")
        assertEquals("lessonStyle.chip.PASSION", chips().first())
    }

    @Test fun e_회원이_보는_두_줄() {
        show {
            TeacherLessonInfo(listOf("초등", "성인"), listOf("기초부터 꼼꼼하게", "눈높이 맞춤 지도", "편안한 분위기"))
            TeacherLessonInfo(emptyList(), rememberLessonStyleLabels(listOf("PILATES_04", "KIND")), Modifier.padding(top = 40.dp))
        }
        assertEquals("수업 대상 초등, 성인", id("lessonInfo.targets").contentDescription)
        assertNotNull(device.wait(Until.findObject(By.desc("레슨 스타일 척추 정렬 집중, 친절한 설명")), 5_000))
        shot("6_profile")
    }
}
