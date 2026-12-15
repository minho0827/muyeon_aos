package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.bit.debug.BitRefineDebugActivity
import com.muyeon.app.ui.bit.debug.BitStub
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-15 비트 v3 — 운영 서버·실제 로그인 없이(디버그 BitRefineDebugActivity + 가짜 서버 BitStub) 진짜 위저드·비트 화면을 오간다.
 *   진입/종료 · 나가기 팝업 3버튼 · 연타 · 자동 스크롤 · 10줄 이상 글 · 이대로 저장 / 이 글로 채우기 · 힌트 칩 · 보내기 본문.
 */
@RunWith(AndroidJUnit4::class)
class BitRefineDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private val cta = By.text("비트의 도움받아 자세한 진단하기")
    private val q1 = By.text("어느 동작에서 아파요?")
    private val q2 = By.text("이번 레슨 목표는요?")
    private val exitTitle = By.text("이 화면을 나가시겠습니까?")
    private val save = By.text("이대로 저장")
    private val fill = By.text("이 글로 채우기")
    private val submit = By.text("무료견적 받기")
    private val chip = By.text(Pattern.compile("힌트 \\d+"))

    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    /** 화면이 바뀌면 접근성 캐시에 옛 노드가 남는다 — 찾을 때마다 비우며 기다린다. */
    private fun find(s: BySelector): UiObject2 {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) {
            device.wait(Until.findObject(s), 700)?.let { return it }
            fresh()
        }
        shot("fail")
        error("$s 없음")
    }
    private fun gone(s: BySelector) {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(s) == null) return; Thread.sleep(300) }
        error("$s 남아 있음")
    }
    /** 화면이 막 바뀌는 중이면 찾은 노드가 곧 사라진다(Stale) — 다시 찾아 누른다. */
    private fun tap(s: BySelector) {
        repeat(5) {
            try { find(s).click(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() }
        }
        find(s).click()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(600); fresh() }
    private fun count(call: String) = BitStub.calls.count { it.startsWith(call) }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "bit_$name.png")) }
    private fun field(): UiObject2 = find(By.clazz("android.widget.EditText"))

    /** 위저드를 열어 마지막 질문(detail)까지. */
    private fun openToDetail(config: BitStub.Config = BitStub.Config()) {
        ctx.startActivity(
            Intent(ctx, BitRefineDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("fakeLogin", true).putExtra("refine", config.refine).putExtra("delay", config.delayMs)
                .putExtra("home", config.homeEnabled).putExtra("long", config.longResult),
        )
        // 앞 위저드가 아직 보이면 옛 노드를 누른다 — 새 위저드의 첫 화면(소개 또는 1/2)을 기다린다.
        find(By.text(Pattern.compile("레슨 요청 시작하기|1/2")))
        device.findObject(By.text("레슨 요청 시작하기"))?.let { runCatching { it.click() } }
        find(By.text("1/2"))
        tap(By.text("성인 발레")); settle()
        tap(By.text("다음"))
        find(By.text("추가 요청사항이 있으면 알려주세요."))
        settle()
    }

    private fun typeDetail(text: String) { field().text = text; settle() }

    /** 위저드 본문을 밀어 [s] 가 하단 바([무료견적 받기]) 위에 다 보이게. */
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(15) {
            fresh()
            val o = device.findObject(s)
            val bar = device.findObject(submit)?.visibleBounds?.top ?: device.displayHeight
            if (o != null && o.visibleBounds.bottom <= bar && o.visibleBounds.height() > 0) return o
            device.swipe(device.displayWidth / 2, device.displayHeight / 2, device.displayWidth / 2, device.displayHeight / 4, 30)
            Thread.sleep(400)
        }
        return find(s)
    }

    private fun imeShown(): Boolean {
        val out = device.executeShellCommand("dumpsys input_method")
        return out.contains("mInputShown=true") || out.contains("isInputViewShown=true")
    }

    /** 칩이 '화면에 다 보인다' — 접근성 경계(보이는 부분만)가 칩 높이만큼이고 하단 바 위·본문 안. */
    private fun assertChipOnScreen(tag: String) {
        settle()
        val c = checkNotNull(device.findObjects(chip).firstOrNull()) { shot("nochip_$tag"); "칩 없음 $tag" }
        val b = c.visibleBounds
        val minPx = (18 * ctx.resources.displayMetrics.density).toInt()
        val barTop = find(submit).visibleBounds.top
        assertTrue("$tag 칩이 잘림 h=${b.height()}", b.height() >= minPx)
        assertTrue("$tag 칩이 하단 바 뒤 bottom=${b.bottom} bar=$barTop", b.bottom <= barTop)
        assertTrue("$tag 칩이 머리 위로 top=${b.top}", b.top > 0)
    }

    @Test fun 힌트칩_8개_선택고정_새로고침_직접삭제() {
        openToDetail()
        assertEquals(1, count("GET /dance-consult/hints"))
        find(chip); settle()
        assertEquals(8, device.findObjects(chip).size)
        // 글이 없으면 비트 버튼 없음.
        assertNull(device.findObject(cta))
        val first = device.findObjects(chip)[2]
        val label = first.text
        first.click(); settle()
        val n = label.removePrefix("힌트 ")
        assertTrue(field().text.contains("힌트 문장 $n."))
        repeat(3) {
            tap(By.text("추천 키워드 새로고침")); settle()
            val chips = device.findObjects(chip)
            assertEquals(8, chips.size)
            assertEquals("선택 칩은 맨 앞 고정", label, chips.first().text)
            assertTrue("선택 표시", chips.first().parent.isChecked)
        }
        assertEquals("새로고침은 네트워크 없음", 1, count("GET /dance-consult/hints"))
        shot("chips_pinned")
        // 문장을 손으로 지우면 선택 해제.
        typeDetail("무릎이 아파요")
        assertTrue(device.findObjects(chip).none { it.parent.isChecked })
        // 글이 생겼으니 비트 버튼.
        find(cta); shot("cta")
    }

    @Test fun 진입_나가기팝업_3버튼() {
        openToDetail()
        typeDetail("무릎이 좀 아파요")
        tap(cta); find(q1); settle(); shot("asking")
        assertEquals(1, count("POST /dance-consult/refine "))
        // 시스템 뒤로 → 팝업 → 취소 = 그대로
        device.pressBack(); find(exitTitle); shot("exit_dialog")
        tap(By.text("취소")); gone(exitTitle); find(q1)
        // 머리 뒤로 단추 → 나가기 = 위저드, 글 그대로, discard 없음
        tap(By.desc("뒤로")); find(exitTitle); tap(By.text("나가기"))
        find(cta); settle()
        assertEquals("무릎이 좀 아파요", field().text)
        assertEquals(0, count("POST /dance-consult/refine/9/discard"))
        // 다시 누르면 이어서(GET)
        tap(cta); find(q1)
        assertEquals(1, count("GET /dance-consult/refine/9"))
        // 삭제하고 나가기 = discard 후 위저드, 글 그대로
        device.pressBack(); tap(By.text("삭제하고 나가기"))
        find(cta); settle()
        assertEquals(1, count("POST /dance-consult/refine/9/discard"))
        assertEquals("무릎이 좀 아파요", field().text)
        // 지금은 새로 시작(refineId 버림).
        tap(cta); find(q1)
        assertEquals(2, count("POST /dance-consult/refine "))
    }

    @Test fun 연타_칩과_하단버튼() {
        openToDetail(BitStub.Config(delayMs = 4000))
        typeDetail("무릎")
        // 버튼 연타 — 화면은 하나만.
        val b = find(cta); b.click(); runCatching { b.click() }; runCatching { b.click() }
        find(q1); settle()
        // 누를 것을 먼저 다 찾아 두고(찾는 시간이 보내는 중 창을 넘기지 않게) 한 번에 연타.
        val row = find(By.text("플리에")); val other = find(By.text("턴아웃")); val saveBtn = find(save)
        val t0 = System.currentTimeMillis()
        row.click(); runCatching { row.click() }; runCatching { other.click() }
        runCatching { saveBtn.click() }
        val spent = System.currentTimeMillis() - t0
        Thread.sleep(300)
        assertTrue("연타가 보내는 중(4초) 안에 끝남 spent=$spent", spent < 3500)
        assertEquals("답은 한 번만", 1, count("POST /dance-consult/refine/9/answer"))
        assertEquals("보내는 중 하단 버튼 막힘", 0, count("POST /dance-consult/refine/9/compose"))
        find(q2); settle()
        // 자동 스크롤 — 새 질문이 화면 안.
        val q = find(q2)
        assertTrue(q.visibleBounds.bottom <= device.displayHeight)
        shot("autoscroll_q2")
        device.pressBack(); tap(By.text("나가기"))
    }

    @Test fun 이대로_저장_은_칸만_채우고_보내지_않는다() {
        openToDetail()
        typeDetail("무릎이 좀 아파요")
        tap(cta); find(q1); tap(By.text("플리에")); find(q2)
        tap(save)
        find(submit); settle()
        assertEquals("무릎이 좀 아파요\n\n· 아픈 동작: 플리에", field().text)
        assertEquals(0, count("POST /quotes "))
        shot("after_save")
        // 칸을 고쳐도 refineId 유지 → 보내기 본문에.
        typeDetail(field().text + " 주말")
        tap(submit)
        device.wait(Until.findObject(By.text(Pattern.compile(".*"))), 3000)
        Thread.sleep(1500)
        val body = checkNotNull(BitStub.lastQuoteBody())
        assertEquals(9, body.getInt("refineId"))
    }

    @Test fun 정리끝_이글로채우기_긴글_보내기본문() {
        openToDetail(BitStub.Config(longResult = true))
        val long = (1..12).joinToString("\n") { "$it 번째 줄 아주아주긴단어슈퍼울트라롱단어플리에턴아웃" }
        typeDetail(long)
        // 칩 하나 고르기(hintIds) — 12줄이면 칩·버튼은 스크롤로.
        scrollTo(chip).click(); settle()
        val text = field().text
        scrollTo(cta).click(); find(q1)
        // 원래 글(12줄) 말풍선이 잘리지 않고 그대로.
        assertNotNull(device.findObject(has("12 번째 줄 아주아주긴단어")))
        shot("long_original")
        tap(By.text("플리에")); find(q2); tap(By.text("자세 교정"))
        val f = find(fill); settle()
        // 자동 스크롤 — 마지막 칸([이 글로 채우기])이 저장 단추 위에 보인다.
        assertTrue(f.visibleBounds.bottom <= find(save).visibleBounds.top)
        shot("done")
        tap(fill)
        find(submit); settle()
        val filled = field().text
        assertNotNull(scrollTo(cta))
        assertEquals(500, filled.length)
        tap(submit)
        Thread.sleep(2000)
        val body = checkNotNull(BitStub.lastQuoteBody())
        val arr = body.getJSONArray("answers")
        val detail = (0 until arr.length()).map { arr.getJSONObject(it) }.first { it.getString("questionId") == "detail" }.getString("text")
        assertEquals("보낸 글이 칸 글과 같다(잘림 없음)", filled, detail)
        assertEquals(9, body.getInt("refineId"))
        assertTrue(body.getJSONArray("shownHintIds").length() >= 8)
        assertTrue(text.isNotEmpty())
        // 칩 문장은 정리 글로 바뀌며 지워졌으니 선택도 풀렸다 → hintIds 없음.
        assertTrue(!body.has("hintIds"))
    }

    @Test fun 칩만_고르고_보내면_hintIds() {
        openToDetail()
        val c = device.findObjects(chip)[1]; val id = c.text.removePrefix("힌트 "); c.click(); settle()
        tap(submit); Thread.sleep(2000)
        val body = checkNotNull(BitStub.lastQuoteBody())
        assertEquals("ballet.h$id", body.getJSONArray("hintIds").getString(0))
        assertTrue(!body.has("refineId"))
    }

    @Test fun 오류_다시시도_이대로저장은_원래글() {
        openToDetail(BitStub.Config(refine = "fail"))
        typeDetail("무릎")
        tap(cta); find(By.text("비트 연결 실패")); shot("error")
        tap(By.text("다시 시도")); find(By.text("비트 연결 실패"))
        assertEquals(2, count("POST /dance-consult/refine "))
        tap(save); find(cta); settle()
        assertEquals("무릎", field().text)
    }

    @Test fun 꺼짐_503_은_버튼_숨김_한도_429_는_원래글() {
        openToDetail(BitStub.Config(refine = "disabled"))
        typeDetail("무릎")
        tap(cta); find(submit); settle()
        assertNull("503 → 버튼 숨김", device.findObject(cta))
        openToDetail(BitStub.Config(refine = "limit"))
        typeDetail("무릎")
        tap(cta); find(cta); settle()
        assertEquals("무릎", field().text)
        openToDetail(BitStub.Config(homeEnabled = false))
        typeDetail("무릎")
        assertNull("home.enabled=false → 버튼 없음", device.findObject(cta))
    }

    @Test fun 칩은_키보드_열림_닫힘_모두_칸_바로_아래에_보인다() {
        device.executeShellCommand("settings put secure show_ime_with_hard_keyboard 1")
        openToDetail()
        assertTrue("처음엔 키보드 닫힘", !imeShown())
        assertChipOnScreen("closed")
        shot("chips_ime_closed")
        // 칸을 눌러 키보드를 띄운다.
        field().click()
        val end = System.currentTimeMillis() + 5000
        while (!imeShown() && System.currentTimeMillis() < end) Thread.sleep(200)
        assertTrue("키보드 열림", imeShown())
        Thread.sleep(800)
        assertChipOnScreen("ime_open")
        assertTrue("칸도 보인다", field().visibleBounds.height() > 0)
        shot("chips_ime_open")
        // 글을 쓰고(비트 버튼이 생겨 덩어리가 커져도) 칩은 계속 보인다.
        field().text = "무릎이 좀 아파요"
        Thread.sleep(800)
        assertChipOnScreen("ime_open_text")
        shot("chips_ime_open_text")
    }

    @Test fun 작은화면에서도_칩은_스크롤로_닿는다() {
        try {
            device.executeShellCommand("wm size 720x1280")
            device.executeShellCommand("wm density 320")
            Thread.sleep(1500)
            openToDetail()
            typeDetail((1..12).joinToString("\n") { "$it 번째 줄 긴단어긴단어긴단어" })
            val c = scrollTo(chip)
            assertTrue(c.visibleBounds.height() > 0)
            shot("small_chip")
            assertNotNull(scrollTo(cta))
            shot("small_cta")
        } finally {
            device.executeShellCommand("wm size reset")
            device.executeShellCommand("wm density reset")
        }
    }

    @Test fun 위저드_시스템뒤로는_X와_같다() {
        openToDetail()
        device.pressBack()
        find(By.text("거의 다 왔어요!")); shot("wizard_exit_sheet")
        device.pressBack(); gone(By.text("거의 다 왔어요!"))
        find(By.text("추가 요청사항이 있으면 알려주세요."))
    }
}
