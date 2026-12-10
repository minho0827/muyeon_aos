package com.muyeon.app

import android.content.Intent
import android.graphics.Rect
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.main.MainActivity
import com.muyeon.app.ui.style.debug.StyleFlowStub
import com.muyeon.app.ui.style.debug.StyleFlowStub.Config
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * ★ 2026-12-10 이번 버전 — 탭 순서 · 스타일 제목 40자 · 상품 종류 팝업 · 뒤로가기. 진짜 앱 화면 + 가짜 서버(StyleFlowStub).
 *   adb shell am instrument -w -e class com.muyeon.app.StyleReleaseDeviceTest com.muyeon.app.test/androidx.test.runner.AndroidJUnitRunner
 *   새 글·이어 쓰기 시험은 갤러리에 사진이 한 장 이상 있어야 한다(시스템 사진 고르기).
 */
@RunWith(AndroidJUnit4::class)
class StyleReleaseDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val w get() = device.displayWidth
    private val h get() = device.displayHeight

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun settle(ms: Long = 900) { Thread.sleep(ms); fresh() }
    private fun shot(name: String) { device.takeScreenshot(File(ctx.getExternalFilesDir(null), "rel_$name.png")) }
    private fun look(s: BySelector): UiObject2? { fresh(); return device.findObject(s) }
    private fun find(s: BySelector): UiObject2 {
        repeat(20) { fresh(); device.wait(Until.findObject(s), 500)?.let { return it } }
        shot("fail"); throw AssertionError("$s 없음")
    }
    private fun t(x: String) = By.text(x)
    private fun tap(s: BySelector) { find(s).click(); settle() }
    private fun gone(s: BySelector) { repeat(10) { settle(300); if (device.findObject(s) == null) return }; shot("fail"); throw AssertionError("$s 남아 있음") }
    private fun back() { device.pressBack(); settle() }
    /** 왼쪽 가장자리에서 안으로 미는 뒤로 가기(제스처 내비게이션). */
    private fun edgeBack() { device.swipe(1, h / 2, w / 2, h / 2, 12); settle() }
    /** 버튼 3개 내비게이션 기기에는 가장자리 밀기가 없다. */
    private val gestureNav get() = android.provider.Settings.Secure.getInt(ctx.contentResolver, "navigation_mode", 0) == 2
    private val backs: List<Pair<String, () -> Unit>> get() = listOf<Pair<String, () -> Unit>>("시스템 백" to ::back) + if (gestureNav) listOf<Pair<String, () -> Unit>>("가장자리 밀기" to ::edgeBack) else emptyList()
    private fun main(f: (MainActivity) -> Unit) = instr.runOnMainSync {
        f(androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).filterIsInstance<MainActivity>().first())
    }

    private fun open(path: String = "/style", c: Config = Config()) {
        instr.runOnMainSync { StyleFlowStub.install(ctx); StyleFlowStub.reset(c) }
        ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_PATH, path).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        settle(2500)
        // 알림 허용 안내 화면이 위에 뜨면 닫는다(첫 실행 한 번).
        repeat(2) { if (look(t("홈")) == null && look(t("스타일")) == null && path != "/style/write") back() }
    }
    private fun route(r: String) { main { androidx.lifecycle.ViewModelProvider(it)[com.muyeon.app.ui.main.MainViewModel::class.java].openRoute(r) }; settle(2000) }
    private fun editPost(c: Config = Config()) { open("/style", c); route("style/write?edit=7"); find(t("상품 태그 추가하기")) }
    private fun toCompose() { tap(t("다음")); find(t("등록")) }
    private fun fields() = device.findObjects(By.clazz("android.widget.EditText"))
    private fun editTag(i: Int = 0) { find(t("수정")); device.findObjects(t("수정"))[i].click(); settle(1200); find(t("종류")) }
    private fun scrollFind(s: BySelector): UiObject2 {
        repeat(8) { look(s)?.let { return it }; device.swipe(w / 2, h * 3 / 4, w / 2, h / 2, 30); settle(500) }
        shot("fail"); throw AssertionError("$s 못 찾음")
    }
    private fun lastPatch(): JSONObject = JSONObject(StyleFlowStub.calls.last { it.startsWith("PATCH /style/posts/7") }.substringAfter("posts/7 "))
    private fun tags(): JSONArray = lastPatch().getJSONArray("images").getJSONObject(0).getJSONArray("tags")
    private fun saveTag() { scrollFind(t("완료")).click(); gone(t("완료")); settle() }
    private fun submit() { toCompose(); tap(t("등록")); gone(t("등록")) }

    @After fun restoreFont() { device.executeShellCommand("settings put system font_scale 1.0") }

    // ── 탭 순서 ──

    private fun tab(label: String): UiObject2 {
        find(t(label))
        return device.findObjects(t(label)).maxBy { it.visibleBounds.top }
    }
    private fun tabOn(label: String) = generateSequence(tab(label)) { it.parent }.any { it.isSelected }

    @Test fun 탭_순서와_채용_두번째_줄() {
        open("/home", Config(loggedIn = false))
        val order = listOf("홈", "스타일", "공연", "채용", "MY")
        val xs = order.map { tab(it).visibleBounds.centerX() }
        assertEquals("왼쪽부터 $order $xs", xs.sorted(), xs)
        val gaps = xs.zipWithNext { a, b -> b - a }
        assertTrue("고른 간격 $gaps", gaps.max() - gaps.min() <= 4)
        for (l in listOf("스타일", "공연", "MY", "홈")) { tab(l).click(); settle(1500); assertTrue("$l 선택", tabOn(l)); shot("tab_$l") }
        // 채용 두 번째 줄 — [←][채용][대타공고], 나오면 들어오기 전 탭
        val outs = backs + ("← 버튼" to { tap(By.desc("뒤로")) })
        for ((how, out) in outs) for (from in listOf("스타일", "MY")) {
            tab(from).click(); settle(1200)
            tab("채용").click(); settle(1800)
            find(By.desc("뒤로")); find(t("대타공고")); assertNull("1계층 칸은 숨는다", look(t("공연")))
            assertTrue(tab("채용").visibleBounds.left < tab("대타공고").visibleBounds.left); if (how == "시스템 백") shot("jobs_bar")
            tab("대타공고").click(); settle(1500); assertTrue("대타공고 선택", tabOn("대타공고"))
            out()
            gone(t("대타공고")); if (!tabOn(from)) { shot("fail_jobs"); throw AssertionError("$how → $from: " + listOf("홈", "스타일", "공연", "채용", "MY").map { it to runCatching { tabOn(it) }.getOrNull() }) }
        }
        tab("홈").click(); settle()
    }

    @Test fun 탭을_옮겨도_스크롤_자리() {
        open("/style"); find(t("짧은 제목"))
        repeat(3) { device.swipe(w / 2, h * 3 / 4, w / 2, h / 3, 40); settle(600) }
        val label = device.findObjects(By.textStartsWith("글 1")).first { it.visibleBounds.top > 700 }.text
        val was = find(t(label)).visibleBounds
        for (l in listOf("홈", "공연")) { tab(l).click(); settle(1500); tab("스타일").click(); settle(1500); assertEquals("$l 다녀옴", was, find(t(label)).visibleBounds) }
        tab("채용").click(); settle(1500); back(); assertEquals("채용 다녀옴", was, find(t(label)).visibleBounds)
    }

    // ── 제목 40자 ──

    @Test fun 제목_칸_두줄_줄바꿈없음_확인키() {
        editPost(); toCompose()
        val one = fields()[0].visibleBounds.height()
        fields()[0].text = "첫 줄\n\n둘째 줄"; settle()
        assertEquals("첫 줄 둘째 줄", fields()[0].text)
        fields()[0].text = "가나다라마바사아자차".repeat(6); settle()
        assertEquals("가나다라마바사아자차".repeat(4), fields()[0].text)
        val two = fields()[0].visibleBounds.height()
        assertTrue("두 줄로 늘었다 $one → $two", two > one && two < one * 2); shot("title_input")
        fields()[0].text = "W".repeat(40); settle()
        assertTrue("두 줄까지만", fields()[0].visibleBounds.height() <= two + 4); shot("title_input_wide")
        val emoji = "🩰".repeat(45); fields()[0].text = emoji; settle()
        assertEquals("이모지 1자", 40, fields()[0].text.let { it.codePointCount(0, it.length) })
        // 외장 키보드 Enter · 화면 키보드 확인 키 → 본문, 제목은 그대로
        fields()[0].text = "제목"; fields()[0].click(); settle(1500)
        device.pressKeyCode(KeyEvent.KEYCODE_ENTER); settle()
        assertTrue("본문으로", fields()[1].isFocused); assertEquals("제목", fields()[0].text)
        fields()[0].click(); settle(1500); shot("title_keyboard")
        device.click(w - 90, h - 190); settle(1200)
        assertTrue("화면 키보드 확인 → 본문", fields()[1].isFocused); assertEquals("제목", fields()[0].text); shot("title_ime_next")
        // 키보드 → 뒤로(키보드만) → 뒤로(태그 단계) → 다음: 쓰던 값 그대로
        back(); find(t("등록")); back(); find(t("상품 태그 추가하기")); toCompose()
        assertEquals("제목", fields()[0].text)
        tap(t("등록")); gone(t("등록"))
        assertEquals("제목", lastPatch().getString("title"))
    }

    @Test fun 제목_카드와_상세_두줄() {
        for (scale in listOf("1.0", "2.0")) {
            device.executeShellCommand("settings put system font_scale $scale"); settle(1500)
            open("/style"); find(t("짧은 제목")); settle(1500)
            shot("feed_$scale")
            val long = find(t(StyleFlowStub.LONG_TITLE)).visibleBounds
            val short = find(t("짧은 제목")).visibleBounds
            val ratio = long.height().toFloat() / short.height()
            assertTrue("카드 제목 두 줄 $ratio", ratio in 1.6f..2.4f)
            val body = find(t("글 101")).visibleBounds
            assertTrue("본문과 겹치지 않는다", body.top >= long.bottom)
            device.swipe(w / 2, h * 3 / 4, w / 2, h / 3, 40); settle(1200); shot("feed2_$scale")
            route("style/post/102"); scrollFind(t(StyleFlowStub.LONG_TITLE)); settle(); shot("detail_$scale"); back()
            route("style/me"); settle(1500); shot("mystyle_$scale"); back()
            route("style/u/5"); settle(1500); shot("user_$scale"); back()
        }
    }

    // ── 종류 팝업 ──

    private val pickerTitle = t("선택 안 함")
    private fun openPicker() { tap(t("종류")); find(pickerTitle); settle() }

    @Test fun 종류_고르기와_저장() {
        editPost(); editTag()
        find(t("슈즈 · 토슈즈")); shot("tag_sheet")
        openPicker(); shot("picker"); find(t("천슈즈"))   // 고른 자리(슈즈)로 열린다
        tap(t("모자")); gone(t("천슈즈")); tap(t("전체")); gone(pickerTitle); find(t("모자"))
        // 소분류 바로 정해지고 닫힌다
        openPicker(); repeat(4) { if (look(t("상의")) == null) { device.swipe(w / 5, h * 6 / 10, w / 5, h * 8 / 10, 30); settle(400) } }; device.findObjects(t("상의")).first().click(); settle(); tap(t("짧은 상의")); gone(pickerTitle); find(t("상의 · 짧은 상의"))
        saveTag(); submit()
        tags().let { a ->
            assertEquals("TOP", a.getJSONObject(0).getString("category")); assertEquals("TOP_SHORT", a.getJSONObject(0).getString("categoryCode"))
            // 모르는 종류 상품은 손대지 않아도 그대로
            assertEquals("SWIM", a.getJSONObject(1).getString("category")); assertEquals("SWIM_WEAR", a.getJSONObject(1).getString("categoryCode"))
        }
    }

    @Test fun 모르는_종류는_표시_없이_지킨다() {
        editPost(); editTag(1); find(t("선택")); saveTag(); submit()
        assertEquals("SWIM_WEAR", tags().getJSONObject(1).getString("categoryCode"))
        editPost(); editTag(1); openPicker(); shot("picker_unknown"); tap(pickerTitle); gone(pickerTitle); saveTag(); submit()
        assertTrue(tags().getJSONObject(1).isNull("categoryCode") && tags().getJSONObject(1).has("categoryCode"))
    }

    @Test fun 선택_안_함() {
        editPost(); editTag(); openPicker(); tap(pickerTitle); gone(pickerTitle); find(t("선택")); saveTag(); submit()
        tags().getJSONObject(0).let { assertTrue(it.has("category") && it.isNull("category")); assertTrue(it.has("categoryCode") && it.isNull("categoryCode")) }
    }

    @Test fun 예전_서버는_여섯_대분류_새_칸은_안_보낸다() {
        editPost(Config(categories = "flat", tagCategory = """"category":"SKIRT"""")); editTag(); find(t("스커트")); openPicker(); shot("picker_flat")
        assertNull(look(t("모자"))); tap(t("슈즈")); tap(t("전체")); gone(pickerTitle); find(t("슈즈")); saveTag(); submit()
        tags().getJSONObject(0).let { assertEquals("SHOES", it.getString("category")) }
        // 첫 태그에는 새 칸이 없다(둘째 태그는 서버가 소분류를 준 글이라 함께 간다 — 첫 태그만 본다)
    }

    @Test fun 목록을_못_받으면_기본_12개와_다시_시도() {
        editPost(Config(categories = "fail")); editTag(); openPicker(); find(t("세부 종류를 불러오지 못함")); shot("picker_error")
        for (l in listOf("상의", "하의", "원피스·의상", "아우터", "레오타드", "스커트", "타이츠·언더", "워머")) assertNotNull(l, look(t(l)))
        StyleFlowStub.config = Config(); tap(t("다시 시도")); find(t("천슈즈")); gone(t("세부 종류를 불러오지 못함"))
        back()
    }

    @Test fun 받는_중() {
        editPost(Config(categories = "slow")); editTag(); tap(t("종류")); find(By.desc("종류 불러오는 중")); shot("picker_loading"); find(t("천슈즈")); back()
    }

    @Test fun 큰_글자에서도_끝까지() {
        device.executeShellCommand("settings put system font_scale 2.0"); settle(1500)
        editPost(); editTag(); shot("tag_sheet_2.0"); openPicker(); shot("picker_2.0")
        // 두 목록이 따로 밀린다
        val left = find(t("슈즈")).visibleBounds
        repeat(6) { device.swipe(w * 3 / 4, h * 4 / 5, w * 3 / 4, h / 2, 30); Thread.sleep(300) }; settle()
        find(t("기타 신발")); assertEquals("왼쪽은 그대로", left, find(t("슈즈")).visibleBounds); shot("picker_2.0_end")
        repeat(6) { device.swipe(w / 5, h / 2, w / 5, h * 4 / 5, 30); Thread.sleep(300) }; settle(); find(t("상의"))
        repeat(8) { device.swipe(w / 5, h * 4 / 5, w / 5, h / 2, 30); Thread.sleep(300) }; settle(); find(t("액세서리"))
        find(t("기타 신발")); tap(t("기타 신발")); gone(pickerTitle)
    }

    // ── 뒤로가기 ──

    /** 종류 팝업만 닫히고 태그 시트에 쓰던 값은 그대로. */
    @Test fun 종류_팝업_닫기는_팝업만() {
        editPost(); editTag()
        scrollFind(t("시험 상품")); fields().first { it.text == "시험 상품" }.text = "고치던 이름"; settle(); if (look(t("종류")) == null) back()
        val closes: List<Pair<String, () -> Unit>> = backs + listOf(
            "바깥 누르기" to { device.click(w / 2, h / 12); settle() },
            "아래로 끌기" to { val y = find(pickerTitle).visibleBounds.centerY(); device.swipe(w / 4, y, w / 4, h - 100, 25); settle() },
            "닫기" to { tap(By.desc("닫기")) },
        )
        for ((how, close) in closes) {
            repeat(6) { if (look(t("종류")) == null) { device.swipe(w / 2, h / 2, w / 2, h * 4 / 5, 30); settle(400) } }
            // 연타해도 하나
            val c = find(t("종류")).visibleCenter; device.click(c.x, c.y); device.click(c.x, c.y); settle(1500)
            find(pickerTitle); close(); gone(pickerTitle)
            assertNotNull("$how 뒤 태그 시트", look(t("슈즈 · 토슈즈"))); assertNotNull("$how 뒤 쓰던 이름", scrollFind(t("고치던 이름")))
        }
        // 브랜드 팝업도 그것만
        for ((how, close) in backs) {
            repeat(6) { if (look(t("레페토")) == null) { device.swipe(w / 2, h / 2, w / 2, h * 4 / 5, 30); settle(400) } }
            device.findObjects(t("레페토")).last().click(); settle(1800); find(t("카페지오")); close(); if (look(t("카페지오")) != null) close() // 키보드가 먼저 내려간다
            gone(t("카페지오")); scrollFind(t("고치던 이름")); check(how.isNotEmpty())
        }
        // 태그 시트 뒤로 → 태그 단계
        back(); if (look(t("완료")) != null) back()
        gone(t("완료")); find(t("상품 태그 추가하기")); find(t("시험 상품"))
    }

    @Test fun 고치기_뒤로가기_단계와_이탈() {
        for ((how, go) in backs) {
            editPost(); toCompose(); fields()[0].text = "고친 제목"; settle()
            go(); find(t("상품 태그 추가하기")); toCompose(); assertEquals(how, "고친 제목", fields()[0].text)
            go(); find(t("상품 태그 추가하기"))
            go(); find(t("작성 중인 내용이 사라져요. 나갈까요?")); shot("leave_edit"); tap(t("취소")); find(t("상품 태그 추가하기"))
            go(); tap(t("나가기")); gone(t("상품 태그 추가하기")); assertTrue(tabOn("스타일"))
        }
        // 위 바 ✕ · ←
        editPost(); toCompose(); tap(By.desc("뒤로가기")); find(t("상품 태그 추가하기")); tap(By.desc("뒤로가기")); find(t("작성 중인 내용이 사라져요. 나갈까요?")); back(); find(t("상품 태그 추가하기"))
    }

    private fun pickPhoto() {
        // 시스템 사진 고르기 — 첫 사진
        val photo = By.desc(Pattern.compile("(Photo|사진).*"))
        find(photo); settle(1500); device.findObjects(photo).first { it.visibleBounds.top > h / 5 }.click(); settle(1200)
        find(By.text(Pattern.compile("(Add|Done|추가|완료).*"))).click(); settle(2500)
    }
    private fun startWrite() {
        open("/style"); tap(By.desc("스타일 올리기")); if (look(t("새로 쓰기")) != null) tap(t("새로 쓰기"))
        tap(t("사진")); settle(1500); pickPhoto(); find(t("다음"))
    }

    @Test fun 새글_이탈_세_버튼과_이어쓰기() {
        startWrite(); tap(t("다음")); find(t("상품 태그 추가하기")); toCompose()
        fields()[0].text = "쓰던 제목"; fields()[1].text = "쓰던 본문"; settle(); shot("write_new")
        // 단계마다 뒤로 — 값 유지
        back(); find(t("상품 태그 추가하기")); edgeBack(); find(t("최근 항목")); tap(t("다음")); find(t("상품 태그 추가하기")); toCompose()
        assertEquals("쓰던 제목", fields()[0].text); assertEquals("쓰던 본문", fields()[1].text)
        back(); back(); find(t("최근 항목"))
        val ask = t("이 화면을 나가시겠습니까? 작성 중인 내용은 그대로 유지됩니다.")
        // [취소] · 뒤로 = 머무름
        back(); find(ask); shot("leave_new"); tap(t("취소")); gone(ask); find(t("최근 항목"))
        edgeBack(); find(ask); back(); gone(ask); find(t("최근 항목"))
        tap(By.desc("닫기")); find(ask)
        // [나가기] = 남는다
        tap(t("나가기")); gone(t("최근 항목")); assertTrue(tabOn("스타일"))
        tap(By.desc("스타일 올리기")); find(t("이어 쓰기")); tap(t("이어 쓰기")); settle(1500)
        find(t("최근 항목")); tap(t("다음")); find(t("상품 태그 추가하기")); toCompose(); assertEquals("쓰던 제목", fields()[0].text); assertEquals("쓰던 본문", fields()[1].text)
        // [삭제하고 나가기] = 사라진다
        back(); back(); back(); find(ask); tap(t("삭제하고 나가기")); gone(t("최근 항목")); settle(1500)
        tap(By.desc("스타일 올리기")); find(t("사진")); assertNull("이어 쓰기를 묻지 않는다", look(t("이어 쓰기"))); back(); gone(t("사진"))
        assertFalse(StyleFlowStub.calls.any { it.startsWith("POST /style/posts ") })
    }

    @Test fun 글_상세_뒤로_스크롤_자리() {
        open("/style"); find(t("짧은 제목"))
        repeat(2) { device.swipe(w / 2, h * 3 / 4, w / 2, h / 3, 40); settle(600) }
        for ((how, go) in backs + ("위 바 ←" to { tap(By.desc("뒤로가기")) })) {
            val label = device.findObjects(By.textStartsWith("글 1")).first { it.visibleBounds.top in 700..(h - 500) }.text
            val was = find(t(label)).visibleBounds
            tap(t(label)); settle(1500); assertNull("$how 상세", look(t(label))); if (how == "시스템 백") shot("post_detail")
            go(); assertEquals(how, was, find(t(label)).visibleBounds); assertTrue(tabOn("스타일"))
        }
        // 연타해도 상세 하나 · 뒤로 연타해도 빈 화면이 아니다
        val label = device.findObjects(By.textStartsWith("글 1")).first { it.visibleBounds.top in 700..(h - 500) }
        val txt = label.text; val c = label.visibleCenter; device.click(c.x, c.y); device.click(c.x, c.y); settle(2000)
        val b = find(By.desc("뒤로가기")).visibleCenter; device.click(b.x, b.y); device.click(b.x, b.y); settle(2000)
        find(t(txt)); assertTrue(tabOn("스타일"))
        // 상세 → 작성자 → 글 → 차례로 뒤로
        tap(t(txt)); settle(1500); scrollFind(t("시험작성자")); tap(t("시험작성자")); settle(1500); shot("author_page"); back(); settle(); scrollFind(t("본문", true)); back(); find(t(txt))
    }
    private fun t(x: String, starts: Boolean) = if (starts) By.text(Pattern.compile(Pattern.quote(x) + ".*", Pattern.DOTALL)) else By.text(x)

    @Test fun 글_상세_댓글_시트는_시트만() {
        open("/style"); route("style/post/102"); settle(1500)
        scrollFind(By.text(Pattern.compile(".*댓글.*"))).click(); settle(1500); shot("comments"); back(); if (look(By.desc("뒤로가기")) == null) back()
        scrollFind(t("본문", true)); back(); assertTrue(tabOn("스타일"))
    }
}
