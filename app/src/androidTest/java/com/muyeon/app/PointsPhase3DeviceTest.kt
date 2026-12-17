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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 포인트 3차 — 운영 서버 없이(디버그 PointsDebugActivity + 가짜 서버 PointsStub/Phase3Stub) 진짜 화면으로.
 *   끌어올리기 시트 · 연타 한 번 · 강조 중 · 내일 다시 · 402 → 모으기 → 이어 가기(같은 공고 시트) · 반려 칩 · 스위치 꺼짐 ·
 *   공개 목록 강조 카드(대타 · 캐스팅 · 채용) · 재알림 · 넓혀 다시 보내기(0명 · n명) · 오류 → 다시 시도 · 화면마다 시스템 뒤로 · 스크롤 유지.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/p3_*.png
 */
@RunWith(AndroidJUnit4::class)
class PointsPhase3DeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "p3_$name.png")) }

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
    /** 태그 칸 안 글자(Compose Text 하나면 그 글자, 묶음이면 첫 글자 자식). */
    private fun textOf(tag: String): String {
        val o = find(res(tag))
        return o.text ?: o.children.firstNotNullOfOrNull { it.text } ?: o.contentDescription ?: ""
    }
    private fun waitText(tag: String, part: String) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (runCatching { textOf(tag) }.getOrDefault("").contains(part)) return; Thread.sleep(250) }
        shot("text_$tag"); error("$tag 에 '$part' 없음: ${runCatching { textOf(tag) }.getOrNull()}")
    }

    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, (device.displayHeight * 0.72).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
        Thread.sleep(500)
    }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.8) return o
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

    // ───────────────────────── 끌어올리기 ─────────────────────────

    /** ★ 12-18 확인 버튼 "300P로 끌어올리기"가 [취소]와 같은 폭이라 두 줄로 잘림 → "끌어올리기"(제목이 "300P 사용"). */
    @Test fun 끌어올리기_확인버튼_짧은문구_취소와같은크기() {
        open("screen" to "postings", "balance" to 1_000L)
        tap(res("bump.go.JOB-11"))
        find(res("bump.sheet"))
        find(By.text("300P 사용"))
        assertEquals("끌어올리기", textOf("bump.confirm"))
        val a = find(res("bump.confirm")).visibleBounds; val b = find(res("bump.cancel")).visibleBounds
        assertTrue(kotlin.math.abs(a.width() - b.width()) <= 1); assertEquals(a.height(), b.height())
        shot("12_bump_confirm_short")
    }

    @Test fun 끌어올리기_연타해도_시트하나_요청한번_강조중_내일다시() {
        open("screen" to "postings", "balance" to 1_000L)
        find(res("bump.go.JOB-11"))
        assertEquals("300P로 끌어올리기", textOf("bump.go.JOB-11"))
        // ★ 12-17 채용중 칩 = 주황 톤온톤(색은 캡처로 확인).
        assertEquals("채용중", textOf("posting.status.JOB-11"))
        // 이미 오늘 끌어올린 대타 — 강조 중 + 회색 '내일 다시'.
        waitText("bump.highlight.SUB-12", "24시간 강조 중")
        assertEquals("내일 다시", textOf("bump.wait.SUB-12"))
        shot("01_postings")
        doubleTap(res("bump.go.JOB-11"))
        find(res("bump.sheet"))
        find(By.text("300P 사용"))
        find(By.text("목록 맨 위 · 24시간 강조"))
        waitText("bump.cost", "1,000P → 700P")
        assertEquals(1, device.findObjects(res("bump.sheet")).size)
        shot("02_bump_sheet")
        doubleTap(res("bump.confirm"))
        gone(res("bump.sheet"))
        find(By.text("끌어올리기 완료"))
        shot("03_bump_done_toast")
        waitText("bump.highlight.JOB-11", "24시간 강조 중")
        assertEquals("내일 다시", textOf("bump.wait.JOB-11"))
        assertNull(maybe(res("bump.go.JOB-11"), 500))
        assertEquals(1, PointsStub.count("POST /me/postings/job/11/bump"))
        // 목록을 다시 받지 않고 그 줄만 바꿨다.
        assertEquals(1, PointsStub.count("GET /me/postings/page"))
        shot("04_bump_row_after")
    }

    /** ★ 12-17 금액은 관리자 값 — 가짜 서버가 바꾼 값(GET /points/costs · 줄 bumpCost · 미리 세기 cost)이 버튼 · 시트 · 잔액 줄에 그대로. */
    @Test fun 관리자금액_바꾸면_끌어올리기_재알림_다시보내기_그값() {
        val costs = "POSTING_BUMP=400,REMIND=150,LESSON_REQUEST_BROADCAST=700"
        open("screen" to "postings", "balance" to 1_000L, "costs" to costs)
        waitText("bump.go.JOB-11", "400P로 끌어올리기")
        tap(res("bump.go.JOB-11"))
        find(By.text("400P 사용"))
        waitText("bump.cost", "1,000P → 600P")
        shot("26_cost_bump_400")
        back()
        open("screen" to "quoteDetail", "balance" to 1_000L, "costs" to costs)
        waitText("boost.remind", "150P로 재알림")
        tap(res("boost.resend"))
        find(res("resend.sheet"))
        tap(res("resend.region.경기"))
        waitText("resend.send", "700P로 보내기")
        shot("27_cost_resend_700")
    }

    @Test fun 끌어올리기시트_시스템뒤로_취소_요청없음() {
        open("screen" to "postings", "balance" to 1_000L)
        tap(res("bump.go.JOB-11"))
        find(res("bump.sheet"))
        back()
        gone(res("bump.sheet"))
        find(res("bump.go.JOB-11"))
        tap(res("bump.go.JOB-11"))
        tap(res("bump.cancel"))
        gone(res("bump.sheet"))
        assertEquals(0, PointsStub.count("POST /me/postings/job/11/bump"))
        // 화면 시스템 뒤로 = 닫힘.
        back()
        assertNull(maybe(res("bump.go.JOB-11"), 1_000))
    }

    @Test fun 포인트부족_모으기_목표채움_이어가기_같은공고시트() {
        open("screen" to "postings", "balance" to 100L)
        tap(res("bump.go.JOB-11"))
        waitText("bump.cost", "100P → 0P")
        tap(res("bump.confirm"))
        // 402 → 모으기 먼저 시트.
        find(res("points.shortSheet"))
        find(By.text("200P 부족"))
        find(has("공고 끌어올리기 300P · 보유 100P"))
        shot("05_bump_short")
        // 시트 시스템 뒤로 → 닫힘 · 목록 그대로.
        back()
        gone(res("points.shortSheet"))
        find(res("bump.go.JOB-11"))
        tap(res("bump.go.JOB-11"))
        tap(res("bump.confirm"))
        find(res("points.shortSheet"))
        doubleTap(res("points.shortCollect"))
        find(res("benefits.goal")); shot("06_collect")
        // 댓글 받기 100P → 200P(아직 모자람).
        scrollTo(res("benefits.claim.comment")); tap(res("benefits.claim.comment"))
        find(res("benefits.done.comment"))
        assertNull(maybe(has("이동할까요"), 1_500))
        toTop()
        tap(res("benefits.drawGo"))
        find(By.text("110P 당첨"), 4_000)
        tap(res("benefits.drawOk"))
        find(By.text("진행 중이던 공고로 이동할까요?"), 6_000)
        find(By.text("공고 끌어올리기 300P · 보유 310P")); shot("07_continue_popup")
        tap(By.text("이동"))
        // 같은 공고 시트가 다시 열린다(쓰던 화면 그대로).
        find(res("bump.sheet"))
        waitText("bump.cost", "310P → 10P")
        shot("08_bump_sheet_again")
        assertNull(maybe(res("benefits.goal"), 800))
        tap(res("bump.confirm"))
        gone(res("bump.sheet"))
        waitText("bump.highlight.JOB-11", "24시간 강조 중")
        assertEquals(3, PointsStub.count("POST /me/postings/job/11/bump"))
    }

    @Test fun 반려된공고_반려됨칩_사유_200P돌려줌_끌어올리기없음() {
        open("screen" to "postings", "balance" to 1_000L)
        scrollTo(res("reject.CASTING-13"))
        find(By.text("반려됨"))
        find(By.text("사유 · 공고 본문에 개인 연락처 포함"))
        find(By.text("200P 돌려줌"))
        assertNull(maybe(res("bump.go.CASTING-13"), 500))
        assertNull(maybe(res("bump.wait.CASTING-13"), 300))
        shot("09_reject_chip")
    }

    @Test fun 카드보기_다녀와도_스크롤그대로_당겨서새로고침() {
        open("screen" to "postings", "balance" to 1_000L)
        val target = res("posting.JOB-18")
        scrollTo(target)
        val before = find(target).visibleBounds.top
        doubleTap(target)
        find(res("debug.target"))
        assertEquals("view/JOB/18", find(res("debug.target.path")).text)
        back()
        assertNull(maybe(res("debug.target"), 800))
        val after = find(target).visibleBounds.top
        assertTrue("스크롤 위치 $before → $after", kotlin.math.abs(before - after) <= 12)
        shot("10_back_same_scroll")
        toTop()
        val n = PointsStub.count("GET /me/postings/page")
        pullToRefresh()
        assertTrue(PointsStub.count("GET /me/postings/page") > n)
    }

    @Test fun 스위치꺼짐_내공고_요청상세_목록_새칸없음() {
        open("screen" to "postings", "phase3" to false)
        find(res("posting.JOB-11"))
        assertNull(maybe(res("bump.go.JOB-11"), 800))
        shot("11_off_postings")
        open("screen" to "quoteDetail", "phase3" to false)
        find(By.text("성인 취미 발레"))
        assertNull(maybe(res("boost.section"), 1_500))
        assertNull(maybe(res("boost.remind"), 300))
        shot("12_off_quote")
        open("screen" to "subs", "phase3" to false)
        find(has("토요일 오전 대타"))
        assertNull(maybe(res("bump.chip"), 800))
    }

    // ───────────────────────── 공개 목록 강조 카드 ─────────────────────────

    @Test fun 공개목록_끌어올림칩_주황테두리_대타_캐스팅_채용() {
        open("screen" to "subs")
        find(has("토요일 오전 대타"))
        find(res("bump.chip")); find(res("bump.highlighted"))
        assertEquals(1, device.findObjects(res("bump.chip")).size)
        shot("13_subs_highlight")
        open("screen" to "casting")
        find(has("겨울 정기공연"))
        find(res("bump.chip")); find(res("bump.highlighted"))
        shot("14_casting_highlight")
        back()
        open("screen" to "hire")
        val chip = maybe(res("bump.chip"), 8_000)
        shot("15_hire_highlight")
        assertNotNull("채용 목록 끌어올림 칩", chip)
    }

    // ───────────────────────── 재알림 · 넓혀 다시 보내기 ─────────────────────────

    @Test fun 요청상세_위칸숫자_재알림_연타한번() {
        open("screen" to "quoteDetail", "balance" to 1_000L)
        waitText("boost.stats", "알림 받은 강사님 34명 · 본 강사님 12명 · 견적 0개")
        assertEquals("100P로 재알림", textOf("boost.remind"))
        assertEquals("조건 넓혀 다시 보내기", textOf("boost.resend"))
        // 같은 줄 버튼 같은 크기.
        val a = find(res("boost.remind")).visibleBounds; val b = find(res("boost.resend")).visibleBounds
        assertEquals(a.width(), b.width()); assertEquals(a.height(), b.height())
        shot("16_quote_boost")
        doubleTap(res("boost.remind"))
        find(By.text("5명에게 다시 알림"))
        shot("17_remind_toast")
        waitText("boost.remind", "오늘 재알림 완료")
        assertEquals(1, PointsStub.count("POST /quotes/201/remind"))
        tap(res("boost.remind"))
        assertEquals(1, PointsStub.count("POST /quotes/201/remind"))
    }

    @Test fun 다시보내기_0명이면_회색버튼_요청없음_시스템뒤로닫힘() {
        open("screen" to "quoteDetail", "balance" to 1_000L, "resendZero" to true)
        tap(res("boost.resend"))
        find(res("resend.sheet"))
        waitText("resend.preview", "넓힐 조건 고르기")
        tap(res("resend.region.경기"))
        waitText("resend.preview", "조건에 맞는 새 강사님 없음")
        assertTrue(!find(res("resend.send")).isEnabled)
        shot("18_resend_zero")
        tap(res("resend.send"))
        assertEquals(0, PointsStub.count("POST /quotes/201/resend"))
        // ★ 12-17 조건을 고른 채 뒤로 = 나가기 팝업 → [삭제하고 나가기].
        back()
        find(By.text("이 화면을 나가시겠습니까?"))
        tap(By.text("삭제하고 나가기"))
        gone(res("resend.sheet"))
        find(res("boost.resend"))
    }

    @Test fun 다시보내기_조건고른채_닫으면_나가기팝업3버튼_나가기는조건유지() {
        open("screen" to "quoteDetail", "balance" to 1_000L)
        tap(res("boost.resend"))
        find(res("resend.sheet"))
        tap(res("resend.region.경기"))
        waitText("resend.preview", "새로 받을 강사님 6명")
        // 시스템 뒤로 → 팝업 3버튼.
        back()
        find(By.text("이 화면을 나가시겠습니까?"))
        find(By.text("나가기")); find(By.text("삭제하고 나가기")); find(By.text("취소"))
        shot("24_resend_exit_popup")
        // [취소] = 시트에 머무름 · 조건 그대로.
        tap(By.text("취소"))
        gone(By.text("이 화면을 나가시겠습니까?"))
        find(res("resend.sheet"))
        assertTrue(find(res("resend.region.경기")).isChecked)
        // 시트 [취소] 도 같은 팝업 → [나가기] = 조건 남기고 닫힘.
        tap(res("resend.cancel"))
        find(By.text("이 화면을 나가시겠습니까?"))
        tap(By.text("나가기"))
        gone(res("resend.sheet"))
        tap(res("boost.resend"))
        find(res("resend.sheet"))
        waitText("resend.preview", "새로 받을 강사님 6명")
        assertTrue(find(res("resend.region.경기")).isChecked)
        shot("25_resend_kept")
        // [삭제하고 나가기] = 조건 버림.
        back()
        tap(By.text("삭제하고 나가기"))
        gone(res("resend.sheet"))
        tap(res("boost.resend"))
        waitText("resend.preview", "넓힐 조건 고르기")
        assertTrue(!find(res("resend.region.경기")).isChecked)
        // 조건이 없으면 팝업 없이 바로 닫힘.
        back()
        gone(res("resend.sheet"))
        assertNull(maybe(By.text("이 화면을 나가시겠습니까?"), 500))
        assertEquals(0, PointsStub.count("POST /quotes/201/resend"))
    }

    @Test fun 다시보내기_조건넓히면_바로셈_연타한번_n명에게보냄_내일다시() {
        open("screen" to "quoteDetail", "balance" to 1_000L)
        waitText("boost.left", "다시 보내기 3번 남음")
        doubleTap(res("boost.resend"))
        find(res("resend.sheet"))
        assertEquals(1, device.findObjects(res("resend.sheet")).size)
        // 요청 지역(서울)은 칩에 없다.
        assertNull(maybe(res("resend.region.서울"), 300))
        tap(res("resend.region.경기"))
        waitText("resend.preview", "새로 받을 강사님 6명")
        waitText("resend.send", "500P로 보내기")
        tap(res("resend.similar"))
        waitText("resend.preview", "새로 받을 강사님 11명")
        tap(res("resend.region.전국"))
        waitText("resend.preview", "새로 받을 강사님 47명")
        shot("19_resend_preview")
        doubleTap(res("resend.send"))
        gone(res("resend.sheet"))
        find(By.text("47명에게 보냄 · 2번 남음"))
        shot("20_resend_sent")
        waitText("boost.resend", "다시 보내기 · 내일 다시")
        waitText("boost.left", "다시 보내기 2번 남음")
        assertEquals(1, PointsStub.count("POST /quotes/201/resend"))
        assertTrue(PointsStub.calls.any { it.startsWith("POST /quotes/201/resend") && it.contains("\"nationwide\":true") && it.contains("\"similarGenres\":true") })
    }

    @Test fun 다시보내기_포인트부족_모으기_이어가기_같은조건시트() {
        open("screen" to "quoteDetail", "balance" to 300L)
        tap(res("boost.resend"))
        tap(res("resend.region.경기"))
        waitText("resend.preview", "새로 받을 강사님 6명")
        tap(res("resend.send"))
        find(res("points.shortSheet"))
        find(By.text("200P 부족"))
        find(has("구인 알림 500P · 보유 300P"))
        shot("21_resend_short")
        tap(res("points.shortCollect"))
        find(res("benefits.goal"))
        scrollTo(res("benefits.claim.comment")); tap(res("benefits.claim.comment"))
        toTop()
        tap(res("benefits.drawGo"))
        find(By.text("110P 당첨"), 4_000)
        tap(res("benefits.drawOk"))
        find(has("이동할까요?"), 6_000)
        tap(By.text("이동"))
        // 같은 조건(경기)으로 시트가 다시 열린다.
        find(res("resend.sheet"))
        waitText("resend.preview", "새로 받을 강사님 6명")
        assertTrue(find(res("resend.region.경기")).isChecked)
        shot("22_resend_sheet_again")
    }

    @Test fun 다시보내기정보_오류_다시시도_시스템뒤로닫힘() {
        open("screen" to "quoteDetail", "balance" to 1_000L, "boostFail" to 1)
        find(By.text("다시 보내기 정보 불러오기 실패"))
        shot("23_boost_error")
        tap(res("boost.retry"))
        find(res("boost.resend"))
        back()
        assertNull(maybe(res("boost.section"), 1_000))
    }
}
