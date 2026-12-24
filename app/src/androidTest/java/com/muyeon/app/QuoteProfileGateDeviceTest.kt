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
 * ★ 2026-12-20 B안 맞춤 — 작성은 전체 화면(제목 "발레 견적 보내기"), 확인 창 없이 [견적 보내기 · nP] 한 번에 보낸다.
 *   빈 칸 누름 → 그 칸으로 올라가 주황 테두리 + 알림 한 줄 · 예약금 안내 한 번 · 메시지 칸 3→10줄.
 * ★ 2026-12-10 견적 보내기 전 프로필 확인 — 로그인·운영 서버 없이(디버그 화면 QuoteGateDebugActivity + 가짜 서버 QuoteGateStub).
 *  진짜 세 화면(모아보기 · 요청 하나 · 상담)과 진짜 이력서 편집 화면을 오간다.
 */
@RunWith(AndroidJUnit4::class)
class QuoteProfileGateDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private val dialog = has("이력서 작성 후 견적 보내기 가능")
    private val write = By.text("이력서 작성하기")
    private val later = By.text("나중에")
    /** ★ 12-18 작성은 전체 화면(QuoteComposeActivity) — 머리 제목 "{전공} 견적 보내기". */
    private val sheet = By.text("발레 견적 보내기")
    /** 아래 고정 [견적 보내기 · 200P]. */
    private val sendButton = By.textStartsWith("견적 보내기 ·")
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
                .putExtra("direct", config.direct).putExtra("outside", config.outside).putExtra("requester", config.requester),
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
            find(dialog); find(By.text("희망 근무 지역")); find(By.text("학력")); settle(); shot("dialog_$s")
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

    @Test fun 남은_항목이_없으면_칩_없음() {
        open("browse", QuoteGateStub.Config(missing = emptyList())); press("browse"); find(dialog)
        assertNull(device.findObject(By.text("희망 근무 지역")))
        assertNull(device.findObject(By.text("학력")))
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
        find(By.text("학력")); tap(write); find(By.text("무용수 이력서 등록/수정")); settle()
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

    /** 이력서 편집 뒤에 있는 작성 화면(QuoteComposeActivity)을 다시 만든다 — 쓰던 글이 저장 상태로 돌아오는지. */
    private fun composeActivity(): android.app.Activity? {
        var a: android.app.Activity? = null
        instr.runOnMainSync {
            val reg = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            a = androidx.test.runner.lifecycle.Stage.values().flatMap { reg.getActivitiesInStage(it) }
                .firstOrNull { it is com.muyeon.app.ui.quote.compose.QuoteComposeActivity && !it.isFinishing }
        }
        return a
    }

    private fun recreateCompose() {
        val old = checkNotNull(composeActivity()) { "작성 화면 없음" }
        instr.runOnMainSync { old.recreate() }
        val end = System.currentTimeMillis() + timeout
        while (composeActivity().let { it == null || it === old } && System.currentTimeMillis() < end) Thread.sleep(100)
        assertTrue("작성 화면이 다시 만들어졌다", composeActivity().let { it != null && it !== old })
        settle()
    }

    // ───────────── ★ 12-20 B안 작성 화면 ─────────────

    private fun png(name: String) { shot(name) }

    /** 지금 화면 비트맵에서 [r] 의 왼쪽 가장자리 근처(바깥 10px ~ 안쪽 6px)에 주황(OR500 #F58232) 점이 있나. */
    private fun orangeEdge(r: android.graphics.Rect): Boolean {
        val bmp = instr.uiAutomation.takeScreenshot() ?: return false
        try {
            val y0 = (r.top + 8).coerceIn(0, bmp.height - 1); val y1 = (r.bottom - 8).coerceIn(0, bmp.height - 1)
            for (y in y0..y1 step 4) for (x in (r.left - 24).coerceAtLeast(0)..(r.left + 8).coerceAtMost(bmp.width - 1)) {
                val c = bmp.getPixel(x, y)
                val red = android.graphics.Color.red(c); val g = android.graphics.Color.green(c); val b = android.graphics.Color.blue(c)
                if (red > 220 && g in 100..160 && b < 90) return true
            }
            return false
        } finally { bmp.recycle() }
    }

    private fun messageField(): UiObject2 {
        repeat(8) {
            fresh()
            val label = device.findObject(By.text("견적 메시지"))
            val f = label?.let { l -> device.findObjects(By.clazz("android.widget.EditText")).firstOrNull { it.visibleBounds.top >= l.visibleBounds.bottom - 4 } }
            if (f != null && f.visibleBounds.bottom < device.displayHeight * 4 / 5) return f
            device.swipe(device.displayWidth / 2, device.displayHeight * 2 / 3, device.displayWidth / 2, device.displayHeight / 3, 30); Thread.sleep(400)
        }
        error("메시지 칸 없음")
    }

    private fun openCompose(requester: String = "ACADEMY") {
        open("respond", QuoteGateStub.Config(gate = "pass", requester = requester)); press("respond"); find(sheet); settle()
    }

    /** 빈 채로 누르면 회당 수업 길이 → 견적 메시지 순서로 데려간다. 버튼은 늘 켜져 있고 서버로는 아무것도 안 보낸다. */
    @Test fun B_빈칸_누르면_그칸으로_주황테두리_알림() {
        openCompose("GENERAL")
        val btn = find(sendButton)
        assertTrue("버튼 켜짐", btn.isEnabled)
        tap(sendButton)
        val toastBox = find(By.text("회당 수업 길이를 골라 주세요")).visibleBounds
        Thread.sleep(500); fresh()
        // 알림이 데려간 칸(길이 칩)을 가리면 안 된다
        val chip = find(By.text("60분")).visibleBounds
        assertTrue("알림이 길이 칸을 가림 chip=$chip toast=$toastBox", chip.bottom <= toastBox.top)
        png("compose_empty_duration")
        assertEquals("보내지 않는다", 0, count("POST /quotes/101/responses"))
        // 길이를 고르면 다음 빈 칸(견적 메시지)
        scrollTo(By.text("60분")).click(); settle()
        tap(sendButton)
        find(By.text("견적 메시지를 입력해 주세요"))
        Thread.sleep(600); fresh()
        val f = messageField()
        val r = f.visibleBounds
        assertTrue("메시지 칸이 화면 안으로 올라왔다 $r", r.top >= 0 && r.bottom <= device.displayHeight)
        assertTrue("주황 테두리", orangeEdge(r))
        png("compose_empty_message")
        assertEquals(0, count("POST /quotes/101/responses"))
        // 글을 쓰면 테두리가 사라지고 보낼 수 있다(금액 비움 → 금액 확인 시트)
        f.text = DRAFT; settle()
        assertTrue("쓰고 나면 테두리 없음", !orangeEdge(messageField().visibleBounds))
    }

    /** ★ 12-24 견적 쓰기에서 '내 레슨 스타일' 줄을 뺐다(스타일은 프로필에서만). */
    @Test fun B_레슨스타일_줄_없음과_예약금_안내_한번() {
        openCompose()
        scrollTo(By.text("내 이력서 넣기"))
        assertEquals("레슨 스타일 줄 없음", 0, device.findObjects(has("레슨 스타일")).size)
        png("compose_no_lesson_style")
        // 예약금 켜기 → 안내 한 번만
        val hint = com.muyeon.app.ui.lesson.LessonRefundPolicyRepo.current().deposit.hint
        scrollTo(By.text("예약금 결제 후 확정")).click(); settle()
        scrollTo(By.text(hint))
        assertEquals("예약금 안내는 한 번", 1, device.findObjects(By.text(hint)).size)
        png("compose_deposit_once")
    }

    /** ★ 12-24 원장도 유형 전환 없이 학원 정보로 견적을 보낸다 — 강사 전용 조회(/resumes)는 부르지 않는다. */
    @Test fun B_원장은_학원_정보로_보낸다() {
        val before = com.muyeon.app.webview.ActiveRole.current(ctx)
        com.muyeon.app.webview.ActiveRole.store(ctx, "ACADEMY")
        try {
            openCompose()
            scrollTo(By.text("내 학원 정보 넣기"))
            assertEquals("레슨 스타일 줄 없음", 0, device.findObjects(has("레슨 스타일")).size)
            png("compose_academy")
            open("respond", QuoteGateStub.Config(gate = "pass")); press("respond")
            writeDraft(); send(); Thread.sleep(800)
            val sent = QuoteGateStub.calls.filter { it.startsWith("POST /quotes/101/responses") }
            assertEquals("한 번 전송 $sent", 1, sent.size)
            assertTrue("학원 정보 첨부 $sent", sent.first().contains("\"attachmentType\":\"ACADEMY\""))
            assertEquals("강사 이력서 조회 없음", 0, count("GET /resumes"))
        } finally { com.muyeon.app.webview.ActiveRole.store(ctx, before) }
    }

    @Test fun B_메시지칸_3줄에서_10줄까지_늘어남() {
        openCompose()
        fun h(text: String): Int { val f = messageField(); f.text = text; settle(); return messageField().visibleBounds.height() }
        val one = h("한 줄")
        val five = h((1..5).joinToString("\n") { "줄 $it" })
        val ten = h((1..10).joinToString("\n") { "줄 $it" })
        val twenty = h((1..20).joinToString("\n") { "줄 $it" })
        assertTrue("5줄이면 늘어남 $one → $five", five > one)
        assertTrue("10줄이면 더 늘어남 $five → $ten", ten > five)
        assertTrue("10줄 넘으면 그대로 $ten → $twenty", Math.abs(twenty - ten) <= 4)
        // 3줄 이하는 처음 크기 그대로
        assertTrue("1줄 = 최소 3줄 높이 $one", Math.abs(h("가\n나") - one) <= 4)
        h((1..12).joinToString("\n") { "줄 $it" }); png("compose_message_grown")
    }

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

    /** ★ 12-18 확인 창 없이 바로 보낸다. */
    private fun send() { tap(sendButton); settle() }

    @Test fun 전송이_막혀도_쓰던_글은_그대로_그리고_재생성() {
        for (s in listOf("browse", "respond", "consult")) for (recreate in listOf(false, true)) {
            open(s, QuoteGateStub.Config(gate = "pass", send = "blocked")); press(s); writeDraft(); send()
            find(dialog); settle(); if (!recreate) shot("send_blocked_$s")
            tap(later); gone(dialog); message()
            send(); tap(write); find(teacherEditor); settle()
            fillSchool(); saveAfter { if (recreate) recreateCompose() }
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
