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

/** ★ 2026-12-25 자라는 비트(2안) — 가짜 서버로 진짜 화면. 캡처: files/grow_aos_*.png */
@RunWith(AndroidJUnit4::class)
class BeetGrowDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "grow_aos_$name.png")) }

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

    private fun openGrow(form: String, waters: Int = 0, vararg more: Pair<String, Any>) { open("screen" to "benefits", "grow" to form, "growWaters" to waters, *more); scrollTo(res("beet.water")) }
    /** 카드 맨 위(도감)가 보이게 조금 되돌린다. */
    private fun cardTop() { repeat(3) { if (device.hasObject(res("beet.dex.open"))) return; device.swipe(device.displayWidth / 2, device.displayHeight / 2, device.displayWidth / 2, device.displayHeight * 2 / 3, 40); Thread.sleep(300) } }
    private fun hello(part: String) { find(res("beet.evolve")); find(res("beet.evolve.ok")); waitText("beet.evolve.hello", part) }

    @Test fun 알_물주고_깨우면_비트가_이름을_부른다() {
        openGrow("EGG", 2); cardTop()
        waitText("beet.name", "알 비트"); waitText("beet.sub", "물 1번 더 주면 깨어나요"); waitText("beet.dex.open", "도감 1/14")
        assertNull(device.findObject(res("beet.grow")))
        shot("01_egg")
        find(res("beet.pet")).click()
        scrollTo(res("beet.water")); doubleTap(res("beet.water"))
        assertEquals(1, PointsStub.count("POST /benefits/beet/water"))
        waitText("beet.sub", "알이 깨어나려고 해요"); waitText("beet.water", "물 주기 완료")
        scrollTo(res("beet.grow")); waitText("beet.grow", "알 깨우기")
        shot("02_egg_ready")
        doubleTap(res("beet.grow"))
        hello("앞으로 봄이님을 돌봐 줄 비트예요")
        shot("03_hello_drop")
        assertEquals(1, PointsStub.count("POST /benefits/beet/evolve"))
        tap(res("beet.evolve.ok")); gone(res("beet.evolve"))
        waitText("beet.name", "방울 비트"); waitText("beet.sub", "물 5번 더 주면 길을 골라요"); cardTop(); waitText("beet.dex.open", "도감 2/14")
        shot("04_drop")
    }

    @Test fun 방울_길고르기_나중에_그리고_라벤더() {
        openGrow("DROP", 5)
        scrollTo(res("beet.grow")); waitText("beet.grow", "어떤 비트로 키울까요?")
        tap(res("beet.grow")); find(res("beet.path.sheet")); Thread.sleep(800); shot("05_paths")
        tap(res("beet.path.later")); gone(res("beet.path.sheet"))
        assertEquals(0, PointsStub.count("POST /benefits/beet/evolve"))
        tap(res("beet.grow")); tap(res("beet.path.LAVENDER"))
        waitText("beet.path.name", "라벤더 비트"); Thread.sleep(500); shot("06_paths_lavender")
        doubleTap(res("beet.path.confirm"))
        hello("봄이님이 골라 준 라벤더 비트예요."); shot("07_hello_beat")
        assertEquals(1, PointsStub.count("POST /benefits/beet/evolve"))
        tap(res("beet.evolve.ok")); waitText("beet.name", "라벤더 비트"); shot("08_lavender")
    }

    @Test fun 정령에서_수호신_그리고_새알() {
        openGrow("SKY_SPIRIT", 7, "growOwner" to "")
        shot("09_spirit")
        scrollTo(res("beet.grow")); waitText("beet.grow", "수호신으로 키우기")
        tap(res("beet.grow")); hello("이제 회원님을 지켜 줄 수호신이에요"); shot("10_hello_guardian")
        back(); gone(res("beet.evolve"))
        waitText("beet.name", "스카이 수호신"); waitText("beet.sub", "다 자랐어요"); shot("11_guardian")
        scrollTo(res("beet.grow")); waitText("beet.grow", "새 알 받기"); tap(res("beet.grow"))
        waitText("beet.name", "알 비트")
    }

    @Test fun 도감() {
        openGrow("MINT_BEAT", 1); cardTop()
        tap(res("beet.dex.open")); waitText("beet.dex.title", "비트 도감 3/14"); Thread.sleep(800); shot("12_dex")
        repeat(3) { if (!device.hasObject(By.text("민트레몬 비트"))) { device.swipe(device.displayWidth / 2, device.displayHeight * 2 / 3, device.displayWidth / 2, device.displayHeight / 3, 40); Thread.sleep(400) } }
        find(By.text("민트레몬 비트")); shot("15_dex_mint")
        tap(res("beet.dex.close")); gone(res("beet.dex.sheet"))
        tap(res("beet.dex.open")); find(res("beet.dex.sheet")); back(); gone(res("beet.dex.sheet"))
    }

    @Test fun 자라기_실패하면_장면없이_다시_누를수있다() {
        openGrow("PEACH_BEAT", 7, "growFail" to 1)
        scrollTo(res("beet.grow")); tap(res("beet.grow"))
        assertNull(maybe(res("beet.evolve"), 1_500))
        waitText("beet.name", "피치 비트")
        tap(res("beet.grow")); hello("봄이님 덕분에 정령이 됐어요."); shot("13_hello_spirit")
    }

    @Test fun 간식과_수확() {
        openGrow("PEACH_BEAT", 2)
        tap(res("beet.water")); tap(res("beet.snack"))
        waitText("beet.fruit", "수확할 수 있어요"); waitText("beet.harvest", "수확하고 300P 받기"); shot("14_harvest")
        tap(res("beet.harvest")); waitText("beet.fruit", "7칸 남음")
        assertEquals("3/7", find(res("beet.waters")).contentDescription)
    }

    @Test fun 성장_꺼짐이면_예전_카드() {
        open("screen" to "benefits"); scrollTo(res("beet.water")); find(res("beet.stage")); assertNull(device.findObject(res("beet.pet")))
    }
}
