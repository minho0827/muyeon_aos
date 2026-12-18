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
import com.muyeon.app.ui.points.purchase.debug.FakePointBilling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 포인트 구매(인앱 결제) — 가짜 스토어(FakePointBilling) + 가짜 서버(PointsStub).
 *   성공 · 연타 한 번 · 취소 · 스토어 실패 → 다시 시도 · 결제됐는데 서버 확인 실패 → 다시 시도(한 번만 적립) ·
 *   앱 시작 미완료 재전송 · 부족 시트 [포인트 구매] → 충전 → [이동] 하던 견적 그대로 · 스위치 꺼짐 버튼 없음.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/buy_*.png (buy_review = 스토어 심사용)
 */
@RunWith(AndroidJUnit4::class)
class PointPurchaseDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    // ★ 12-18 구매 버튼 · 미완료 재전송은 로그인일 때만 — 로그아웃된 기기에서도 돌게 가짜 토큰(끝나면 지움, 요청은 가짜 서버가 받는다).
    private val fakeToken = "points.stub.token"
    private var putToken = false
    private fun holdForceLogout(hold: Boolean) = runCatching {
        // 가짜 토큰을 진짜 서버(채팅 소켓)가 만료로 돌려보내도 로그아웃하지 않게(디버그 화면 realOpen 과 같은 방법).
        val f = com.muyeon.app.chat.socket.ForceLogout::class.java.getDeclaredField("handled").apply { isAccessible = true }
        (f.get(null) as java.util.concurrent.atomic.AtomicBoolean).set(hold)
    }
    @org.junit.Before fun login() {
        holdForceLogout(true)
        if (com.muyeon.app.utils.TokenManager.getAccessToken(ctx).isNullOrBlank()) {
            com.muyeon.app.utils.TokenManager.saveTokens(ctx, fakeToken, fakeToken); putToken = true
        }
    }
    @org.junit.After fun logout() {
        holdForceLogout(false)
        if (putToken && com.muyeon.app.utils.TokenManager.getAccessToken(ctx) == fakeToken) com.muyeon.app.utils.TokenManager.clearTokens(ctx)
    }

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "buy_$name.png")) }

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
        return o.text ?: o.children.mapNotNull { it.text }.joinToString(" ")
    }
    private fun waitText(tag: String, part: String) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (runCatching { textOf(tag) }.getOrDefault("").contains(part)) return; Thread.sleep(250) }
        shot("text_$tag"); error("$tag 에 '$part' 없음: ${runCatching { textOf(tag) }.getOrNull()}")
    }
    private fun waitUntil(what: String, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { if (cond()) return; Thread.sleep(250) }
        error("$what 안 됨")
    }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) ->
            when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Long -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v) }
        }
        ctx.startActivity(i)
        settle()
    }

    // ───────────────────────── 구매 화면 ─────────────────────────

    @Test fun 상품4개_고르면결제버튼_성공_충전알림_보유숫자_연타한번() {
        open("screen" to "purchase", "balance" to 260L)
        find(res("purchase.product.P1000"))
        waitText("purchase.balance", "260P")
        listOf("P1000" to "1,000P", "P3000" to "3,300P", "P10000" to "11,500P", "P30000" to "36,000P").forEach { (c, pts) ->
            assertTrue(textOf("purchase.product.$c").contains(pts))
        }
        assertTrue(textOf("purchase.product.P3000").contains("+300P"))
        assertTrue(textOf("purchase.product.P3000").contains("3,000원"))
        find(res("purchase.notice"))
        // 고르기 전 = '상품 선택'(못 누름).
        waitText("purchase.pay", "상품 선택")
        assertFalse(find(res("purchase.pay")).isEnabled)
        shot("review") // 스토어 심사용(상품 4개 보이는 세로)
        // 같은 크기 줄.
        val a = find(res("purchase.product.P1000")).visibleBounds; val b = find(res("purchase.product.P30000")).visibleBounds
        assertEquals(a.width(), b.width()); assertEquals(a.height(), b.height())
        tap(res("purchase.product.P3000"))
        waitText("purchase.pay", "3,000원 결제")
        shot("01_selected")
        doubleTap(res("purchase.pay"))
        find(By.text("+3,300P 충전"))
        waitText("purchase.balance", "3,560P")
        shot("02_charged")
        assertEquals(1, FakePointBilling.buys)
        assertEquals(1, PointsStub.count("POST /points/purchase/google"))
        assertEquals(1, FakePointBilling.consumed.size)
        assertTrue(FakePointBilling.owned.isEmpty())
    }

    @Test fun 취소하면_아무일없음() {
        open("screen" to "purchase", "balance" to 260L, "purchaseMode" to "cancel")
        tap(res("purchase.product.P1000"))
        tap(res("purchase.pay"))
        waitText("purchase.pay", "1,000원 결제")
        assertNull(maybe(res("purchase.failed"), 800))
        assertNull(maybe(has("충전"), 500))
        waitText("purchase.balance", "260P")
        assertEquals(0, PointsStub.count("POST /points/purchase/google"))
    }

    @Test fun 스토어실패_오류줄_다시시도() {
        open("screen" to "purchase", "balance" to 0L, "purchaseMode" to "fail")
        tap(res("purchase.product.P10000"))
        tap(res("purchase.pay"))
        waitText("purchase.failed", "결제 실패")
        waitText("purchase.pay", "다시 시도")
        shot("03_store_failed")
        FakePointBilling.mode = "ok"
        tap(res("purchase.pay"))
        find(By.text("+11,500P 충전"))
        waitText("purchase.balance", "11,500P")
        assertNull(maybe(res("purchase.failed"), 500))
    }

    @Test fun 결제됐는데_서버확인실패_다시시도_한번만적립() {
        open("screen" to "purchase", "balance" to 100L, "purchaseFail" to 1)
        tap(res("purchase.product.P1000"))
        tap(res("purchase.pay"))
        waitText("purchase.verifyFailed", "결제 완료 · 충전 확인 실패")
        waitText("purchase.pay", "다시 시도")
        assertEquals(1, FakePointBilling.owned.size) // 소비하지 않고 남겨 둠
        shot("04_verify_failed")
        doubleTap(res("purchase.pay"))
        find(By.text("+1,000P 충전"))
        waitText("purchase.balance", "1,100P")
        assertEquals(1, FakePointBilling.buys) // 결제창은 한 번뿐
        assertEquals(2, PointsStub.count("POST /points/purchase/google"))
        assertTrue(FakePointBilling.owned.isEmpty())
    }

    @Test fun 앱시작_미완료구매_다시보냄_소비() {
        // 지난번 결제는 됐는데 서버 확인 전에 앱이 꺼졌다 → 시작(복귀) 때 다시 보냄.
        open("screen" to "points", "balance" to 50L, "purchaseOwned" to "P3000", "resend" to true)
        waitUntil("미완료 구매 소비") { FakePointBilling.consumed.contains("tok-owned-P3000") }
        assertEquals(1, PointsStub.count("POST /points/purchase/google"))
        // 구매 화면을 열어도 두 번 적립하지 않는다.
        tap(res("points.buy"))
        waitText("purchase.balance", "3,350P")
        shot("05_resent_balance")
        assertEquals(1, PointsStub.count("POST /points/purchase/google"))
        back()
        find(res("points.buy"))
    }

    @Test fun 포인트화면_구매버튼_다녀오면_보유숫자다시받음_스위치꺼지면없음() {
        open("screen" to "points", "balance" to 50L)
        tap(res("points.buy"))
        tap(res("purchase.product.P1000"))
        tap(res("purchase.pay"))
        find(By.text("+1,000P 충전"))
        back()
        find(res("points.buy"))
        find(has("1,050P"))
        open("screen" to "points", "balance" to 50L, "purchase" to false)
        find(has("50P"))
        assertNull(maybe(res("points.buy"), 1_500))
    }

    // ───────────────────────── 부족 시트 → 구매 → 이어 가기 ─────────────────────────

    @Test fun 부족시트_포인트구매_충전_이동_쓰던견적그대로() {
        open("screen" to "quote", "balance" to 50L)
        find(By.text("발레 제안 보내기"))
        writeQuote("주말 오전 가능합니다 · 구매 시험 메시지")
        send()
        find(res("points.shortSheet"))
        find(res("points.shortBuy"))
        shot("06_short_sheet_buy")
        doubleTap(res("points.shortBuy"))
        find(res("purchase.product.P1000"))
        // 뒤로 = 견적 그대로.
        back()
        find(has("구매 시험 메시지"))
        send()
        tap(res("points.shortBuy"))
        tap(res("purchase.product.P1000"))
        tap(res("purchase.pay"))
        find(By.text("진행 중이던 견적서로 이동할까요?"), 8_000)
        find(By.text("견적 보내기 200P · 보유 1,050P"))
        shot("07_continue_popup")
        tap(By.text("이동"))
        find(By.text("제안 보내기"))
        find(has("구매 시험 메시지"))
        assertNull(maybe(res("purchase.product.P1000"), 800))
        send()
        gone(has("구매 시험 메시지"))
    }

    @Test fun 부족시트_구매스위치꺼짐_글자버튼없음() {
        open("screen" to "quote", "balance" to 50L, "purchase" to false)
        find(By.text("발레 제안 보내기"))
        writeQuote("스위치 꺼짐 시험")
        send()
        find(res("points.shortSheet"))
        find(res("points.shortCollect"))
        assertNull(maybe(res("points.shortBuy"), 1_000))
    }

    // ───────────────────────── ★ 12-18 3안 구매 띠 · 시트 테두리 버튼 ─────────────────────────

    @Test fun 띠3안_혜택_포인트화면_시트버튼_최대20퍼센트() {
        val out = java.io.File(ctx.getExternalFilesDir(null), "buy3"); out.mkdirs()
        fun shot3(n: String) { device.takeScreenshot(java.io.File(out, "$n.png")) }
        open("screen" to "benefits", "balance" to 1_200L)
        find(res("points.buy"))
        waitText("points.buySub", "최대 20% 더 · 1,000원부터")
        assertEquals("포인트 충전", textOf("points.buyTitle"))
        find(By.text("구매"))
        shot3("01_benefits")
        tap(res("points.buy"))
        find(res("purchase.product.P1000"))
        open("screen" to "points", "balance" to 1_200L)
        waitText("points.buySub", "최대 20% 더 · 1,000원부터")
        shot3("02_points")
        open("screen" to "quote", "balance" to 50L)
        find(By.text("발레 제안 보내기"))
        writeQuote("띠 3안 시험")
        send()
        find(res("points.shortSheet"))
        find(has("포인트 구매 · 최대 20% 더"))
        Thread.sleep(800) // 시트 올라오는 움직임 끝
        shot3("03_sheet")
        val c = find(res("points.shortCollect")).visibleBounds; val b = find(res("points.shortBuy")).visibleBounds
        // 높이는 둘 다 48dp 고정(코드) — 시트 아래 끝이 화면 안쪽 영역에 잘려 보이는 높이는 다를 수 있어 너비 · 위아래 순서만 본다.
        assertEquals(c.width(), b.width()); assertTrue(b.top > c.bottom)
        tap(res("points.shortBuy"))
        find(res("purchase.product.P1000"))
    }

    private fun writeQuote(msg: String) {
        tap(By.text("60분"))
        repeat(3) {
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), 25)
            Thread.sleep(300)
        }
        fresh()
        val box = device.findObjects(By.clazz("android.widget.EditText")).lastOrNull() ?: error("메시지 칸 없음")
        box.click(); settle()
        box.text = msg
        settle()
        device.pressBack()
        settle()
    }

    private fun send() {
        tap(By.text("제안 보내기"))
        maybe(By.text("그대로 보내기"), 2_000)?.click()?.also { settle() }
        val confirm = maybe(By.text("제안을 보내시겠습니까?"), 3_000)
        if (confirm != null) {
            fresh()
            device.findObjects(By.text("제안 보내기")).maxByOrNull { it.visibleBounds.top }?.click()
            settle()
        }
    }
}
