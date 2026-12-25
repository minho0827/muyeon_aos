package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.benefits.collect.PointsCollectActivity
import com.muyeon.app.ui.quote.debug.QuoteGateDebugActivity
import com.muyeon.app.ui.quote.debug.QuoteGateStub
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-20 견적 메시지 AI로 쓰기 — 로그인·운영 서버 없이(QuoteGateDebugActivity + 가짜 서버 QuoteGateStub).
 *   요청 하나 → [제안 보내기] → 작성 전체 화면 → [AI로 쓰기 · 200P] → 시트(고르기 · 만드는 중 · 결과) → [메시지에 넣기].
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/qai_*.png
 */
@RunWith(AndroidJUnit4::class)
class QuoteAiDraftDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private val composeTitle = By.text("발레 견적 보내기")
    private val chip = By.text("AI로 쓰기 · 200P")
    private val pickTitle = By.text("AI로 견적 메시지 쓰기")
    private val resultTitle = By.text("AI 견적 메시지")
    private val make = By.text("만들기 · 200P")
    private val put = By.text("메시지에 넣기")
    private val sendButton = By.textStartsWith("견적 보내기 ·")

    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "qai_$name.png")) }
    private fun find(s: BySelector): UiObject2 {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 700)?.let { return it }; fresh() }
        shot("fail"); error("$s 없음")
    }
    private fun gone(s: BySelector) = assertTrue("$s 남아 있음", device.wait(Until.gone(s), timeout))
    private fun tap(s: BySelector) { find(s).click() }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun calls(prefix: String) = QuoteGateStub.calls.filter { it.startsWith(prefix) }

    private fun openCompose(ai: String = "ok", send: String = "ok", balance: Long = -1) {
        instr.runOnMainSync { QuoteGateStub.install() }
        ctx.startActivity(
            Intent(ctx, QuoteGateDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("screen", "respond").putExtra("gate", "pass").putExtra("send", send).putExtra("ai", ai).putExtra("balance", balance),
        )
        QuoteGateStub.calls.clear()
        tap(By.text(ctx.getString(R.string.quote_respond_send)))
        find(composeTitle); settle()
    }

    /** 메시지 칸(“견적 메시지” 아래 EditText)을 화면 가운데쯤으로. */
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

    /** 혜택 화면 → 작성 화면. 팝업이 있으면 [나중에], 그다음 뒤로가기 — 제목이 보일 때까지(전환이 늦으면 한 번 더). */
    private fun backToCompose() {
        repeat(3) {
            device.wait(Until.findObject(By.text("나중에")), 1_500)?.let { it.click(); settle() }
            device.pressBack()
            if (device.wait(Until.hasObject(composeTitle), 4_000)) { settle(); return }
            fresh()
        }
        find(composeTitle); settle()
    }

    private fun openSheet() { messageField(); tap(chip); find(pickTitle); settle() }

    private fun makeDraft() {
        openSheet()
        tap(make)
        find(resultTitle); find(has("발레 경력 8년")); settle()
    }

    @Test fun 시트_열고_만들기_결과_넣기() {
        openCompose()
        // 먼저 내 글을 써 둔다 — 넣을 때 바꾸기 확인
        device.findObjects(By.clazz("android.widget.EditText")).first().text = "55000"
        messageField().text = "제가 쓴 글"; settle()
        openSheet()
        find(By.text("회원 요청")); find(By.text("대상 · 초등")); find(has("자세가 구부정해서"))
        find(By.text("정중하게")); find(By.text("친근하게")); find(By.text("짧게"))
        find(By.text("내 프로필 · 눌러서 빼기"))
        // 잔액을 알면 "내 포인트 …P → …P · 총 2번(…)" 한 줄로 합쳐진다(기기 계정 잔액 · 앞 시험의 잔액이 앱 저장소에 남는다) — 둘 다 통과.
        find(has("총 2번(다시 만들기 1번 포함)"))
        shot("1_pick")
        tap(By.text("바른 자세부터")); tap(By.text("친근하게")); settle(); shot("2_pick_toggled")
        tap(make)
        find(resultTitle); val draft = find(has("발레 강사예요")).text; settle()
        assertTrue("다시 만들기 1번", device.hasObject(By.text("다시 만들기 · 남은 1번")))
        shot("3_result")
        val body = calls("POST /quotes/101/ai-message").single()
        assertTrue(body, "\"tone\":\"FRIENDLY\"" in body && "\"exclude\":[\"style\"]" in body && "bundleId" !in body)
        tap(put)
        find(has("AI 메시지로 바꾸기")); settle(); shot("4_replace")
        tap(By.text("바꾸기"))
        find(By.text("메시지에 넣음 · 고쳐서 보내기")); settle(); shot("5_inserted")
        assertEquals(draft, messageField().text)
        assertEquals(1, calls("POST /quotes/101/ai-message/inserted").size)
        assertTrue(calls("POST /quotes/101/ai-message/inserted").single().contains("\"runId\":901"))
        // 남은 번이 있으면 [AI 메시지 · 남은 1번] — 다시 열어도 서버를 부르지 않는다
        tap(By.text("AI 메시지 · 남은 1번")); find(resultTitle); settle()
        assertEquals(1, calls("POST /quotes/101/ai-message").count { !it.contains("/inserted") })
        device.pressBack(); gone(resultTitle); settle()
        // 보내면 aiRunId 가 함께 간다
        tap(sendButton); settle()
        val sent = QuoteGateStub.calls.firstOrNull { it.startsWith("POST /quotes/101/responses") }
        assertNotNull("보냄", sent)
        assertTrue(sent!!, "\"aiRunId\":901" in sent)
    }

    @Test fun 다시만들기_0번이면_흐리고_안눌림() {
        openCompose()
        makeDraft()
        val darkBefore = darkest(find(By.text("다시 만들기 · 남은 1번")))
        tap(By.text("다시 만들기 · 남은 1번"))
        find(By.text("다시 만들기 · 남은 0번")); find(has("(2)")); settle()
        val again = find(By.text("다시 만들기 · 남은 0번"))
        val put = find(put)
        assertEquals("버튼 자리 그대로(같은 높이)", put.visibleBounds.height(), again.visibleBounds.height())
        val darkAfter = darkest(again)
        assertTrue("0번이면 흐림 $darkBefore → $darkAfter", darkAfter > darkBefore + 0.2)
        shot("6_again_zero")
        again.click(); settle()
        assertEquals("0번이면 더 부르지 않음", 2, calls("POST /quotes/101/ai-message").count { !it.contains("/inserted") })
        assertTrue("두 번째는 같은 묶음", calls("POST /quotes/101/ai-message")[1].contains("\"bundleId\":31"))
    }

    @Test fun 말투_탭마다_그_글이_보이고_그_글이_들어간다() {
        openCompose()
        makeDraft()
        val polite = find(By.res("quoteAi.result")).text
        tap(By.text("친근하게")); find(By.res("quoteAi.toneEmpty")); settle(); shot("12_tone_empty")
        tap(By.text("다시 만들기 · 남은 1번")); find(By.text("다시 만들기 · 남은 0번")); settle()
        val friendly = find(By.res("quoteAi.result")).text; shot("13_tone_friendly")
        assertTrue("서로 다른 글", polite != friendly)
        tap(By.text("정중하게")); settle(); shot("14_tone_polite")
        assertEquals(polite, find(By.res("quoteAi.result")).text)
        tap(By.text("짧게")); find(By.res("quoteAi.toneEmpty")); settle(); shot("15_tone_empty_zero")
        tap(By.text("정중하게")); settle()
        tap(put)
        device.wait(Until.findObject(By.text("바꾸기")), 1_500)?.click()
        find(By.text("메시지에 넣음 · 고쳐서 보내기")); settle()
        assertEquals("고른 탭의 글", polite, messageField().text)
        assertTrue(calls("POST /quotes/101/ai-message/inserted").single().contains("\"runId\":901"))
    }

    @Test fun AI_실패_알림() {
        openCompose(ai = "fail")
        openSheet()
        tap(make)
        find(By.text("AI 생성 실패 · 포인트 미차감")); settle()
        shot("7_failed")
        assertFalse("시트 닫힘", device.hasObject(pickTitle))
        assertTrue("버튼은 그대로 [AI로 쓰기 · 200P]", device.hasObject(chip))
    }

    @Test fun 포인트_부족_팝업에서_포인트_모으기() {
        openCompose(ai = "short")
        messageField().text = "쓰던 글"; settle()
        openSheet()
        tap(make)
        find(By.text("포인트 부족")); find(By.text("필요 200P · 내 포인트 50P")); find(By.text("혜택에서 포인트를 모으러 갈까요?"))
        find(By.text("취소")); settle()
        shot("8_lack")
        val monitor = instr.addMonitor(PointsCollectActivity::class.java.name, null, false)
        tap(By.text("포인트 모으기"))
        val benefits = instr.waitForMonitorWithTimeout(monitor, timeout)
        assertNotNull("혜택 화면 열림", benefits)
        settle(); shot("9_benefits")
        // 기기 계정 잔액이 이미 200P 이상이면 혜택 화면이 [이동]/[나중에] 팝업을 띄운다 — 뒤로가기가 팝업만 닫지 않게 먼저 [나중에].
        backToCompose()
        assertEquals("돌아오면 쓰던 글 그대로", "쓰던 글", messageField().text)
    }

    @Test fun 견적_보내기_부족도_같은_팝업() {
        openCompose(send = "short")
        device.findObjects(By.clazz("android.widget.EditText")).first().text = "55000"
        messageField().text = "보낼 글"; settle()
        tap(sendButton)
        find(By.text("포인트 부족")); find(By.text("필요 200P · 내 포인트 50P")); find(By.text("포인트 모으기")); settle()
        shot("11_send_lack")
        tap(By.text("취소")); gone(By.text("포인트 부족"))
        assertEquals("보낼 글", messageField().text)
    }

    /** 버튼 가운데 가로줄에서 가장 어두운 점의 밝기(0~1) — 글자가 흐려지면 커진다. */
    private fun darkest(o: UiObject2): Double {
        val r = o.visibleBounds
        val bmp = instr.uiAutomation.takeScreenshot() ?: return 1.0
        try {
            var min = 1.0
            for (y in (r.centerY() - 8)..(r.centerY() + 8) step 2) for (x in (r.left + 4) until (r.right - 4) step 2) {
                val c = bmp.getPixel(x.coerceIn(0, bmp.width - 1), y.coerceIn(0, bmp.height - 1))
                val l = (android.graphics.Color.red(c) + android.graphics.Color.green(c) + android.graphics.Color.blue(c)) / (3 * 255.0)
                if (l < min) min = l
            }
            return min
        } finally { bmp.recycle() }
    }
}
