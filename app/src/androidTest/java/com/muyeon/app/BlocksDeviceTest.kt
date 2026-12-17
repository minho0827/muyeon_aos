package com.muyeon.app

import android.content.Intent
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.benefits.debug.PointsDebugActivity
import com.muyeon.app.ui.cover.debug.CoverStub
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-17 글 · 사진 블록(PACERA 글쓰기) — 레슨 쓰기 · 채용 쓰기 · 레슨 상세. 가짜 서버(BlocksStub) + 가짜 사진 고르기.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/blocks_*.png
 */
@RunWith(AndroidJUnit4::class)
class BlocksDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L
    private val exitTitle = By.text("이 화면을 나가시겠습니까?")

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "blocks_$name.png")) }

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
    private fun gone(s: BySelector, t: Long = timeout) {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(s) == null) return; Thread.sleep(300) }
        shot("notgone"); error("$s 남아 있음")
    }
    private fun tap(s: BySelector) {
        repeat(5) { try { find(s).click(); settle(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() } }
        find(s).click(); settle()
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun back() { device.pressBack(); settle() }
    // 키보드가 떠 있어도 글 목록 위에서만 민다(아래 줄 위 ~ 화면 위 300).
    /** 미는 아래 끝 — 아래 줄이 없으면(상세) 화면 75%(아래 예약 줄을 피한다). */
    private fun swipeBottomBar(): Int? = device.findObject(By.res(Pattern.compile(".*blocks\\.photo|ai\\.compose\\.photo")))?.visibleBounds?.top
    private fun swipeBottom(): Int = swipeBottomBar()?.minus(60) ?: (device.displayHeight * 0.75).toInt()
    private fun swipeUp() {
        val bottom = swipeBottom(); val top = 560
        device.swipe(device.displayWidth / 2, bottom, device.displayWidth / 2, maxOf(top, bottom - 700), 90) // 천천히(튕김 없이)
        Thread.sleep(500)
    }
    private fun swipeDown() {
        val bottom = swipeBottom(); val top = 560
        device.swipe(device.displayWidth / 2, maxOf(top, bottom - 700), device.displayWidth / 2, bottom, 90)
        Thread.sleep(500)
    }
    /** 위아래 어디에 있든 찾아 보이게 — 먼저 아래로, 없으면 위로. */
    private fun reveal(s: BySelector): UiObject2 {
        fun ok(): UiObject2? {
            fresh()
            val o = device.findObject(s) ?: return null
            // 아래 줄(사진 · n/10)이 없는 상세 화면은 화면 안이면 된다(끝까지 밀어도 마지막 글이 화면 90% 아래에 걸린다).
            val v = o.visibleBounds; val bar = if (swipeBottomBar() == null) device.displayHeight else toolbarTop()
            return o.takeIf { v.height() > 8 && (v.bottom < bar || (v.height() > 240 && v.top < bar - 240)) }
        }
        repeat(14) { ok()?.let { return it }; swipeUp() }
        repeat(28) { ok()?.let { return it }; swipeDown() }
        return find(s)
    }
    /** [s] 가 화면 안(아래 줄 위)에 보일 때까지 민다. */
    private fun scrollTo(s: BySelector, up: Boolean = true): UiObject2 {
        repeat(20) {
            fresh()
            val o = device.findObject(s)
            if (o != null) {
                // 아래 줄(사진 · n/10)이 없는 상세 화면은 화면 안이면 된다(끝까지 밀어도 마지막 글이 화면 90% 아래에 걸린다).
            val v = o.visibleBounds; val bar = if (swipeBottomBar() == null) device.displayHeight else toolbarTop()
                if (v.height() > 8 && (v.bottom < bar || (v.height() > 240 && v.top < bar - 240))) return o
            }
            if (up) swipeUp() else swipeDown()
        }
        return find(s)
    }
    /** 아래 줄(사진 · n/10)의 위 끝 — 없으면 화면 85%. */
    private fun toolbarTop(): Int = device.findObject(By.res(Pattern.compile(".*blocks\\.photo|ai\\.compose\\.photo")))?.visibleBounds?.top
        ?: (device.displayHeight * 0.9).toInt()

    private fun open(screen: String, vararg extras: Pair<String, Any>) {
        device.pressHome(); Thread.sleep(600) // 앞 화면이 먼저 멈추게(임시 저장이 뒤늦게 덮지 않게)
        if (extras.none { it.first == "keepDraft" }) com.muyeon.app.ui.lesson.LessonWizardDraftStore(ctx).run { clear(null); clear(501) }
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("screen", screen)
        extras.forEach { (k, v) -> when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v) } }
        ctx.startActivity(i)
        settle()
    }

    /** 레슨 고치기(501) → 2단계 소개 · 사진. */
    private fun lessonStep(vararg extras: Pair<String, Any>) {
        // 앞 시험 화면이 닫히며(ON_STOP) 임시 저장을 늦게 남길 수 있어 한 번 더 비우고 연다.
        com.muyeon.app.ui.lesson.LessonWizardDraftStore(ctx).clear(501)
        open("blocksLessonEdit", *extras)
        find(By.text("레슨 수정")); find(By.text("블록 시험 레슨"))
        tap(By.text("다음"))
        find(res("lesson.blocks.photo"))
        assertNoCoverPicker()
    }

    /** ★ 12-17 대표 사진 칸 없음(첫 사진 = 대표) — 안내 한 줄만. */
    private fun assertNoCoverPicker() {
        assertEquals("첫 사진 = 대표 사진", find(res("lesson.cover.hint")).text)
        assertNull(maybe(By.text("대표 사진"), 500))
        assertNull(maybe(By.desc("사진 추가"), 300))
    }

    /** 새 레슨 → 1단계 채우고 → 2단계. */
    private fun newLessonStep(vararg extras: Pair<String, Any>) {
        open("blocksLesson", *extras)
        find(By.text("레슨 개설"))
        find(By.clazz("android.widget.EditText")).text = "블록 시험 레슨"; settle()
        tap(By.text("장르를 선택하세요")); tap(By.text("발레"))
        tap(By.text("다음"))
        find(res("lesson.blocks.photo"))
        assertNoCoverPicker()
    }

    /** 길게 누르기(약 1초) — 사진 칸 가운데. */
    private fun longPress(o: UiObject2) {
        val c = o.visibleCenter
        device.swipe(c.x, c.y, c.x + 1, c.y + 1, 200)
        settle()
    }

    private fun imeShown(): Boolean {
        val out = device.executeShellCommand("dumpsys input_method")
        return out.contains("mInputShown=true") || out.contains("isInputViewShown=true")
    }

    /** 커서가 있는 글 칸이 보이고, 그 아래 끝이 아래 줄(사진 · n/10)에 가리지 않는다. */
    private fun assertFocusedVisible(tagPattern: String) {
        fresh()
        val f = device.findObject(By.res(Pattern.compile(tagPattern)).focused(true)) ?: run { shot("nofocus"); error("커서 칸 없음") }
        val b: Rect = f.visibleBounds
        val bar = toolbarTop()
        assertTrue("커서 칸이 화면에 보여야 함 $b / bar $bar", b.height() > 20)
        assertTrue("커서 칸 아래 끝이 아래 줄 위 $b / bar $bar", b.bottom <= bar + 2)
    }

    // ───────────────────────── 레슨 쓰기 ─────────────────────────

    @Test fun 레슨_소개사진단계_글쓰기_사진넣기_가운데_커서뒤() {
        newLessonStep("picks" to 2)
        // 이용권 고르기 · 잠금 없음
        assertNull(maybe(has("이용권"), 600))
        assertNull(maybe(By.text("이미지"), 300))
        val body = find(res("lesson.blocks.body"))
        body.click(); settle()
        body.text = "첫 문단"; settle()
        assertEquals("첫 문단", find(res("lesson.blocks.body")).text)
        // 사진 2장 → 첫 글 뒤, 그 아래 빈 칸으로 커서
        tap(res("lesson.blocks.photo"))
        assertEquals("2/10", find(res("lesson.blocks.count")).text)
        Thread.sleep(1_200); fresh()
        val tail = find(res("lesson.blocks.text.3"))
        assertTrue(tail.isFocused)
        assertFocusedVisible("lesson\\.blocks\\.(body|text\\.\\d+)")
        tail.text = "사진 아래 글"; settle()
        shot("01_lesson_inline_photos")
        // 가운데(첫 글)에 커서 → 사진 1장 = 첫 글 바로 뒤(사진 3장 중 첫째), 그 아래 빈 칸
        reveal(res("lesson.blocks.body")).click(); settle()
        com.muyeon.app.ui.blocks.debug.BlocksStub.installPicker(1)
        tap(res("lesson.blocks.photo"))
        assertEquals("3/10", find(res("lesson.blocks.count")).text)
        // 블록: 0 글 · 1 새 사진 · 2 빈 글(커서) · 3 사진 · 4 사진 · 5 '사진 아래 글'
        Thread.sleep(1_200); fresh()
        assertTrue(find(res("lesson.blocks.text.2")).isFocused)
        assertEquals("사진 아래 글", reveal(res("lesson.blocks.text.5")).text)
        shot("02_lesson_insert_middle")
    }

    @Test fun 레슨_엔터30줄_커서따라_화면이동() {
        lessonStep()
        val body = find(res("lesson.blocks.body"))
        body.click(); settle()
        // 끝으로 커서 → 엔터 + 글자 30줄
        // 엔터 + 글자 30줄 — 한 줄씩 붙인다(글자 판 그대로 · 커서는 늘 칸의 맨 끝 줄).
        //   기기 키 주입(pressEnter)은 실물 자판으로 보여 화면 자판이 내려가므로 쓰지 않는다.
        var text = find(res("lesson.blocks.body")).text
        for (i in 1..30) {
            text += "\nline$i"
            find(res("lesson.blocks.body")).text = text
            Thread.sleep(250)
            if (i % 5 == 0) {
                Thread.sleep(600); fresh()
                val f = device.findObject(res("lesson.blocks.body"))
                val bar = toolbarTop()
                assertTrue("키보드 위 아래 줄 $bar", imeShown() && bar < device.displayHeight * 0.7)
                // 커서 줄(칸 맨 끝)이 아래 줄 위에 보인다 — 따라가지 않으면 칸 아래가 아래 줄에 잘린다(bottom == bar)
                assertTrue("커서 줄이 가림 ${f.visibleBounds} / bar $bar ($i 줄)", f.visibleBounds.bottom < bar - 10)
                assertTrue(f.isFocused)
            }
        }
        Thread.sleep(500); fresh()
        val f = find(res("lesson.blocks.body"))
        assertTrue(f.text.contains("line30"))
        assertTrue(f.text.lines().size >= 30)
        shot("03_lesson_enter_follow")
    }

    @Test fun 레슨_길게누르기_시트_순서편집_드래그() {
        lessonStep()
        longPress(reveal(res("lesson.blocks.image.0")))
        find(res("blocks.menu")) // 선택 테두리는 시트 창 아래라 접근성 트리에 안 나온다 — 캡처로 확인
        shot("04_long_press_sheet")
        tap(res("blocks.menu.reorder"))
        find(res("blocks.reorder"))
        // 줄: 0 글 · 1 사진 · 2 글 · 3 사진 · 4 글
        find(res("blocks.reorder.text")); find(res("blocks.reorder.thumb"))
        shot("05_reorder")
        // 뒤로 = 취소(순서 그대로)
        back(); gone(res("blocks.reorder"))
        assertNull(maybe(res("lesson.blocks.image.0.selected"), 500))
        // 다시 → 0번 줄(첫 글)을 맨 아래로 끌고 [확인]
        longPress(reveal(res("lesson.blocks.image.0")))
        tap(res("blocks.menu.reorder")); find(res("blocks.reorder"))
        val h = find(res("blocks.reorder.handle.0"))
        val last = find(res("blocks.reorder.handle.4"))
        val from = h.visibleCenter; val to = last.visibleCenter
        // 천천히 끈다(약 2초) — 이웃을 하나씩 넘으며 자리가 바뀐다.
        device.drag(from.x, from.y, to.x, to.y + 60, 400)
        settle()
        tap(res("blocks.reorder.ok")); gone(res("blocks.reorder"))
        // 첫 글이 맨 끝으로 — 이제 맨 위는 사진, 글 칸은 합치지 않는다(PACERA): 사진 · 사이 글 · 사진 · 마지막 글 · 첫 글
        assertTrue(reveal(res("lesson.blocks.text.4")).text.startsWith("레슨 첫 글"))
        assertEquals("마지막 글", reveal(res("lesson.blocks.text.3")).text)
        assertNull(device.findObject(res("lesson.blocks.body")))
        reveal(res("lesson.blocks.image.0")); shot("05b_reordered")
    }

    @Test fun 레슨_사진X삭제_되돌리기() {
        lessonStep()
        reveal(res("lesson.blocks.image.1.remove"))
        tap(res("lesson.blocks.image.1.remove"))
        assertEquals("1/10", find(res("lesson.blocks.count")).text)
        find(By.text("되돌리기"))
        shot("06_delete_undo_toast")
        tap(By.text("되돌리기"))
        reveal(res("lesson.blocks.image.1"))
        // 시트 [삭제]도 같다
        longPress(reveal(res("lesson.blocks.image.0")))
        tap(res("blocks.menu.delete"))
        assertEquals("1/10", find(res("lesson.blocks.count")).text)
        find(By.text("되돌리기"))
    }

    @Test fun 레슨_나가기팝업_3버튼_시스템뒤로() {
        lessonStep()
        find(res("lesson.blocks.body")).text = "남길 글"; settle()
        device.pressBack(); settle() // 키보드 닫기일 수 있다
        if (maybe(exitTitle, 1_000) == null) back()
        find(exitTitle); find(By.text("나가기")); find(By.text("삭제하고 나가기")); find(By.text("취소"))
        shot("07_exit_popup")
        tap(By.text("취소")); gone(exitTitle)
        assertEquals("남길 글", find(res("lesson.blocks.body")).text)
        // 나가기 = 임시 저장 남김 → 다시 열면 그대로
        back(); if (maybe(exitTitle, 800) == null) back()
        tap(By.text("나가기"))
        open("blocksLessonEdit", "keepDraft" to true)
        find(res("lesson.blocks.body"))
        assertEquals("남길 글", find(res("lesson.blocks.body")).text)
        // 삭제하고 나가기 = 지움 → 서버 글
        back(); if (maybe(exitTitle, 800) == null) back()
        tap(By.text("삭제하고 나가기"))
        open("blocksLessonEdit", "keepDraft" to true)
        find(By.text("레슨 수정")); find(By.text("블록 시험 레슨")); tap(By.text("다음"))
        assertTrue(find(res("lesson.blocks.body")).text.startsWith("레슨 첫 글"))
    }

    @Test fun 레슨_예전글_소개다음_상세이미지_열줄이상() {
        lessonStep("legacy" to true)
        // 예전 글 = 소개 · 대표 사진(맨 앞 사진) · 상세 이미지 2장 · 빈 칸 — 사진이 빠지지 않는다
        assertEquals("예전 소개 글", find(res("lesson.blocks.body")).text)
        assertEquals("3/10", find(res("lesson.blocks.count")).text)
        reveal(res("lesson.blocks.image.2"))
        reveal(res("lesson.blocks.text.4")) // 끝 빈 칸
        // 열 줄 이상
        open("blocksLessonEdit"); find(By.text("블록 시험 레슨")); tap(By.text("다음"))
        val t = find(res("lesson.blocks.body")).text
        assertTrue(t.lines().size >= 12)
        shot("08_lesson_long_text")
    }

    @Test fun 레슨_예전글_저장_대표사진_먼저() {
        lessonStep("legacy" to true)
        for (i in 0 until 6) { if (maybe(By.text("수정 완료"), 500) != null) break; tap(By.text("다음")) }
        tap(By.text("수정 완료"))
        find(res("debug.cover.saved"), 15_000)
        val body = JSONObject(CoverStub.saved.last { it.startsWith("PUT /lesson-products/501") }.substringAfter("/lesson-products/501 "))
        val images = body.getJSONArray("images").let { a -> (0 until a.length()).map { a.getString(it) } }
        val a = com.muyeon.app.ui.blocks.debug.BlocksStub
        assertEquals(listOf(a.asset(0), a.asset(4), a.asset(5)), images)
        assertEquals("예전 소개 글", body.getJSONArray("contentBlocks").getJSONObject(0).getString("text"))
    }

    @Test fun 레슨_저장_contentBlocks_순서() {
        lessonStep("picks" to 1)
        find(res("lesson.blocks.body")).click(); settle()
        tap(res("lesson.blocks.photo")); assertEquals("3/10", find(res("lesson.blocks.count")).text)
        device.pressBack(); settle()
        for (i in 0 until 6) { if (maybe(By.text("수정 완료"), 500) != null) break; tap(By.text("다음")) }
        val submit = maybe(By.text("수정 완료"), 2_000)
        assertNotNull(submit); submit!!.click(); settle()
        find(res("debug.cover.saved"), 15_000)
        val put = CoverStub.saved.last { it.startsWith("PUT /lesson-products/501") }
        val body = JSONObject(put.substringAfter("/lesson-products/501 "))
        val arr = body.getJSONArray("contentBlocks")
        assertEquals("text", arr.getJSONObject(0).getString("type"))
        assertEquals("image", arr.getJSONObject(1).getString("type")) // 새 사진은 첫 글 바로 뒤
        assertTrue(arr.getJSONObject(1).getString("url").startsWith("https://"))
        assertEquals(3, body.getJSONArray("detailImages").length())
        // 보내는 images = 블록 사진 순서 그대로(1번 = 대표)
        val blockUrls = (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.getString("type") == "image" }.map { it.getString("url") }
        val images = body.getJSONArray("images").let { a -> (0 until a.length()).map { a.getString(it) } }
        assertEquals(blockUrls, images)
        assertTrue(images.first().startsWith("https://")) // 새로 넣은 사진(첫 글 바로 뒤)이 대표
        assertEquals("TEXT", body.getString("detailType"))
    }

    // ───────────────────────── 채용 쓰기 ─────────────────────────

    @Test fun 채용_상세정보단계_블록() {
        open("blocksJobEdit", "picks" to 1)
        find(By.text("다음")); tap(By.text("다음"))
        find(res("job.blocks.photo"))
        assertNull(maybe(has("이용권"), 600))
        assertNull(maybe(By.text("멤버십 혜택 보기"), 300))
        val body = reveal(res("job.blocks.body"))
        assertTrue(body.text.startsWith("레슨 첫 글"))
        body.click(); settle()
        tap(res("job.blocks.photo"))
        assertEquals("3/10", find(res("job.blocks.count")).text)
        Thread.sleep(1_200)
        assertFocusedVisible("job\\.blocks\\.(body|text\\.\\d+)")
        find(By.text("이전")); find(By.text("다음"))
        shot("09_job_detail_step")
    }

    // ───────────────────────── 상세 ─────────────────────────

    @Test fun 레슨상세_블록순서() {
        open("lessonDetail")
        find(By.text("블록 시험 레슨"), 15_000)
        val t0 = reveal(res("detail.block.0.text"))
        assertTrue(t0.text.startsWith("레슨 첫 글"))
        reveal(res("detail.block.1.image"))
        assertEquals("사진 사이 글", reveal(res("detail.block.2.text")).text)
        reveal(res("detail.block.3.image"))
        assertEquals("마지막 글", reveal(res("detail.block.4.text")).text)
        // 예전 '상세 이미지' 칸은 안 보인다
        assertNull(maybe(By.text("상세 이미지"), 300))
        reveal(res("detail.block.1.image")); shot("10_lesson_detail_blocks")
    }

    @Test fun 채용상세_블록순서() {
        val blocks = org.json.JSONArray()
            .put(JSONObject().put("type", "text").put("text", "레슨 첫 글"))
            .put(JSONObject().put("type", "image").put("url", com.muyeon.app.ui.blocks.debug.BlocksStub.asset(2)))
            .put(JSONObject().put("type", "text").put("text", "사진 사이 글"))
            .put(JSONObject().put("type", "image").put("url", com.muyeon.app.ui.blocks.debug.BlocksStub.asset(3)))
            .put(JSONObject().put("type", "text").put("text", "마지막 글"))
        val i = Intent(ctx, com.muyeon.app.ui.postingdetail.debug.PostingDetailDebugActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("path", "/jobs/63").putExtra("patch", JSONObject().put("contentBlocks", blocks).toString())
        ctx.startActivity(i); settle()
        find(By.text("공고 상세"), 15_000); Thread.sleep(1_500)
        // 탭 셸 화면은 태그가 리소스 id 로 안 나온다 — 글로 찾고 위아래 순서를 잰다.
        val first = reveal(has("레슨 첫 글")).visibleBounds.top
        val mid = reveal(By.text("사진 사이 글")).visibleBounds.top
        val end = reveal(By.text("마지막 글")).visibleBounds.top
        assertTrue(mid > 0 && end > 0 && first >= 0)
        swipeDown(); swipeDown()
        assertTrue(reveal(has("레슨 첫 글")).visibleBounds.top < (device.findObject(By.text("사진 사이 글"))?.visibleBounds?.top ?: Int.MAX_VALUE))
        reveal(has("레슨 첫 글")); shot("11_job_detail_blocks")
    }
}
