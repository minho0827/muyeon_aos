package com.muyeon.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.benefits.debug.PointsDebugActivity
import com.muyeon.app.ui.benefits.debug.PointsStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** ★ 2026-12-25 비트 키우기 — 가짜 서버로 진짜 화면. 캡처: files/grow_aos_*.png */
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

    @Before fun quiet() { Configurator.getInstance().waitForIdleTimeout = 400 }

    private fun openGrow(form: String, waters: Int = 0, vararg more: Pair<String, Any>) { open("screen" to "benefits", "grow" to form, "growWaters" to waters, *more); show("beet.title") }
    /** [tag] 이 화면 위쪽에 오도록 — 카드가 한눈에 들어오게. */
    private fun show(tag: String, at: Double = .16) {
        scrollTo(res(tag))
        repeat(6) {
            val gap = find(res(tag)).visibleBounds.top - (device.displayHeight * at).toInt()
            if (gap < 60) return
            val from = (device.displayHeight * .8).toInt(); device.swipe(40, from, 40, from - minOf(gap, device.displayHeight / 2), 60); Thread.sleep(500); fresh()
        }
    }
    private fun act(tag: String) { scrollTo(res(tag)); tap(res(tag)) }
    private fun said(part: String) { find(has(part), 4_000) }
    /** 장면이 끝나 버튼이 나올 때까지. */
    private fun ended(scene: String) { find(res(scene)); find(res("beet.scene.ok"), 12_000) }
    private fun frames(name: String, vararg at: Long) { val t0 = System.currentTimeMillis(); at.forEach { ms -> Thread.sleep(maxOf(0, t0 + ms - System.currentTimeMillis())); shot("${name}_$ms") } }
    private fun imeShown() = device.executeShellCommand("dumpsys input_method").contains("mInputShown=true")

    @Test fun 카드_01단계마다() {
        for ((form, w) in listOf("EGG" to 1, "DROP" to 2, "PEACH_BEAT" to 3, "SKY_MATE" to 4, "LAVENDER_MATE" to 5, "MINT_MASTER" to 2)) {
            openGrow(form, w, "growFeels" to 3); find(res("beet.pet")); shot("01_card_$form")
        }
        for (path in listOf("PEACH", "SKY", "LAVENDER", "MINT")) { openGrow("${path}_MASTER", 1, "growFeels" to 8, "growName" to "몽글이"); waitText("beet.name", "몽글이"); waitText("beet.sub", "모두 배웠어요"); shot("01_all_$path") }
    }

    @Test fun 카드_02자랄_수_있을_때() {
        for ((form, w, label) in listOf(Triple("EGG", 4, "알 깨우기"), Triple("DROP", 10, "어떤 비트로"), Triple("SKY_BEAT", 20, "메이트"), Triple("SKY_MATE", 30, "마스터"), Triple("SKY_MASTER", 10, "감정"))) {
            openGrow(form, w, "growFeels" to 3); find(res("beet.grow")); find(has(label)); shot("02_ready_$form")
        }
    }

    @Test fun 카드_03하트_세_경우와_간식() {
        openGrow("PEACH_BEAT", 2, "growCells" to 7); waitText("beet.hearts.note", "다 모았어요"); shot("03_hearts_full")
        doubleTap(res("beet.harvest")); Thread.sleep(1_500); assertEquals(1, PointsStub.count("POST /benefits/beet/harvest")); waitText("beet.hearts.note", "7칸 남음")
        for ((block, note) in listOf("week_cap" to "다음 주", "month_cap" to "다음 달")) {
            openGrow("PEACH_BEAT", 2, "growCells" to 7, "growBlock" to block); waitText("beet.hearts.note", note); assertNull(maybe(res("beet.harvest"), 600)); shot("03_hearts_$block")
            act("beet.snack"); assertEquals("다 차도 간식은 준다", 1, PointsStub.count("POST /benefits/beet/nutrient"))
        }
        openGrow("PEACH_BEAT", 2, "growSnacks" to ""); scrollTo(res("beet.snack.buy")); assertNull(device.findObject(res("beet.snack"))); shot("03_snack_none"); tap(res("beet.snack.buy")); find(res("beet.store")); back()
    }

    @Test fun 간식주기_여러_번과_하트_케이크() {
        openGrow("LAVENDER_BEAT", 2, "growSnacks" to "jelly=3,pudding=1,cake=2", "growCells" to 0)
        assertNull("물 주기는 없다", device.findObject(res("beet.water"))); tap(res("beet.snack")); find(res("beet.feed.sheet")); Thread.sleep(500); waitText("beet.feed.cake.power", "하트 7칸"); shot("05_feed")
        back(); gone(res("beet.feed.sheet")); assertEquals(0, PointsStub.count("POST /benefits/beet/nutrient"))
        repeat(2) { n -> tap(res("beet.snack")); tap(res("beet.feed.jelly")); Thread.sleep(2_500); waitText("beet.hearts.note", "${6 - n}칸 남음") }
        tap(res("beet.snack")); find(res("beet.feed.cake")).click(); frames("05_cake", 500, 900, 1_300, 1_900); settle(); waitText("beet.hearts.note", "다 모았어요"); find(res("beet.harvest")); shot("05_cake_full")
        assertEquals(3, PointsStub.count("POST /benefits/beet/nutrient"))
    }

    @Test fun 간식주기_답이_끊기면_같은_번호로() {
        openGrow("PEACH_BEAT", 2, "growSnacks" to "jelly=1", "growCells" to 2, "growLost" to true); tap(res("beet.snack")); Thread.sleep(1_500); shot("05_lost"); tap(res("beet.snack")); Thread.sleep(2_000)
        val sent = PointsStub.calls.filter { it.startsWith("POST /benefits/beet/nutrient") }; assertEquals(2, sent.size); assertEquals(sent[0], sent[1]); waitText("beet.hearts.note", "4칸 남음"); find(res("beet.snack.buy")); shot("05_lost_after")
    }

    @Test fun 간식사기() {
        openGrow("PEACH_BEAT", 2, "balance" to 1_000L, "growBuy" to "lost"); tap(res("beet.snack.buy")); find(res("beet.packs")); Thread.sleep(500); shot("14_store"); doubleTap(res("beet.pack.2.buy")); find(res("beet.buy.sheet")); Thread.sleep(500); waitText("beet.buy.mine", "1,000P"); shot("14_buy")
        tap(res("beet.buy.go")); Thread.sleep(800); find(res("beet.buy.sheet")); shot("14_buy_lost"); doubleTap(res("beet.buy.go")); gone(res("beet.buy.sheet")); shot("14_bought"); waitText("beet.bag.total", "8개")
        val sent = PointsStub.calls.filter { it.startsWith("POST /benefits/beet/snacks/buy") }; assertEquals(2, sent.size); assertEquals("같은 주문", sent[0], sent[1]); assertEquals(550L, PointsStub.currentBalance()); back(); waitText("beet.snack", "8개"); shot("14_card_after")
        openGrow("PEACH_BEAT", 2, "balance" to 1_000L, "growBuy" to "changed"); tap(res("beet.snack.buy")); tap(res("beet.pack.2.buy")); tap(res("beet.buy.go")); gone(res("beet.buy.sheet")); shot("14_changed"); find(has("451P"))
        openGrow("PEACH_BEAT", 2, "balance" to 50L); tap(res("beet.snack.buy")); tap(res("beet.pack.3.buy")); tap(res("beet.buy.go")); find(res("points.shortSheet")); Thread.sleep(500); shot("14_short"); back()
        openGrow("PEACH_BEAT", 2, "growBuy" to "none"); tap(res("beet.snack.buy")); find(res("beet.goods")); assertNull(device.findObject(res("beet.packs"))); shot("14_no_packs")
    }

    @Test fun 간식_친구_초대() {
        openGrow("PEACH_BEAT", 2); tap(res("beet.snack.buy")); find(res("beet.store.content")); doubleTap(scrollButton("초대하기")); find(res("snackInvite.content")); waitText("snackInvite.next", "1/2명"); waitText("snackInvite.cakes", "1개"); waitText("snackInvite.month", "3/10명"); shot("15_invite"); swipeUp(); shot("15_invite_down")
        doubleTap(res("snackInvite.share")); Thread.sleep(1_500); shot("15_share"); device.pressBack(); find(res("snackInvite.content")); Thread.sleep(500); tap(res("snackInvite.copy")); shot("15_copied"); back(); find(res("beet.store.content"))
        for (kind in listOf("empty", "off", "error")) { openGrow("PEACH_BEAT", 2, "growInvite" to kind); tap(res("beet.snack.buy")); tap(scrollButton("초대하기")); find(res("snackInvite")); Thread.sleep(900); shot("15_invite_$kind"); if (kind != "empty") assertNull(device.findObject(res("snackInvite.share"))) }
        tap(By.text("다시 시도")); find(res("snackInvite.content"))
    }
    private fun scrollButton(text: String): BySelector = By.text(text).also { scrollTo(it) }

    private fun evolve(form: String, waters: Int, name: String, vararg more: Pair<String, Any>) {
        openGrow(form, waters, *more); val b = find(res("beet.grow")).visibleCenter
        device.click(b.x, b.y); device.click(b.x, b.y); frames("06_$name", 500, 1_000, 1_500, 2_000, 2_400, 3_000)
        ended("beet.evolve"); Thread.sleep(600); shot("06_${name}_end"); assertEquals(1, PointsStub.count("POST /benefits/beet/evolve"))
    }

    @Test fun 진화_1알() { evolve("EGG", 4, "egg"); tap(res("beet.scene.ok")); gone(res("beet.evolve")); show("beet.title"); waitText("beet.name", "방울 비트"); shot("06_egg_after") }
    @Test fun 진화_3메이트() { evolve("SKY_BEAT", 20, "mate", "growName" to "몽글이"); back(); gone(res("beet.evolve")) }
    @Test fun 진화_4마스터() { evolve("MINT_MATE", 30, "master"); tap(res("beet.scene.ok")); gone(res("beet.evolve")) }

    @Test fun 진화_2길고르고_이름() {
        openGrow("DROP", 10); tap(res("beet.grow")); find(res("beet.path.sheet")); Thread.sleep(800); shot("07_paths")
        tap(res("beet.path.later")); gone(res("beet.path.sheet")); assertEquals(0, PointsStub.count("POST /benefits/beet/evolve"))
        for (p in listOf("PEACH", "SKY", "MINT", "LAVENDER")) { if (!device.hasObject(res("beet.path.sheet"))) tap(res("beet.grow")); tap(res("beet.path.$p")); shot("07_path_$p") }
        doubleTap(res("beet.path.confirm")); frames("07_drop", 200, 900, 1_500, 2_100)
        ended("beet.evolve"); assertEquals(1, PointsStub.count("POST /benefits/beet/evolve")); shot("07_name")
        find(res("beet.name.input")).click(); Thread.sleep(1_200); fresh()
        if (imeShown()) assertTrue("자판이 이름 칸을 가리지 않는다", find(res("beet.name.input")).visibleBounds.bottom < device.displayHeight * .68)
        shot("07_name_keyboard"); type("beet.name.input", "나쁜말"); act("beet.scene.ok"); find(res("beet.name.problem")); shot("07_name_bad")
        type("beet.name.input", "가나다라마바사아"); assertEquals("가나다라마바", textOf("beet.name.input"))
        type("beet.name.input", "몽글이"); tap(res("beet.scene.ok")); gone(res("beet.evolve")); show("beet.title"); waitText("beet.name", "몽글이"); shot("07_named")
    }

    @Test fun 이름_실패해도_쓴_이름은_남는다() {
        openGrow("DROP", 10); tap(res("beet.grow")); tap(res("beet.path.PEACH")); tap(res("beet.path.confirm")); ended("beet.evolve"); type("beet.name.input", "솜이")
        com.muyeon.app.ui.earnloop.debug.GrowStub.failNext(1)
        act("beet.scene.ok"); find(res("beet.name.problem")); assertEquals("솜이", textOf("beet.name.input")); shot("08_name_failed"); tap(res("beet.scene.ok")); gone(res("beet.evolve"))
    }

    @Test fun 자라기_실패하면_장면없이_다시() {
        openGrow("PEACH_BEAT", 20, "growFail" to 1); tap(res("beet.grow")); assertNull(maybe(res("beet.evolve"), 1_500)); find(res("beet.name")); tap(res("beet.grow")); ended("beet.evolve")
    }

    @Test fun 감정_여덟_가지_배우기() {
        for ((n, need) in List(8) { 10 }.withIndex()) {
            openGrow("PEACH_MASTER", need, "growFeels" to n); tap(res("beet.grow")); Thread.sleep(700); shot("09_learn_${n}_a"); ended("beet.learn"); shot("09_learn_${n}_b")
            assertEquals(1, PointsStub.count("POST /benefits/beet/learn")); tap(res("beet.scene.ok")); gone(res("beet.learn"))
        }
    }

    @Test fun 배운_감정_칩과_쓰다듬기() {
        openGrow("LAVENDER_MASTER", 0, "growFeels" to 8)
        for (code in listOf("JOY", "GLAD", "SHY", "PROUD", "FLUTTER", "SLEEPY", "EXCITED", "LOVE")) { find(res("beet.feel.$code")).click(); Thread.sleep(if (code == "SLEEPY") 2_600 else 1_000); shot("10_feel_$code"); Thread.sleep(if (code == "SLEEPY") 3_800 else 3_400) }
        val p = find(res("beet.pet")).visibleBounds; device.swipe(p.centerX() - 60, p.centerY(), p.centerX() + 120, p.centerY(), 20); Thread.sleep(900); shot("10_stroke")
    }

    @Test fun 도감() {
        openGrow("MINT_MATE", 1, "growName" to "몽글이"); tap(res("beet.dex.open")); find(res("beet.dex.sheet")); waitText("beet.dex.title", "4/5"); Thread.sleep(700); shot("11_dex"); back(); gone(res("beet.dex.sheet"))
        openGrow("EGG", 1, "growFail" to 1); tap(res("beet.dex.open")); find(res("beet.dex.retry")); shot("11_dex_error"); tap(res("beet.dex.retry")); find(res("beet.dex.unknown.5")); Thread.sleep(500); shot("11_dex_egg"); tap(res("beet.dex.close")); gone(res("beet.dex.sheet"))
    }

    /** 사진 고르기 화면을 띄우지 않고 가짜 그림을 돌려준다(폰의 사진을 쓰지 않는다). */
    private fun fakePhoto(): Instrumentation.ActivityMonitor {
        val file = java.io.File(ctx.cacheDir, "beet_proof.png"); android.graphics.Bitmap.createBitmap(540, 960, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFFFE08A.toInt()) }.let { b -> file.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) } }
        return object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? =
                if (Regex("PICK_IMAGES|OPEN_DOCUMENT|GET_CONTENT").containsMatchIn(intent.action.orEmpty())) Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(android.net.Uri.fromFile(file))) else null
        }.also { instr.addMonitor(it) }
    }

    @Test fun 스토어() {
        openGrow("PEACH_BEAT", 1, "proofFail" to 1); scrollTo(res("beet.store.card")); shot("12_store_card"); tap(res("beet.store.open")); find(res("beet.store.content")); shot("12_store")
        val photo = fakePhoto()
        try {
            tap(By.text("추가하기")); find(res("beet.join.sheet")); Thread.sleep(500); shot("12_join"); tap(res("beet.join.upload")); find(res("benefits.snsPreview")); Thread.sleep(600); shot("12_preview")
            tap(res("benefits.snsConfirm")); find(res("benefits.snsPreview")); doubleTap(res("benefits.snsConfirm")); gone(res("beet.join.sheet")); shot("12_got")
            assertEquals(2, PointsStub.count("POST /benefits/sns/sns_kakao/proof")); find(res("beet.bag.pudding")); find(res("beet.good.pudding.state"))
        } finally { instr.removeMonitor(photo) }
        back(); find(res("benefits.content"))
        openGrow("PEACH_BEAT", 1, "growSnacks" to "", "growStore" to "rejected"); act("beet.store.open"); find(res("beet.store.content")); Thread.sleep(500); shot("12_store_empty_rejected")
        openGrow("PEACH_BEAT", 1, "growStore" to "done", "growFail" to 1); act("beet.store.open"); Thread.sleep(1_000); shot("12_store_error"); tap(By.text("다시 시도")); find(res("beet.store.content")); shot("12_store_done")
    }

    /** 진화 장면의 프레임 — 시작하기 바로 전에 기록을 비우고 끝나면 읽는다. */
    @Test fun 프레임_진화() {
        for ((form, waters) in listOf("EGG" to 4, "SKY_BEAT" to 20, "SKY_MATE" to 30)) {
            openGrow(form, waters); val b = find(res("beet.grow")).visibleCenter; device.executeShellCommand("dumpsys gfxinfo com.muyeon.app reset"); device.click(b.x, b.y); Thread.sleep(5_000)
            val out = device.executeShellCommand("dumpsys gfxinfo com.muyeon.app").lines().filter { l -> listOf("Total frames", "Janky", "percentile", "Number", "HISTOGRAM").any { it in l } && "gpu" !in l }.joinToString(" | ") { it.trim() }
            android.util.Log.i("BeetFrames", "$form $out"); ended("beet.evolve")
        }
    }

    @Test fun 성장_꺼짐이면_예전_카드() { open("screen" to "benefits"); scrollTo(res("beet.water")); find(res("beet.stage")); assertNull(device.findObject(res("beet.pet"))); shot("13_old") }
}
