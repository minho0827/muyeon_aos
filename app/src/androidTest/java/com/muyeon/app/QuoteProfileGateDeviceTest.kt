package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.quote.debug.QuoteGateDebugActivity
import com.muyeon.app.ui.quote.debug.QuoteGateStub
import androidx.lifecycle.lifecycleScope
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-10 견적 보내기 전 프로필 확인 — 로그인·운영 서버 없이(디버그 화면 QuoteGateDebugActivity + 가짜 서버 QuoteGateStub).
 *  진짜 세 화면(모아보기 · 요청 하나 · 상담)과 진짜 이력서 편집 화면을 오간다.
 */
@RunWith(AndroidJUnit4::class)
class QuoteProfileGateDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private val dialog = By.text("프로필을 먼저 작성해 주세요")
    private val write = By.text("프로필 작성하기")
    private val later = By.text("나중에")
    private val sheet = By.text("발레 제안 보내기")
    private val teacherEditor = By.text("강사 이력서 등록/수정")

    /** 여러 줄 글의 일부. */
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))

    /** 화면을 밀고 나면 접근성 캐시에 옛 노드가 남아 새로 보이는 글자를 못 찾는다 — 설정을 다시 넣으면 비워진다. */
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }

    private fun find(s: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(s), timeout)) { shot("fail"); "$s 없음" }
    private fun gone(s: BySelector, msg: String = "$s") = assertTrue("$msg 남아 있음", device.wait(Until.gone(s), timeout))
    private fun tap(s: BySelector) { find(s).click() }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun count(call: String) = QuoteGateStub.calls.count { it.startsWith(call) }

    private fun open(screen: String, config: QuoteGateStub.Config = QuoteGateStub.Config(), compose: Boolean = false) {
        instr.runOnMainSync { QuoteGateStub.install() }
        ctx.startActivity(
            Intent(ctx, QuoteGateDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("screen", screen).putExtra("compose", compose).putExtra("gate", config.gate).putExtra("role", config.role)
                .putExtra("missing", config.missing.joinToString(",")).putExtra("resume", config.resumeId ?: 0).putExtra("send", config.send)
                .putExtra("direct", config.direct).putExtra("outside", config.outside),
        )
        QuoteGateStub.calls.clear()
    }

    /** 요청을 골라 [제안 보내기]까지 누른다. */
    private fun press(screen: String) {
        when (screen) {
            "browse" -> { tap(By.text("성인 취미 발레 101")); settle(); tap(By.text("제안 보내기")) }
            "respond" -> tap(By.text(ctx.getString(R.string.quote_respond_send)))
            else -> tap(By.text("발레 레슨 문의"))
        }
    }

    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(25) {
            fresh()
            device.findObject(s)?.let { o -> if (o.visibleBounds.bottom < device.displayHeight * 3 / 4) return o }
            device.swipe(device.displayWidth / 2, device.displayHeight * 2 / 3, device.displayWidth / 2, device.displayHeight * 9 / 20, 160)
            Thread.sleep(400)
        }
        return find(s)
    }

    /** 학력 [추가] → 학교 이름. */
    private fun fillSchool() {
        scrollTo(By.text("학력"))
        val title = find(By.text("학력")).visibleBounds
        val add = device.findObjects(By.textContains("추가")).minBy { Math.abs(it.visibleBounds.centerY() - title.centerY()) }
        add.click(); settle()
        scrollTo(By.text("학교·전공"))
        val label = find(By.text("학교·전공")).visibleBounds
        val field = device.findObjects(By.clazz("android.widget.EditText")).minBy { Math.abs(it.visibleBounds.centerY() - label.centerY()) }
        field.text = "한국예술종합학교"
        settle()
    }

    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "gate_$name.png")) }

    @Test fun 세_화면_모두_막고_저장하면_시트() {
        for (s in listOf("browse", "respond", "consult")) {
            open(s); press(s)
            find(dialog); find(has("남은 항목: 희망 근무 지역, 학력")); settle(); shot("dialog_$s")
            assertNull(s, device.findObject(sheet))
            tap(write); find(teacherEditor); settle()
            // 빈 칸(학력)이면 저장이 막힌다
            tap(By.text("저장")); find(By.text("학력을 입력해 주세요.")); shot("editor_missing_$s"); tap(By.text("확인"))
            assertEquals(s, 0, count("PATCH /resumes"))
            fillSchool(); tap(By.text("저장"))
            find(sheet); settle(); shot("sheet_$s")
            assertEquals(s, 1, count("PATCH /resumes/7"))
            assertTrue(s, QuoteGateStub.calls.first { it.startsWith("PATCH /resumes/7") }.let { "\"publishSeek\":true" in it && "\"roleIntent\":\"TEACHER\"" in it })
            assertEquals("$s 다시 묻지 않는다", 1, count("GET /quotes/respond-gate"))
        }
    }

    @Test fun 나중에_그리고_저장_없이_나오기() {
        for (s in listOf("browse", "respond", "consult")) {
            open(s); press(s); tap(later); gone(dialog); settle()
            assertNull(s, device.findObject(sheet))
            press2(s); find(dialog); device.pressBack(); gone(dialog)
            press2(s); tap(write); find(teacherEditor); settle(); device.pressBack(); gone(teacherEditor); settle()
            assertNull("$s 시트가 열리면 안 된다", device.findObject(sheet)); assertNull(device.findObject(dialog))
            press2(s); find(dialog)
            assertEquals(s, 0, count("PATCH /resumes"))
        }
    }

    /** 이미 그 요청을 보고 있을 때 다시 누르기. */
    private fun press2(s: String) = if (s == "browse") tap(By.text("제안 보내기")) else press(s)

    @Test fun 통과_조회실패는_안내창_없이_시트() {
        for (g in listOf("pass", "fail")) for (s in listOf("browse", "respond", "consult")) {
            open(s, QuoteGateStub.Config(gate = g)); press(s); find(sheet); assertNull("$s $g", device.findObject(dialog))
        }
    }

    @Test fun 시간_초과는_4초_뒤_시트() {
        open("browse", QuoteGateStub.Config(gate = "slow"))
        tap(By.text("성인 취미 발레 101")); settle()
        val from = System.currentTimeMillis()
        val b = find(By.text("제안 보내기")); b.click(); runCatching { b.click() }
        find(sheet)
        val took = System.currentTimeMillis() - from
        assertTrue("$took ms", took in 3_000..8_000)
        assertEquals("연타해도 한 번", 1, count("GET /quotes/respond-gate"))
    }

    @Test fun 바로_열기도_막는다() {
        open("respond", compose = true); find(dialog); tap(later); gone(dialog); settle(); assertNull(device.findObject(sheet))
    }

    @Test fun 전공_외_확인_뒤에_프로필_확인() {
        open("browse", QuoteGateStub.Config(outside = true)); press("browse")
        find(By.text("전공 외 요청이에요")); assertEquals(0, count("GET /quotes/respond-gate"))
        device.findObjects(By.text("제안 보내기")).last().click()
        find(dialog)
    }

    @Test fun 남은_항목이_없으면_한_줄() {
        open("browse", QuoteGateStub.Config(missing = emptyList())); press("browse"); find(dialog)
        assertNull(device.findObject(has("남은 항목")))
        assertNotNull(device.findObject(By.text("고객이 어떤 선생님인지 알 수 있어야 견적을 보낼 수 있어요.")))
        shot("dialog_nomissing")
    }

    @Test fun 거절은_막지_않는다() {
        open("consult"); press("consult"); find(dialog)
        tap(By.text(ctx.getString(R.string.quote_decline_button)))
        find(By.text(ctx.getString(R.string.quote_decline_title))); settle(); shot("decline")
        // 나를 지정하지 않은 요청에는 거절이 없다
        open("browse", QuoteGateStub.Config(direct = false)); press("browse"); find(dialog)
        assertNull(device.findObject(By.text(ctx.getString(R.string.quote_decline_button))))
    }

    @Test fun 이력서가_없으면_새로_작성_강사() {
        open("respond", QuoteGateStub.Config(resumeId = null)); press("respond"); tap(write); find(teacherEditor); settle()
        tap(By.text("저장")); find(By.text("활동 지역, 희망 근무 지역, 학력을 입력해 주세요."))
        assertEquals(0, count("POST /resumes")); assertEquals(0, count("GET /resumes/"))
    }

    @Test fun 무용수는_학력_필수_새로_작성() {
        open("respond", QuoteGateStub.Config(role = "DANCER", missing = listOf("학력"), resumeId = null)); press("respond")
        find(has("남은 항목: 학력")); tap(write); find(By.text("무용수 이력서 등록/수정")); settle()
        tap(By.text("저장")); find(By.text("학력을 입력해 주세요.")); shot("dancer_missing"); tap(By.text("확인"))
        assertEquals(0, count("POST /resumes"))
        fillSchool(); tap(By.text("저장")); find(sheet)
        assertEquals(1, count("POST /resumes"))
        assertTrue("\"roleIntent\":\"DANCER\"" in QuoteGateStub.calls.first { it.startsWith("POST /resumes") })
        assertTrue("기본 이력서로", count("PATCH /resumes/7/default") > 0)
    }

    /** 다른 길로 들어온 무용수 편집은 학력 없이도 저장된다. */
    @Test fun 다른_길의_무용수는_그대로() {
        open("browse", QuoteGateStub.Config(gate = "pass", role = "DANCER")); find(By.text("성인 취미 발레 101"))
        instr.runOnMainSync {
            com.muyeon.app.ui.resume.ResumeActivity.startEdit(QuoteGateDebugActivity.current.get()!!, null, "dancer", seekProfile = true)
        }
        find(By.text("무용수 이력서 등록/수정")); settle(); tap(By.text("저장"))
        gone(By.text("무용수 이력서 등록/수정")); assertEquals(1, count("POST /resumes"))
    }

    /** 프로필 작성 화면 뒤에 있는 견적 화면을 다시 만든다(화면 정리 뒤 복원과 같은 저장 상태). 진짜 새로 만들어졌는지 확인. */
    private fun recreateBehind() {
        val old = QuoteGateDebugActivity.current.get()!!
        instr.runOnMainSync { old.recreate() }
        val end = System.currentTimeMillis() + timeout
        while (QuoteGateDebugActivity.current.get() === old && System.currentTimeMillis() < end) Thread.sleep(100)
        assertTrue("다시 만들어졌다", QuoteGateDebugActivity.current.get() !== old)
        settle(); fresh()
    }

    private fun saveAfter(before: () -> Unit) { before(); tap(By.text("저장")) }

    /** 자동견적 화면의 막힌 이유(nativeAction openSeekProfile)가 부르는 길 — 목록이 아니라 그 이력서 편집으로. */
    @Test fun 자동견적에서_프로필_작성으로() {
        for (id in listOf(7, null)) {
            open("browse", QuoteGateStub.Config(resumeId = id)); find(By.text("성인 취미 발레 101"))
            val a = QuoteGateDebugActivity.current.get()!!
            instr.runOnMainSync {
                repeat(2) { com.muyeon.app.ui.resume.SeekProfileEntry.openForQuote(a, a.lifecycleScope, com.muyeon.app.ui.quote.gate.QuoteProfileGateApi(a)) }
            }
            find(teacherEditor); settle()
            assertEquals("연타해도 한 번", 1, count("GET /quotes/respond-gate"))
            assertEquals(if (id == null) 0 else 1, count("GET /resumes/7"))
            tap(By.text("저장")); find(has("학력을 입력해 주세요.")); tap(By.text("확인"))
            device.pressBack(); find(By.text("성인 취미 발레 101")); settle()
            assertNull("하나만 떴다", device.findObject(teacherEditor))
        }
    }

    private fun message(): UiObject2 {
        repeat(6) {
            fresh(); device.findObject(By.text(DRAFT))?.let { return it }
            device.swipe(device.displayWidth / 2, device.displayHeight / 2, device.displayWidth / 2, device.displayHeight / 4, 20); Thread.sleep(300)
        }
        return find(By.text(DRAFT))
    }

    private fun writeDraft() {
        find(sheet); settle()
        device.findObjects(By.clazz("android.widget.EditText")).first().text = "55000"
        settle()
        repeat(6) {
            fresh()
            val label = device.findObject(By.text("견적 메시지"))
            val field = label?.let { l -> device.findObjects(By.clazz("android.widget.EditText")).firstOrNull { it.visibleBounds.top >= l.visibleBounds.top } }
            if (field != null) { field.text = DRAFT; settle(); return }
            device.swipe(device.displayWidth / 2, device.displayHeight / 2, device.displayWidth / 2, device.displayHeight / 4, 20); Thread.sleep(400)
        }
        error("메시지 칸 없음")
    }

    private fun send() {
        device.findObjects(By.text("제안 보내기")).last().click()
        find(By.text("제안을 보내시겠습니까?")); settle()
        device.findObjects(By.text("제안 보내기")).last().click()
    }

    @Test fun 전송이_막혀도_쓰던_글은_그대로_그리고_재생성() {
        for (s in listOf("browse", "respond", "consult")) for (recreate in listOf(false, true)) {
            open(s, QuoteGateStub.Config(gate = "pass", send = "blocked")); press(s); writeDraft(); send()
            find(dialog); settle(); if (!recreate) shot("send_blocked_$s")
            tap(later); gone(dialog); message()
            send(); tap(write); find(teacherEditor); settle()
            fillSchool(); saveAfter { if (recreate) recreateBehind() }
            find(sheet); message()
            assertNotNull("$s 금액", run { device.swipe(device.displayWidth / 2, device.displayHeight / 3, device.displayWidth / 2, device.displayHeight * 3 / 4, 10); settle(); device.findObject(By.textContains("55")) })
            if (recreate) shot("recreated_$s")
            // 이제 보내진다
            send(); gone(sheet); settle()
            assertEquals("$s 전송", 3, count("POST /quotes/101/responses"))
        }
    }

    @Test fun 프로필_화면에_있는_사이_다시_만들어져도_그_요청의_시트() {
        for (s in listOf("browse", "respond", "consult")) {
            open(s); press(s); tap(write); find(teacherEditor); settle()
            fillSchool(); saveAfter(::recreateBehind)
            find(sheet); settle()
            assertNull(device.findObject(dialog))
        }
    }

    @Test fun 다시_만들어진_뒤_저장_없이_나오면_시트_없음() {
        open("respond", compose = true); tap(write); find(teacherEditor); settle()
        recreateBehind(); device.pressBack(); settle()
        find(By.text(ctx.getString(R.string.quote_respond_send))); Thread.sleep(2_000)
        assertNull(device.findObject(sheet)); assertNull("바로 열기를 또 하지 않는다", device.findObject(dialog))
    }

    private companion object { const val DRAFT = "안녕하세요 시험 글입니다" }
}
