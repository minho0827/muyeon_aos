package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.bit.debug.BitRefineDebugActivity
import com.muyeon.app.ui.bit.debug.BitStub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** ★ 2026-12-25 문의 칩(1안) — 가짜 서버(BitStub)로 문의 칩 → 다음 → 추가 요청 → 보내기 직전까지. 운영 서버로 아무것도 보내지 않는다. */
@RunWith(AndroidJUnit4::class)
class InquiryChipsDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private val title = "강사에게 궁금한 점을 골라 주세요."
    private val skip = "강사와 상담할 때 물어볼게요"
    private val detailTitle = "추가 요청사항이 있으면 알려주세요."
    private val submit = "무료견적 받기"

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun settle() { device.waitForIdle(); Thread.sleep(1200); fresh() }
    private fun find(s: BySelector, ms: Long = 10_000): UiObject2 {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 500)?.let { return it }; fresh() }
        shot("fail"); error("$s 없음")
    }
    private fun tap(text: String) {
        repeat(4) { try { find(By.text(text)).click(); return } catch (_: StaleObjectException) { Thread.sleep(300); fresh() } }
        find(By.text(text)).click()
    }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "inquiry_$name.png")) }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, BitRefineDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("fakeLogin", true).putExtra("inquiry", true)
        extras.forEach { (k, v) -> if (v is Boolean) i.putExtra(k, v) else i.putExtra(k, (v as Number).toLong()) }
        ctx.startActivity(i)
    }
    private fun toInquiry() {
        find(By.text(Pattern.compile("레슨 요청 시작하기|1/\\d")))
        device.findObject(By.text("레슨 요청 시작하기"))?.let { runCatching { it.click() } }
        settle()
        // 앞 질문이 사라지고 새 질문이 다 나온 뒤에 누른다('입력 중…' 0.9초).
        listOf("성인 발레", "40대 이상", "여자").forEach { tap(it); settle(); tap("다음"); Thread.sleep(800); settle() }
    }

    @After fun clean() {
        // 가짜 로그인 · 가짜 설문만 지운다(앱 데이터 · 진짜 로그인은 그대로).
        ctx.startActivity(Intent(ctx, BitRefineDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("logout", true))
        Thread.sleep(800)
        assertEquals("요청을 보내지 않았다", 0, BitStub.calls.count { it.startsWith("POST /quotes ") })
    }

    @Test fun 문의칩_다음_추가요청_보내기직전_수정_이어쓰기() {
        open(); toInquiry()
        find(By.text(title)); find(By.text(skip)); settle(); shot("1_first")
        assertTrue(BitStub.calls.any { it.startsWith("GET /dance-consult/hints ?categoryId=ballet&class=adult&age=40s+&gender=female") })
        // 고르기 · 새로고침
        tap("레슨비가 얼마예요?"); tap("준비물이 있나요?"); find(By.text("다음")); settle(); shot("2_picked")
        tap("추천 키워드 새로고침"); settle(); shot("3_refreshed")
        assertNotNull(device.findObject(By.text("레슨비가 얼마예요?")))
        assertNull("다음 묶음으로 바뀜", device.findObject(By.text("주차할 수 있나요?")))
        // 직접 쓰기(키보드)
        find(By.clazz("android.widget.EditText")).click(); Thread.sleep(1200)
        find(By.clazz("android.widget.EditText")).text = "주차도 돼요?"; settle(); shot("4_keyboard")
        assertTrue(find(By.clazz("android.widget.EditText")).visibleBounds.bottom <= find(By.text("다음")).visibleBounds.top)
        tap("다음")
        // 추가 요청
        find(By.text(detailTitle)); find(By.text("추천 키워드 새로고침")); settle()
        assertNotNull(device.findObject(By.text("레슨비가 얼마예요? 준비물이 있나요? 주차도 돼요?")))
        val chip = device.findObjects(By.text(Pattern.compile("힌트 \\d+")))
        assertEquals(setOf("힌트 38", "힌트 39"), chip.take(2).map { it.text }.toSet())
        chip[0].click(); settle(); shot("5_detail")
        val detailText = find(By.clazz("android.widget.EditText")).text
        find(By.text(submit))
        // 나갔다가 이어 쓰기 — 고른 것 그대로.
        device.pressBack(); settle()
        if (device.findObject(By.text("그만하기")) == null) { device.pressBack(); settle() }
        tap("그만하기"); Thread.sleep(1500)
        assertTrue(BitStub.draft.orEmpty().contains("ask.0"))
        open("keepDraft" to true)
        tap("이어서 작성하기"); find(By.text(detailTitle)); find(By.text("추천 키워드 새로고침")); settle(); shot("6_resumed")
        assertNotNull(device.findObject(By.text("레슨비가 얼마예요? 준비물이 있나요? 주차도 돼요?")))
        assertEquals(detailText, find(By.clazz("android.widget.EditText")).text)
        assertTrue(device.findObjects(By.checked(true)).isNotEmpty())
        find(By.text(submit))
    }

    @Test fun 안_고르면_상담할때_물어볼게요() {
        open(); toInquiry()
        find(By.text(title)); settle(); tap(skip)
        find(By.text(detailTitle)); settle(); shot("7_skipped")
        assertNotNull(device.findObject(By.text(skip)))
    }

    @Test fun 칩이_늦거나_예전서버면_예전화면() {
        open("hintDelay" to 6000); toInquiry()
        find(By.text("수업 관련 문의사항을 알려주세요!")); settle(); shot("8_plain_slow")
        assertNull(device.findObject(By.text(title)))
        assertNotNull("선택지까지 내려와 보인다", device.findObject(By.text("지금 작성할게요")))
        open("oldHints" to true); toInquiry()
        find(By.text("수업 관련 문의사항을 알려주세요!")); settle(); tap("지금 작성할게요"); settle(); shot("9_plain_old"); tap("다음")
        find(By.text("문의 내용을 알려 주세요."))
    }
}
