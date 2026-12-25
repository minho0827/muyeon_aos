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
 * ★ 2026-12-17 포인트 계속 모으기 A안 — 운영 서버 없이(디버그 PointsDebugActivity + 가짜 서버 EarnLoopStub, 스위치 켜짐) 진짜 화면으로.
 *   혜택(줍기 → 결과 → 알림 받기 · 비트 물 → 영양제 → 수확 · 본인 인증 전 · 스위치 꺼짐 · 미션 줄 이동) ·
 *   무용 질문(목록 칩 · 밀기 · 빈 화면 · 오류 → 다시 시도 · 꺼짐 · 상세 채택 · 신고 · 질문 쓰기 나가기 팝업 3버튼 · 10줄 넘는 글 · 짧은 답변 적립 없음) ·
 *   내 레슨 홍보(목록 · 복사하고 공유 · 빈 화면) · 보낸 견적 성과 칩(켜짐 · 꺼짐).
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/earn_aos_*.png
 */
@RunWith(AndroidJUnit4::class)
class EarnLoopDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "earn_aos_$name.png")) }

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
    /** 팝업 버튼 — 같은 글자가 뒤 화면에도 있을 때, 팝업 제목 아래에서 가장 가까운 것. */
    private fun tapDialog(title: String, button: String) {
        val t = find(By.text(title)).visibleBounds
        val b = device.findObjects(By.text(button)).filter { it.visibleBounds.top > t.bottom }.minByOrNull { it.visibleBounds.top - t.bottom } ?: error("팝업 $button 없음")
        b.click(); settle()
    }
    private fun toTop() {
        repeat(6) { device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.85).toInt(), 15); Thread.sleep(250) }
        settle()
    }
    private fun type(tag: String, text: String) { find(res(tag)).text = text; settle() }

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

    // ───────────────────────── 혜택: 줍기 · 비트 ─────────────────────────

    @Test fun 줍기_연타해도_한번_결과시트_알림받기() {
        open("screen" to "benefits", "balance" to 1_000L)
        find(res("benefits.pickup"))
        waitText("pickup.title", "떨어진 포인트 6P")
        waitText("pickup.sub", "미션 보너스 +2P")
        shot("01_benefits_on")
        doubleTap(res("pickup.go"))
        find(res("pickup.sheet"))
        waitText("pickup.result", "6P + 2P 받음")
        assertEquals(1, PointsStub.count("POST /benefits/pickup "))
        shot("02_pickup_result")
        tap(res("pickup.ok"))
        gone(res("pickup.sheet"))
        waitText("pickup.next", "내일 7P · 최대 10P")
        waitText("pickup.sub", "오늘 줍기 완료 · 내일 7P")
        assertNull(maybe(res("pickup.go"), 500))
        shot("03_pickup_remind")
        tap(res("pickup.remindOn"))
        find(By.text("알림 켜짐"))
        gone(res("pickup.remindOn"))
        assertEquals(1, PointsStub.count("POST /benefits/pickup/reminder"))
        assertTrue(PointsStub.calls.any { it.startsWith("POST /benefits/pickup/reminder") && it.contains("\"on\":true") })
    }

    @Test fun 줍기_직접올게요_서버안부름() {
        open("screen" to "benefits")
        tap(res("pickup.go"))
        tap(res("pickup.ok"))
        tap(res("pickup.remindSkip"))
        gone(res("pickup.remindSkip"))
        assertEquals(0, PointsStub.count("POST /benefits/pickup/reminder"))
    }

    @Test fun 줍기알림_동의없음_서버응답_알림모두켜기로바뀜() {
        open("screen" to "benefits", "consent" to false)
        tap(res("pickup.go")); tap(res("pickup.ok"))
        tap(res("pickup.remindOn"))
        // 시트 자리 그대로 · [알림 받기] → "광고 알림 수신 동의 필요" + [알림 모두 켜기](직접 올게요와 같은 크기).
        find(res("pickup.consent"))
        gone(res("pickup.remindOn"))
        assertEquals("알림 모두 켜기", textOf("pickup.allOn"))
        val a = find(res("pickup.allOn")).visibleBounds; val b = find(res("pickup.remindSkip")).visibleBounds
        // weight(1f) 두 칸 — 픽셀 반올림 1px 차이는 같은 크기.
        assertTrue(kotlin.math.abs(a.width() - b.width()) <= 1); assertEquals(a.height(), b.height())
        shot("24_pickup_consent")
        allOnAndCheck()
    }

    @Test fun 줍기알림_처음부터_동의없음_알림모두켜기() {
        open("screen" to "benefits", "consentView" to false)
        tap(res("pickup.go")); tap(res("pickup.ok"))
        find(res("pickup.consent")); find(res("pickup.allOn"))
        assertNull(device.findObject(res("pickup.remindOn")))
        assertEquals(0, PointsStub.count("POST /benefits/pickup/reminder"))
        allOnAndCheck()
    }

    /** ★ 12-18 [알림 모두 켜기] — 화면 이동 없이 agreeAll 한 번 · 줄 닫힘 · 토스트에 동의 날짜(KST). 권한 창이 뜨면 허용. */
    private fun allOnAndCheck() {
        val ask = android.os.Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        tap(res("pickup.allOn"))
        if (ask) find(By.res("com.android.permissioncontroller:id/permission_allow_button")).click()
        find(By.text("알림 켜짐 · 광고 알림 수신 동의 2026.12.18"))
        shot("25_pickup_all_on")
        gone(res("pickup.allOn"))
        assertNull(device.findObject(res("debug.target.path")))
        assertEquals(1, PointsStub.calls.count { it.startsWith("POST /benefits/pickup/reminder") && it.contains("\"agreeAll\":true") })
    }

    @Test fun 비트_물_영양제_수확_자람() {
        open("screen" to "benefits", "balance" to 1_000L)
        scrollTo(res("beet.water"))
        waitText("beet.stage", "새싹 3단계 · 수확까지 2칸")
        assertEquals("5/7", find(res("beet.cells")).contentDescription)
        shot("04_beet_before")
        doubleTap(res("beet.water"))
        waitText("beet.stage", "수확까지 1칸")
        assertEquals(1, PointsStub.count("POST /benefits/beet/water"))
        waitText("beet.water", "물 주기 완료")
        tap(res("beet.nutrient"))
        find(res("beet.harvest"))
        waitText("beet.harvest", "수확 300P")
        waitText("beet.stage", "새싹 3단계 · 수확 가능")
        shot("05_beet_ready")
        tap(res("beet.harvest"))
        waitText("beet.stage", "새싹 4단계 · 수확까지 7칸")
        assertEquals("0/7", find(res("beet.cells")).contentDescription)
        assertEquals(1, PointsStub.count("POST /benefits/beet/harvest"))
        find(has("300P"), 3_000)
        shot("06_beet_harvested")
    }

    @Test fun 비트_본인인증전_버튼막힘() {
        open("screen" to "benefits", "identity" to true)
        scrollTo(res("beet.water"))
        waitText("beet.caption", "본인 인증 후 이용")
        tap(res("beet.water"))
        assertEquals(0, PointsStub.count("POST /benefits/beet/water"))
        shot("07_beet_identity")
    }

    @Test fun 스위치꺼짐_새칸_새줄_없음() {
        open("screen" to "benefits", "earn" to false)
        find(res("benefits.attendanceCard"))
        assertNull(maybe(res("benefits.pickup"), 800))
        assertNull(device.findObject(res("benefits.beet")))
        shot("08_switch_off")
        scrollTo(res("benefits.mission.share_visit"))
        assertNull(device.findObject(res("benefits.mission.qna_adopted")))
        assertNull(device.findObject(res("benefits.mission.promo_visit")))
        assertNull(device.findObject(res("benefits.beet")))
    }

    @Test fun 미션줄_무용질문_레슨홍보_견적성과_이동() {
        open("screen" to "benefits")
        scrollTo(res("benefits.go.qna_adopted")); tap(res("benefits.go.qna_adopted"))
        waitText("debug.target.path", "/benefits/qna")
        back(); toTop()
        scrollTo(res("benefits.go.promo_visit")); tap(res("benefits.go.promo_visit"))
        waitText("debug.target.path", "/benefits/promo")
        back()
        toTop()
        scrollTo(res("benefits.go.quote_booked")); tap(res("benefits.go.quote_booked"))
        waitText("debug.target.path", "/myQuotes?tab=sent")
        back()
        // 켜지면 '링크 공유' 줄 대신 '내 레슨 홍보'.
        assertNull(device.findObject(res("benefits.mission.share_visit")))
    }

    // ───────────────────────── 무용 질문 ─────────────────────────

    @Test fun 무용질문_칩_밀기_상세_채택_신고_뒤로() {
        open("screen" to "qna")
        find(res("qna.row.101")); find(res("qna.row.104"))
        shot("09_qna_list")
        tap(res("chip_adopted"))
        find(res("qna.row.103"))
        assertNull(maybe(res("qna.row.101"), 500))
        // 왼쪽으로 밀면 다음 칸(내 질문) — 칩도 같이.
        device.swipe((device.displayWidth * 0.85).toInt(), device.displayHeight / 2, (device.displayWidth * 0.1).toInt(), device.displayHeight / 2, 20)
        settle()
        find(res("qna.row.101"))
        assertNull(maybe(res("qna.row.103"), 500))
        tap(res("chip_all"))
        tap(res("qna.row.101"))
        find(res("qna.detail"))
        find(res("qna.lesson.201"))
        assertNull(device.findObject(res("qna.lesson.202")))
        shot("10_qna_detail")
        doubleTap(res("qna.adopt.201"))
        find(By.text("채택 뒤에는 바꿀 수 없음"))
        tapDialog("이 답변 채택", "채택")
        find(has("채택 완료 · 답변자 50P"))
        find(res("qna.adopted.201"))
        assertEquals(1, PointsStub.count("POST /dance-qna/questions/101/adopt"))
        assertNull(maybe(res("qna.adopt.202"), 500))
        shot("11_qna_adopted")
        tap(res("qna.aReport.202"))
        tap(By.text("스팸/광고"))
        tap(By.text("신고하기"))
        find(has("신고 완료"))
        assertEquals(1, PointsStub.count("POST /dance-qna/report"))
        // 뒤로 → 목록(바뀜 → 칸 다시 받음, 101 은 채택 완료).
        back()
        find(res("qna.list"))
        find(res("qna.row.101"))
        find(has("채택 완료"))
    }

    @Test fun 채택_0P_미리안내_토스트() {
        // 강사·무용수 아닌 답변 → 팝업에서 미리 0P 안내 → 토스트도 0P 까닭.
        open("screen" to "qna")
        tap(res("qna.row.101"))
        tap(res("qna.adopt.202"))
        find(By.text("강사 · 무용수 답변이 아니라 0P"))
        shot("25_qna_adopt_role_ask")
        tapDialog("이 답변 채택", "채택")
        find(has("채택 완료 · 강사 · 무용수 답변이 아니라 0P"))
        // 본인 인증 전 질문자.
        open("screen" to "qna", "askerVerified" to false)
        tap(res("qna.row.101"))
        tap(res("qna.adopt.201"))
        find(By.text("본인 인증 전이라 답변한 분께 0P"))
        tapDialog("이 답변 채택", "채택")
        find(has("채택 완료 · 본인 인증 전이라 0P"))
        shot("26_qna_adopt_unverified")
    }

    @Test fun 답변쓰기_강사무용수아님_0P안내() {
        open("screen" to "qna", "answerRole" to true)
        tap(res("qna.row.102"))
        tap(res("qna.answerWrite"))
        type("qna.fBody", "바 순서는 플리에 · 탄듀 · 제테 · 롱드잠 · 퐁듀 · 프라페 · 아다지오 · 그랑바뜨망 순서로 진행합니다.")
        tap(res("qna.submit"))
        find(By.text("강사 · 무용수 답변이 아니라 채택돼도 0P"))
        shot("27_qna_answer_role")
    }

    @Test fun 미션_견적성과_한카드() {
        open("screen" to "benefits")
        val card = scrollTo(res("benefits.quoteCard"))
        assertTrue(card.hasObject(By.text("견적 성과 돌려받기")))
        assertTrue(card.hasObject(res("benefits.mission.quote_reply")))
        assertTrue(card.hasObject(res("benefits.mission.quote_booked")))
        assertTrue(card.hasObject(has("견적 예약 확정")))
        // 서버 부제 그대로.
        assertTrue(card.hasObject(By.text("예약금 결제 7일 뒤")))
        shot("28_quote_card")
    }

    @Test fun 무용질문_빈화면_오류다시시도_꺼짐() {
        open("screen" to "qna", "qna" to "empty")
        find(By.text("질문 없음"))
        shot("12_qna_empty")
        open("screen" to "qna", "qna" to "error", "qnaFail" to 1)
        find(res("points.error"))
        shot("13_qna_error")
        tap(By.text("다시 시도"))
        find(res("qna.row.101"))
        open("screen" to "qna", "qna" to "off")
        find(By.text("지금 운영하지 않는 기능"))
        assertNull(device.findObject(res("qna.write")))
    }

    @Test fun 질문쓰기_나가기팝업_3버튼_임시저장_올리기() {
        open("screen" to "qna")
        tap(res("qna.write"))
        find(res("qna.writeQ"))
        type("qna.fTitle", "포인트 시험 질문")
        val long = (1..12).joinToString("\n") { "$it 번째 줄 · 발레 바 순서가 궁금합니다" }
        type("qna.fBody", long)
        tap(res("chip_MODERN"))
        shot("14_qna_write_long")
        // 취소 → 그대로.
        back()
        find(By.text("이 화면을 나가시겠습니까?"))
        shot("15_qna_exit_popup")
        tap(By.text("취소"))
        find(res("qna.writeQ")); waitText("qna.fTitle", "포인트 시험 질문")
        // 나가기 → 목록, 다시 들어오면 임시 저장 그대로.
        back(); tap(By.text("나가기"))
        find(res("qna.list"))
        tap(res("qna.write"))
        waitText("qna.fTitle", "포인트 시험 질문")
        waitText("qna.fBody", "12 번째 줄")
        // 삭제하고 나가기 → 다시 들어오면 빈 칸.
        back(); tap(By.text("삭제하고 나가기"))
        find(res("qna.list"))
        tap(res("qna.write"))
        assertEquals("", find(res("qna.fTitle")).text.orEmpty())
        // 비어 있으면 팝업 없이 나간다.
        back()
        find(res("qna.list"))
        // 올리기 → 목록 맨 위에 새 질문.
        tap(res("qna.write"))
        type("qna.fTitle", "새 질문 올리기")
        type("qna.fBody", "현대무용 입시 작품은 몇 분짜리를 준비하나요?")
        doubleTap(res("qna.submit"))
        find(res("qna.list"))
        find(res("qna.row.150"))
        assertEquals(1, PointsStub.count("POST /dance-qna/questions "))
        assertTrue(PointsStub.calls.any { it.startsWith("POST /dance-qna/questions ") && it.contains("\"genre\"").not() })
        shot("16_qna_posted")
    }

    @Test fun 답변쓰기_짧은답변_적립없음_안내() {
        open("screen" to "qna")
        tap(res("qna.row.102"))
        tap(res("qna.answerWrite"))
        find(res("qna.writeA"))
        find(res("qna.answerTip"))
        type("qna.fBody", "무릎 조심하세요")
        tap(res("qna.submit"))
        find(By.text("30자 미만 · 채택돼도 적립 없음"))
        shot("17_qna_answer_short")
        tap(By.text("확인"))
        find(res("qna.detail"))
        find(has("무릎 조심하세요"))
        assertNull(maybe(res("qna.answerWrite"), 800))
        shot("18_qna_answered")
    }

    @Test fun 상세_10줄넘는_질문() {
        open("screen" to "qna")
        tap(res("qna.row.104"))
        waitText("qna.qBody", "12 번째 줄")
        scrollTo(res("qna.noAnswers"))
        // 마감 질문 — 답변 쓰기 없음.
        assertNull(maybe(res("qna.answerWrite"), 500))
        shot("19_qna_long_closed")
    }

    // ───────────────────────── 내 레슨 홍보 · 견적 성과 ─────────────────────────

    @Test fun 레슨홍보_목록_복사하고공유() {
        open("screen" to "promo")
        find(res("promo.header"))
        waitText("promo.today", "오늘 1/2명")
        find(has("들어온 분이 레슨 요청하면 +200P"))
        find(res("promo.card.501")); find(has("#성인발레"))
        shot("20_promo_list")
        tap(res("promo.share.501"))
        // 시스템 공유 창.
        // 시스템 공유 창(앱 밖 창)이 떴다.
        val end = System.currentTimeMillis() + 5_000
        while (device.currentPackageName == ctx.packageName && System.currentTimeMillis() < end) Thread.sleep(250)
        assertTrue(device.currentPackageName != ctx.packageName)
        shot("21_promo_share")
        back()
        open("screen" to "promo", "promoLessons" to 0)
        find(By.text("공개 중인 레슨 없음"))
        find(By.text("레슨 만들기"))
        shot("22_promo_empty")
    }

    @Test fun 보낸견적_성과칩_켜짐_꺼짐() {
        open("screen" to "sentQuotes")
        waitText("outcome.reply.901", "답장 +100P 돌려받음")
        waitText("outcome.booked.901", "예약 확정 100P 확인 중")
        waitText("outcome.reply.902", "답장 100P 받기 가능")
        assertNull(device.findObject(res("outcome.903")))
        shot("23_sent_quotes_outcome")
        open("screen" to "sentQuotes", "earn" to false)
        find(has("서울 마포구"))
        assertNull(maybe(res("outcome.901"), 1_500))
    }
}
