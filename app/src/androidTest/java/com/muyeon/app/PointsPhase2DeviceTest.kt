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
import com.muyeon.app.ui.benefits.debug.PointsStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-16 포인트 2차 — 운영 서버 없이(디버그 PointsDebugActivity + 가짜 서버 PointsStub) 진짜 화면으로.
 *   혜택 4상태 · 출석/뽑기/받기 움직임 끝 상태 · 미션 [참여] → 뒤로 = 같은 스크롤 · SNS 인증 → 확인 중 ·
 *   포인트 부족 시트 → 모으기 → 목표 채움 → 이어 가기 팝업 → 쓰던 견적 그대로 · 프로필 저장 +500P · 연타 · 화면마다 시스템 뒤로.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/p2_*.png
 */
@RunWith(AndroidJUnit4::class)
class PointsPhase2DeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun desc(part: String) = By.desc(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "p2_$name.png")) }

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
    /** 같은 자리를 아주 빠르게 두 번(연타). */
    private fun doubleTap(s: BySelector) {
        val c = find(s).visibleCenter
        device.click(c.x, c.y); device.click(c.x, c.y)
        settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun back() { device.pressBack(); settle() }

    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.75).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
        Thread.sleep(500)
    }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.86) return o
            swipeUp()
        }
        return find(s)
    }
    private fun toTop() {
        repeat(5) { device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.85).toInt(), 15); Thread.sleep(250) }
        settle()
    }
    private fun pullToRefresh() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.8).toInt(), 40)
        settle()
    }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) ->
            when (v) {
                is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Long -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v)
            }
        }
        ctx.startActivity(i)
        settle()
    }

    private fun balanceText(): String = find(res("benefits.balance")).contentDescription ?: ""
    private fun waitBalance(v: String) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(res("benefits.balance"))?.contentDescription == v) return; Thread.sleep(200) }
        shot("balance_$v"); error("잔액 $v 아님: ${balanceText()}")
    }

    // ───────────────────────── 4상태 ─────────────────────────

    @Test fun 상태4가지_불러오는중_내용_빈화면_오류후재시도() {
        open("slow" to 2_500L)
        find(res("benefits.content"), 8_000)
        shot("01_content")
        back()
        // 빈 화면(스위치 꺼짐).
        open("benefits" to "off")
        find(By.text("포인트 서비스 준비 중")); shot("02_empty_off")
        back()
        // 오류 → [다시 시도] → 내용.
        open("benefits" to "error")
        find(By.text("혜택 불러오기 실패")); shot("03_error")
        tap(By.text("다시 시도"))
        find(res("benefits.content"))
        back()
        // 네트워크 끊김 → 다시 시도.
        open("benefits" to "network")
        find(By.text("혜택 불러오기 실패")); shot("04_network")
        tap(By.text("다시 시도"))
        find(res("benefits.content"))
        // 당겨서 새로 고침 — 요청이 한 번 더 간다.
        val before = PointsStub.count("GET /benefits")
        pullToRefresh()
        assertTrue(PointsStub.count("GET /benefits") > before)
    }

    // ───────────────────────── 출석 · 뽑기 · 받기 ─────────────────────────

    @Test fun 출석_연타해도_한번_동전뒤_잔액_도장() {
        open()
        waitBalance("50P"); shot("05_before_attend")
        doubleTap(res("benefits.attend"))
        find(res("benefits.attendDone"))
        waitBalance("70P")
        find(res("benefits.stamp.on.3")); shot("06_after_attend")
        assertEquals(1, PointsStub.count("POST /benefits/attendance"))
        find(has("20P 받기 완료"))
    }

    /** ★ 12-17 숫자 규칙은 관리자 값 — 뽑기 범위 · 출석 연속 주기가 가짜 서버 값 그대로. 기본은 지금 값. */
    @Test fun 관리자숫자_바꾸면_뽑기범위_출석주기_그값() {
        open()
        find(has("50P부터 200P까지 · 하루 1번"))
        find(has("3일 연속"))
        open("costs" to "drawMin=30,drawMax=300,streakDays=4,streakBonus=3")
        find(has("30P부터 300P까지 · 하루 1번"))
        find(has("4일 연속"))
        shot("23_cost_settings")
    }

    @Test fun 뽑기_시트숫자_확인_동전() {
        open()
        waitBalance("50P")
        doubleTap(res("benefits.drawGo"))
        find(res("benefits.drawSheet"))
        // 숫자가 0 → 110 으로 굴러 끝난다.
        find(By.text("110P 당첨"), 4_000); shot("07_draw_sheet")
        assertEquals(1, PointsStub.count("POST /benefits/draw"))
        tap(res("benefits.drawOk"))
        gone(res("benefits.drawSheet"))
        waitBalance("160P")
        find(By.text("오늘 110P 당첨")); shot("08_after_draw")
        // 시스템 뒤로로 시트 닫기 — 다시 열리지 않는다(오늘 이미 뽑음).
        assertNull(maybe(res("benefits.drawGo"), 500))
    }

    @Test fun 미션받기_연타_완료_잔액() {
        open()
        waitBalance("50P")
        scrollTo(res("benefits.claim.comment"))
        doubleTap(res("benefits.claim.comment"))
        find(res("benefits.done.comment"))
        toTop()
        waitBalance("150P")
        shot("09_after_claim")
        assertEquals(1, PointsStub.count("POST /benefits/missions/comment/claim"))
    }

    // ───────────────────────── 참여 → 뒤로 = 같은 자리 ─────────────────────────

    @Test fun 미션참여_다녀와도_스크롤그대로_연타는_한번만() {
        open()
        find(res("benefits.content"))
        val target = res("benefits.go.review_write")
        scrollTo(target)
        val before = find(target).visibleBounds.top
        shot("10_scrolled")
        doubleTap(target)
        find(res("debug.target"))
        assertEquals("/myQuotes", find(res("debug.target.path")).text)
        shot("11_target")
        back()
        find(res("benefits.content"))
        // 한 장만 쌓였다 — 뒤로 한 번에 혜택으로.
        assertNull(maybe(res("debug.target"), 800))
        val after = find(target).visibleBounds.top
        assertTrue("스크롤 위치 $before → $after", kotlin.math.abs(before - after) <= 12)
        shot("12_back_same_scroll")
        // 돌아오면 조용히 다시 받는다.
        assertTrue(PointsStub.count("GET /benefits") >= 2)
    }

    @Test fun 내포인트_내역_새사유문구_뒤로() {
        open()
        tap(res("benefits.myPoints"))
        find(By.text("출석 체크"))
        find(By.text("강사 프로필 등록"))
        // ★ 12-17 [포인트 구매] 줄이 생겨 아래 줄은 밀어서 본다.
        scrollTo(By.text("기능 사용"))
        shot("13_history_labels")
        back()
        find(res("benefits.content"))
    }

    // ───────────────────────── SNS 인증 ─────────────────────────

    @Test fun SNS인증_사진올리면_확인중() {
        open()
        scrollTo(res("benefits.go.sns_instagram"))
        tap(res("benefits.go.sns_instagram"))
        find(res("benefits.snsSheet")); shot("14_sns_sheet")
        // 시트 시스템 뒤로 → 닫힘(목록 그대로).
        back()
        gone(res("benefits.snsSheet"))
        tap(res("benefits.go.sns_instagram"))
        find(res("benefits.snsSheet"))
        tap(res("benefits.snsUpload"))
        // 사진 고르기(시스템 사진 선택기) — 첫 사진.
        val picked = pickFirstPhoto()
        if (picked) {
            find(res("benefits.waiting.sns_instagram"), 15_000)
            find(has("적립 예정"))
            shot("15_sns_waiting")
            assertEquals(1, PointsStub.count("POST /benefits/sns/sns_instagram/proof"))
        } else {
            shot("15_sns_no_photo")
            error("사진 선택기에서 고를 사진이 없음")
        }
    }

    private fun pickFirstPhoto(): Boolean {
        settle()
        // 안드로이드 사진 선택기 — [사진] 탭 아래 첫 칸(왼쪽 위)을 누른다.
        Thread.sleep(3_000)
        device.click((device.displayWidth * 0.16).toInt(), (device.displayHeight * 0.55).toInt())
        settle()
        // 여러 장 고르기 화면이면 [추가].
        maybe(By.text(Pattern.compile("추가|Add|완료|Done")), 1_500)?.click()
        settle()
        return true
    }

    // ───────────────────────── 포인트 부족 → 모으기 → 이어 가기 ─────────────────────────

    @Test fun 부족시트_모으기_목표채움_이어가기_쓰던견적그대로() {
        open("screen" to "quote", "balance" to 50L)
        find(By.text("발레 제안 보내기"))
        writeQuote("주말 오전 가능합니다 · 시험 견적 메시지")
        shot("16_quote_written")
        send()
        // 402 → 모으기 먼저 시트.
        find(res("points.shortSheet"))
        find(By.text("150P 부족"))
        find(has("견적 보내기 200P · 보유 50P"))
        assertNull(maybe(By.text("빠른 미션"), 500)) // ★ 12-17 A안 S1 — 미션 목록은 혜택 화면에만
        shot("17_short_sheet")
        // 시트 시스템 뒤로 → 닫힘 · 쓰던 견적 그대로.
        back()
        gone(res("points.shortSheet"))
        find(has("시험 견적 메시지"))
        send()
        find(res("points.shortSheet"))
        doubleTap(res("points.shortCollect"))
        // 모으기 화면(한 장만).
        find(res("benefits.goal")); shot("18_collect")
        // 모으기 화면 시스템 뒤로 → 견적 시트로(쓰던 그대로) — 다시 들어간다.
        back()
        find(has("시험 견적 메시지"))
        send()
        tap(res("points.shortCollect"))
        find(res("benefits.goal"))
        // 댓글 받기 100P → 150P(아직 모자람 — 팝업 없음).
        scrollTo(res("benefits.claim.comment")); tap(res("benefits.claim.comment"))
        find(res("benefits.done.comment"))
        assertNull(maybe(has("이동할까요"), 1_500))
        // 위로 올려 뽑기 110P → 260P ≥ 200P → 팝업.
        toTop()
        tap(res("benefits.drawGo"))
        find(By.text("110P 당첨"), 4_000)
        tap(res("benefits.drawOk"))
        find(By.text("진행 중이던 견적서로 이동할까요?"), 6_000)
        find(By.text("작성 중인 견적서"))
        find(By.text("견적 보내기 200P · 보유 260P")); shot("19_continue_popup")
        tap(By.text("이동"))
        // 원래 견적 시트(보던 자리 그대로) — 쓰던 메시지 그대로, 모으기 화면은 남지 않는다.
        find(By.text("제안 보내기"))
        find(has("시험 견적 메시지")); shot("20_back_to_quote_draft")
        assertNull(maybe(res("benefits.goal"), 800))
        // 이제 보내진다.
        send()
        gone(has("시험 견적 메시지"))
        assertEquals(4, PointsStub.count("POST /quotes/101/responses"))
    }

    private fun writeQuote(msg: String) {
        // 금액은 비워 둠(협의) — 키보드가 아래 칸을 가리지 않게. 수업 길이 60분.
        tap(By.text("60분"))
        // 메시지 칸 — 시트 안을 밀어 내린다.
        repeat(3) {
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), 25)
            Thread.sleep(300)
        }
        fresh()
        val edits = device.findObjects(By.clazz("android.widget.EditText"))
        val box = edits.lastOrNull() ?: error("메시지 칸 없음")
        box.click(); settle()
        box.text = msg
        settle()
        device.pressBack() // 키보드 닫기
        settle()
    }

    private fun send() {
        tap(By.text("제안 보내기"))
        // 금액 비움 확인 → [그대로 보내기].
        maybe(By.text("그대로 보내기"), 2_000)?.click()?.also { settle() }
        // 발송 재확인 팝업의 [제안 보내기].
        val confirm = maybe(By.text("제안을 보내시겠습니까?"), 3_000)
        if (confirm != null) {
            fresh()
            val buttons = device.findObjects(By.text("제안 보내기"))
            buttons.maxByOrNull { it.visibleBounds.top }?.click()
            settle()
        }
    }

    // ───────────────────────── 프로필 +500P ─────────────────────────

    @Test fun 강사프로필저장_500P팝업_확인뒤닫힘_두번째는없음() {
        open("screen" to "resume")
        find(By.text("저장"))
        tap(By.text("저장"))
        find(res("points.rewardDialog"))
        find(By.text("+500P 적립"), 4_000)
        find(By.text("강사 프로필 등록")); shot("21_profile_reward")
        tap(By.text("확인"))
        find(res("debug.resume.saved"))
        assertEquals(1, PointsStub.count("POST /resumes"))
        // 같은 프로세스에서 다시 저장 — 적립 없음 → 팝업 없이 바로 닫힘.
        ctx.startActivity(Intent(ctx, PointsDebugActivity::class.java).putExtra("screen", "resume").putExtra("keep", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        settle()
        tap(By.text("저장"))
        find(res("debug.resume.saved"))
        assertNull(maybe(res("points.rewardDialog"), 800))
    }

    @Test fun 프로필팝업_시스템뒤로도_확인과같다() {
        open("screen" to "resume")
        tap(By.text("저장"))
        find(res("points.rewardDialog"))
        back()
        find(res("debug.resume.saved"))
    }

    @Test fun 프로필적립예정_동전없이_적립예정날짜() {
        open("screen" to "resume", "rewardWaiting" to true)
        tap(By.text("저장"))
        find(res("points.rewardDialog"))
        find(By.text("+500P 적립 예정"))
        find(res("points.rewardWaiting"))
        find(has("12월 23일 적립 예정")); shot("22_profile_reward_waiting")
        tap(By.text("확인"))
        find(res("debug.resume.saved"))
    }

    // ───────────────────────── 시스템 뒤로 ─────────────────────────

    @Test fun 혜택화면_시스템뒤로_닫힘() {
        open()
        find(res("benefits.content"))
        back()
        assertNull(maybe(res("benefits.content"), 1_000))
    }
}
