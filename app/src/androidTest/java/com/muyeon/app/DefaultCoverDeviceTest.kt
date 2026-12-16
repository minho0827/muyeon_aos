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
import com.muyeon.app.ui.cover.debug.CoverStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 대표 사진 기본 이미지(비트) — 디버그 가짜 서버(CoverStub)로 쓰기 화면 4개 · 목록 카드.
 *   미리 채움 · 분야 바꾸면 바뀜 · [다른 비트 이미지] 차례대로 · 연타 한 번 · [삭제] 뒤 분야 바꿔도 빈 칸 · 시트 [취소] · 시스템 뒤로 ·
 *   스위치 꺼짐 · 목록 오류 = 예전 칸 그대로 · 목록 카드 비트 이미지.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/cover_*.png
 */
@RunWith(AndroidJUnit4::class)
class DefaultCoverDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "cover_$name.png")) }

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
    private fun gone(s: BySelector) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(s) == null) return; Thread.sleep(300) }
        shot("notgone"); error("$s 남아 있음")
    }
    private fun tap(s: BySelector) {
        repeat(5) { try { find(s).click(); settle(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() } }
        find(s).click(); settle()
    }
    private fun doubleTap(s: BySelector) {
        val c = find(s).visibleCenter
        device.click(c.x, c.y); device.click(c.x, c.y)
        settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun back() { device.pressBack(); settle() }
    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.72).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
        Thread.sleep(500)
    }
    private fun swipeDown() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.75).toInt(), 25)
        Thread.sleep(500)
    }
    private fun toTop() { repeat(4) { swipeDown() }; fresh() }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.85) return o
            swipeUp()
        }
        return find(s)
    }
    /** 칸이 지금 보여 주는 것 — cover.default.<id> · cover.user · cover.empty. */
    private fun slotDesc(): String {
        val slot = find(res("cover.slot"))
        return slot.contentDescription?.takeIf { it.startsWith("cover.") }
            ?: slot.findObject(By.desc(Pattern.compile("cover\\..*")))?.contentDescription.orEmpty()
    }
    private fun waitSlot(want: String) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (runCatching { slotDesc() }.getOrDefault("") == want) return; Thread.sleep(250) }
        shot("slot_$want"); error("cover.slot 이 '$want' 아님: ${runCatching { slotDesc() }.getOrNull()}")
    }

    private fun open(screen: String, vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("screen", screen)
        extras.forEach { (k, v) -> when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v) } }
        ctx.startActivity(i)
        settle()
    }

    private fun id(n: Int) = "cover.default.${CoverStub.idOf(n)}"

    // ───────────────────────── 채용 공고 ─────────────────────────

    @Test fun 채용_미리채움_분야바꾸면바뀜_다른비트_차례대로_연타한번() {
        open("coverJob")
        scrollTo(res("cover.slot"))
        // 분야 안 고름 = 공통 첫 장(41).
        waitSlot(id(41))
        shot("01_job_common")
        // 발레 고름 → 발레 첫 장(00).
        toTop()
        find(By.text("발레")).click(); settle()
        scrollTo(res("cover.slot"))
        waitSlot(id(0))
        shot("02_job_ballet")
        // 사진 시트 — 안내 한 줄 · 버튼 5개(같은 너비 · 같은 높이).
        tap(res("cover.slot"))
        find(res("cover.sheet"))
        find(By.text("운영정책에 어긋나는 이미지 등록 시 이용이 제한될 수 있음"))
        val tags = listOf("cover.album", "cover.camera", "cover.next", "cover.delete", "cover.cancel")
        val bounds = tags.map { find(res(it)).visibleBounds }
        assertTrue(bounds.all { it.width() == bounds[0].width() && it.height() == bounds[0].height() })
        assertEquals(listOf("앨범에서 선택", "사진 촬영", "다른 비트 이미지", "삭제", "취소"), tags.map { find(res(it)).text })
        shot("03_job_sheet")
        // [다른 비트 이미지] 연타 = 한 번만(00 → 02).
        doubleTap(res("cover.next"))
        gone(res("cover.sheet"))
        waitSlot(id(2))
        shot("04_job_next")
        // 차례대로 돌림: 02 → 03 → 04 → 05 → 00.
        listOf(3, 4, 5, 0).forEach { n -> tap(res("cover.slot")); tap(res("cover.next")); waitSlot(id(n)) }
        // [취소] = 그대로.
        tap(res("cover.slot")); tap(res("cover.cancel")); gone(res("cover.sheet")); waitSlot(id(0))
        // 시스템 뒤로 = 시트만 닫힘.
        tap(res("cover.slot")); find(res("cover.sheet")); back(); gone(res("cover.sheet")); waitSlot(id(0))
        find(By.text("채용 공고 등록"))
    }

    @Test fun 채용_삭제하면_빈칸_분야바꿔도_빈칸_다른비트로_다시채움() {
        open("coverJob")
        scrollTo(res("cover.slot"))
        waitSlot(id(41))
        tap(res("cover.slot")); tap(res("cover.delete"))
        waitSlot("cover.empty")
        shot("05_job_deleted")
        toTop()
        find(By.text("현대무용")).click(); settle()
        scrollTo(res("cover.slot"))
        waitSlot("cover.empty")
        tap(res("cover.slot"))
        // 빈 칸이면 [삭제] 없음.
        assertNull(maybe(res("cover.delete"), 500))
        tap(res("cover.next"))
        waitSlot(id(11))
    }

    @Test fun 채용_스위치꺼짐_예전칸그대로() {
        open("coverJob", "cover" to false)
        find(By.text("채용 공고 등록"))
        scrollTo(By.text("이미지 업로드"))
        assertNull(maybe(res("cover.slot"), 800))
        shot("06_job_off")
    }

    @Test fun 채용_목록불러오기실패_예전칸그대로() {
        open("coverJob", "coverFail" to 1)
        scrollTo(By.text("이미지 업로드"))
        assertNull(maybe(res("cover.slot"), 800))
    }

    // ───────────────────────── 대타 · 캐스팅 · 레슨 ─────────────────────────

    @Test fun 대타_미리채움_분야바꾸면바뀜() {
        open("coverSub")
        scrollTo(res("cover.slot"))
        waitSlot(id(41))
        toTop()
        find(By.text("한국무용")).click(); settle()
        scrollTo(res("cover.slot"))
        waitSlot(id(6))
        shot("07_sub")
        tap(res("cover.slot")); tap(res("cover.next")); waitSlot(id(7))
    }

    @Test fun 캐스팅_미리채움_발레() {
        open("coverCasting")
        find(By.text("발레")).click(); settle()
        scrollTo(res("cover.slot"))
        waitSlot(id(0))
        shot("08_casting")
        tap(res("cover.slot")); tap(res("cover.next")); waitSlot(id(2))
    }

    @Test fun 레슨_사진단계_미리채움_발레() {
        open("coverLesson")
        val title = find(By.clazz("android.widget.EditText"))
        title.text = "성인 취미 발레"
        settle()
        tap(By.text("장르를 선택하세요"))
        tap(By.text("발레"))
        tap(By.text("다음"))
        find(By.text("소개·사진"))
        scrollTo(res("cover.slot"))
        waitSlot(id(0))
        shot("09_lesson")
        tap(res("cover.slot")); tap(res("cover.next")); waitSlot(id(2))
        // 이전 단계 → 다시 다음: 고른 것 그대로(작성 중 내용 유지).
        tap(By.text("이전")); tap(By.text("다음"))
        scrollTo(res("cover.slot"))
        waitSlot(id(2))
    }

    // ───────────────────────── 목록 카드 ─────────────────────────

    @Test fun 목록_사진없는줄_비트이미지_꺼짐이면_없음() {
        open("casting")
        find(has("겨울 정기공연"))
        shot("10_casting_list_on")
        open("hire")
        find(has("발레 강사 모집"))
        shot("11_hire_list_on")
        open("hire", "cover" to false)
        find(has("발레 강사 모집"))
        shot("12_hire_list_off")
    }
}
