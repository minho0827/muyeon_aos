package com.muyeon.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.ailesson.debug.AiLessonDebugActivity
import com.muyeon.app.ui.ailesson.debug.AiLessonStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-16 AI 레슨 만들기 — 운영 서버 없이(디버그 AiLessonDebugActivity + 가짜 서버 AiLessonStub) 진짜 '내 레슨' 화면부터 등록까지.
 *   전체 흐름 · 빈 목록 · 오류 재시도 · 네트워크 실패 · 화면마다 시스템 뒤로 · 나가기 팝업 3버튼 · 10줄 이상 본문 · 휠 잘못된 시간 · 가격 범위.
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/ai_*.png
 */
@RunWith(AndroidJUnit4::class)
class AiLessonDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val timeout = 10_000L

    private val exitTitle = By.text("이 화면을 나가시겠습니까?")

    private fun res(tag: String) = By.res(tag)
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "ai_$name.png")) }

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
    private fun settle() { device.waitForIdle(); Thread.sleep(700); fresh() }
    private fun back() { device.pressBack(); settle() }

    /** 본문을 밀어 [s] 가 보이게. */
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(12) {
            fresh()
            val o = device.findObject(s)
            if (o != null && o.visibleBounds.height() > 8 && o.visibleBounds.bottom < device.displayHeight * 0.86) return o
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25)
            Thread.sleep(400)
        }
        return find(s)
    }

    private fun open(vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, AiLessonDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras.forEach { (k, v) ->
            when (v) {
                is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Long -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v)
            }
        }
        ctx.startActivity(i)
        settle()
    }

    /** 내 레슨 → [AI 레슨 만들기] → AI로 만들기 → 템플릿 화면. */
    private fun toTemplates(vararg extras: Pair<String, Any>) {
        open(*extras)
        tap(res("lesson.ai.entry"))
        find(By.text("AI로 레슨 초안 만들기"))
        tap(By.text("AI로 만들기"))
        find(By.text("레슨 템플릿"))
    }

    private fun toInfo(vararg extras: Pair<String, Any>) {
        toTemplates(*extras)
        tap(res("ai.template.101"))
        tap(res("ai.templates.use"))
        find(res("ai.chip.career"))
    }

    private fun toDraft(vararg extras: Pair<String, Any>) {
        toInfo(*extras)
        scrollTo(res("ai.price.50000")); tap(res("ai.price.50000"))
        tap(res("ai.make"))
        find(res("ai.edit"), 20_000)
    }

    private fun price(tag: String) { scrollTo(res(tag)); tap(res(tag)) }

    private fun toCompose(vararg extras: Pair<String, Any>) {
        toDraft(*extras)
        register()
        find(res("ai.compose.title"))
    }

    /** ★ 12-17 [레슨으로 등록] → 글쓰기 화면에 AI 초안을 붙여 넣는 동안(잠금 칩) 기다린다. */
    private fun register() { tap(res("ai.register")); pasted() }
    private fun pasted() {
        if (maybe(res("ai.pasting"), 1_200) == null) return
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end) { fresh(); if (device.findObject(res("ai.pasting")) == null) { settle(); composeTop(); return }; Thread.sleep(300) }
        shot("paste_stuck"); error("붙여넣기 안 끝남")
    }
    /** 붙여 넣는 동안 맨 아래로 따라 내려가 있다 — 제목이 보이게 맨 위로. */
    private fun composeTop() {
        repeat(8) {
            fresh(); if (device.findObject(res("ai.compose.title")) != null) return
            device.swipe(device.displayWidth / 2, (device.displayHeight * 0.3).toInt(), device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), 20)
            Thread.sleep(300)
        }
    }
    /** 사진 탭에서 예시 사진 2장(3번 · 1번) 고르기. */
    private fun pickTwo() { tap(res("ai.tab.1")); tap(res("ai.photo.2")); tap(res("ai.photo.0")) }

    private fun rowCount(): Int { fresh(); return (0..12).count { device.findObject(res("ai.row.$it")) != null } }

    // ───────────────────────── 전체 흐름 ─────────────────────────

    @Test fun 전체흐름_템플릿부터_등록_300P() {
        open()
        find(res("lesson.ai.entry")); shot("01_my_lessons")
        tap(res("lesson.ai.entry")); find(By.text("AI로 만들기")); shot("02_entry_sheet")
        tap(By.text("AI로 만들기"))
        find(res("ai.template.101")); shot("03_templates")
        // 장르 탭 → 다른 목록, 돌아와 고르기.
        tap(res("ai.genre.contemporary")); find(res("ai.template.301"))
        tap(res("ai.genre.ballet")); tap(res("ai.template.101"))
        find(By.text("이 템플릿으로 만들기")); tap(res("ai.templates.use"))

        // 내 정보 확인 — 칩 X → 바로 빠짐 → 되돌리기.
        find(res("ai.chip.career")); shot("04_info")
        tap(res("ai.chip.career.remove"))
        gone(res("ai.chip.career"))
        find(By.text("경력 삭제")); shot("05_chip_removed_toast")
        tap(By.text("되돌리기"))
        find(res("ai.chip.career"))

        // 레슨 시간 줄 X → 되돌리기.
        assertEquals(3, rowCount())
        tap(res("ai.row.remove.0"))
        assertEquals(2, rowCount())
        tap(By.text("되돌리기"))
        assertEquals(3, rowCount())

        // 휠로 월요일 추가(기본 19:00~20:00).
        tap(res("ai.row.add")); find(By.text("레슨 시간 추가")); find(By.text("레슨 시작 시간")); find(By.text("레슨 종료 시간"))
        tap(res("ai.wheel.day.1")); shot("06_wheel_add")
        tap(res("ai.wheel.ok"))
        gone(By.text("레슨 시간 추가"))
        assertEquals(4, rowCount())

        // 반복 매주 → 8주 후.
        tap(scrollTo(res("ai.repeat")).let { res("ai.repeat") })
        tap(res("ai.repeat.weekly"))
        tap(scrollTo(res("ai.repeat.end")).let { res("ai.repeat.end") })
        tap(res("ai.end.w8"))
        assertEquals("8주 후", find(res("ai.repeat.end.value")).text)
        assertTrue(find(res("ai.summary.head")).text.contains("예약 칸 32개"))
        shot("07_repeat_weekly_8")

        // 가격 칩 → [레슨 템플릿 만들기].
        tap(scrollTo(res("ai.price.50000")).let { res("ai.price.50000") })
        tap(res("ai.make"))
        find(res("ai.edit"), 20_000); shot("08_draft")
        assertEquals(1, AiLessonStub.count("POST /lesson-templates/101/draft"))

        // 수정 → 제목 고침 + 소개만 다시 쓰기 → 완료.
        tap(res("ai.edit"))
        find(res("ai.field.title")).text = "고친 레슨 제목"
        settle()
        tap(res("ai.rewrite.description"))
        find(has("다시 쓴 description"))
        shot("09_edit_rewrite")
        tap(res("ai.edit"))
        find(By.text("AI 레슨 초안 · 수정함"))
        assertEquals("고친 레슨 제목", find(res("ai.draft.title")).text)
        assertEquals(1, AiLessonStub.count("POST /lesson-templates/drafts/"))

        // 사진 탭 — 누른 순서 번호.
        tap(res("ai.tab.1"))
        tap(res("ai.photo.2")); tap(res("ai.photo.0"))
        find(By.desc("사진 1")); find(By.desc("사진 2")); shot("10_photos_picked")
        // ★ 12-17 [앨범에서 올리기] 칸 = 정사각형 · 첫 사진 칸과 같은 크기
        val album = find(res("ai.photos.album")).visibleBounds
        val cell = find(res("ai.photo.0")).visibleBounds
        assertTrue("정사각형 ${album.width()}x${album.height()}", kotlin.math.abs(album.width() - album.height()) <= 1)
        assertTrue("사진 칸과 같은 크기 $album / $cell", kotlin.math.abs(album.width() - cell.width()) <= 1 && kotlin.math.abs(album.height() - cell.height()) <= 1)
        // 앨범에서 올리기 → 시스템 사진 고르기 창이 열린다 → 뒤로.
        tap(res("ai.photos.album"))
        assertTrue("사진 고르기 창", device.wait(Until.gone(res("ai.photos.album")), 5_000))
        shot("11_system_picker")
        back()
        find(res("ai.photos.album"))

        // 홍보 문구.
        tap(res("ai.tab.2")); find(res("ai.promo.text")); shot("12_promo")

        // 레슨으로 등록 → 새 레슨.
        register()
        assertEquals("고친 레슨 제목", find(res("ai.compose.title")).text)
        assertEquals("2/10", find(res("ai.compose.count")).text)
        assertTrue(find(res("ai.compose.body")).text.contains("다시 쓴 description"))
        shot("13_compose")

        // 설정 시트 — 1회 가격 직접 입력(범위·단위 오류 → 정상).
        tap(res("ai.compose.settings")); find(By.text("레슨 설정")); shot("14_settings")
        tap(res("ai.set.price")); tap(res("ai.price.custom"))
        find(res("ai.price.input")).text = "5000"; settle()
        assertEquals("1만원 ~ 100만원", find(res("ai.price.rule")).text)
        find(res("ai.price.input")).text = "45500"; settle()
        assertEquals("1,000원 단위로 입력", find(res("ai.price.rule")).text)
        shot("15_price_error")
        find(res("ai.price.input")).text = "45000"; settle()
        assertEquals("1만원 ~ 100만원 · 1,000원 단위", find(res("ai.price.rule")).text)
        find(By.text("45,000원")); shot("16_price_ok")
        // 키보드 → 시트 닫기.
        if (maybe(res("ai.settings"), 500) != null) back()
        if (maybe(res("ai.settings"), 500) != null) back()
        gone(res("ai.settings"))

        // 올리기 → 내 레슨 + 300P 토스트.
        tap(res("ai.submit"))
        find(has("레슨 등록 +300P"), 15_000); shot("17_done_300P")
        find(By.text("AI로 만든 레슨"))
        val body = checkNotNull(AiLessonStub.lastCreateBody())
        assertEquals(101, body.getInt("templateId"))
        assertTrue(body.get("aiDraftId") is String)
        assertEquals(45000, body.getInt("price"))
        assertEquals(8, body.getInt("repeatWeeks"))
        assertEquals("REGULAR", body.getString("lessonKind"))
        assertEquals("PUBLIC", body.getString("status"))
        assertTrue(body.getBoolean("acceptRequests"))
        assertEquals(4, body.getJSONArray("schedule").length())
        assertEquals(2, body.getJSONArray("images").length())
        assertEquals("고친 레슨 제목", body.getString("title"))
        assertEquals("발레", body.getString("genre"))
    }

    // ───────────────────────── 예외 ─────────────────────────

    @Test fun 스위치꺼짐_버튼없음() {
        open("templates" to "off")
        find(By.text("새 레슨 개설").let { By.text(Pattern.compile("새 (레슨 개설|수업 등록)")) })
        assertNull(maybe(res("lesson.ai.entry"), 2_500))
        shot("20_switch_off")
    }

    @Test fun 빈_템플릿목록() {
        toTemplates("templates" to "empty")
        find(By.text("템플릿 없음")); shot("21_empty")
        assertFalse(find(res("ai.templates.use")).isEnabled)
    }

    @Test fun 오류_다시시도() {
        toTemplates("templatesFail" to "error")
        find(By.text("템플릿 불러오기 실패")); find(By.text("서버 점검 중")); shot("22_error")
        tap(res("ai.retry"))
        find(res("ai.template.101"))
        assertEquals(3, AiLessonStub.calls.count { it == "GET /lesson-templates" })
    }

    @Test fun 네트워크실패_템플릿과_초안() {
        toTemplates("templatesFail" to "network", "draftFail" to "network")
        find(By.text("네트워크 연결 확인")); shot("23_offline")
        tap(res("ai.retry"))
        tap(res("ai.template.101")); tap(res("ai.templates.use"))
        price("ai.price.skip"); tap(res("ai.make"))
        find(By.text("AI 초안 만들기 실패")); find(By.text("네트워크 연결 확인")); shot("24_draft_offline")
        tap(res("ai.retry"))
        find(res("ai.edit"), 20_000)
    }

    @Test fun 화면마다_시스템뒤로() {
        // 템플릿 → 내 레슨
        toTemplates()
        back(); find(res("lesson.ai.entry"))
        // 내 정보 → 템플릿
        tap(res("lesson.ai.entry")); tap(By.text("AI로 만들기"))
        tap(res("ai.template.101")); tap(res("ai.templates.use")); find(res("ai.chip.career"))
        back(); find(res("ai.template.101"))
        // 만드는 중(4초) → 내 정보
        open("draftDelay" to 4_000L)
        tap(res("lesson.ai.entry")); tap(By.text("AI로 만들기"))
        tap(res("ai.template.101")); tap(res("ai.templates.use"))
        price("ai.price.50000"); tap(res("ai.make"))
        find(res("ai.generating")); shot("25_generating")
        back(); find(res("ai.make")); assertNotNull(maybe(By.text("내 정보 확인")))
        // 초안 → 내 정보
        tap(res("ai.make")); find(res("ai.edit"), 20_000)
        back(); find(res("ai.make")); assertNotNull(maybe(By.text("내 정보 확인")))
        // 새 레슨(고친 것 없음) → 초안, 팝업 없음
        tap(res("ai.make")); find(res("ai.edit"), 20_000)
        register(); find(res("ai.compose.title"))
        back()
        assertNull(maybe(exitTitle, 1_000))
        find(res("ai.edit"))
    }

    @Test fun 나가기팝업_3버튼() {
        toCompose()
        find(res("ai.compose.title")).text = "임시 제목"; settle()
        // 취소 = 그대로
        back(); find(exitTitle); shot("26_exit_popup")
        tap(By.text("취소")); gone(exitTitle)
        assertEquals("임시 제목", find(res("ai.compose.title")).text)
        // 나가기 = 초안으로, 다시 열면 이어서
        tap(res("ai.top.back")); find(exitTitle); tap(By.text("나가기"))
        find(res("ai.edit"))
        register()
        assertEquals("임시 제목", find(res("ai.compose.title")).text)
        // 삭제하고 나가기 = 버림
        back(); find(exitTitle); tap(By.text("삭제하고 나가기"))
        find(res("ai.edit"))
        register()
        assertEquals("성인 취미 발레 입문", find(res("ai.compose.title")).text)
    }

    @Test fun 임시저장_앱다시열면_새레슨부터() {
        toCompose()
        find(res("ai.compose.title")).text = "남겨 둘 제목"; settle()
        back(); tap(By.text("나가기"))
        find(res("ai.edit"))
        // 앱을 새로 연 것처럼 — 임시 저장 남기고 다시 진입.
        open("keepDraft" to true)
        tap(res("lesson.ai.entry")); tap(By.text("AI로 만들기"))
        assertEquals("남겨 둘 제목", find(res("ai.compose.title")).text)
        shot("27_resume_draft")
        back(); tap(By.text("삭제하고 나가기"))
        find(res("lesson.ai.entry"))
    }

    @Test fun 열줄이상_본문() {
        toCompose("long" to true)
        val body = find(res("ai.compose.body"))
        assertTrue(body.text.contains("12 번째 줄 아주아주긴단어슈퍼울트라롱단어플리에턴아웃그랑바뜨망"))
        assertTrue(body.text.lines().size >= 12)
        shot("28_long_body")
        scrollTo(res("ai.compose.settings"))
        shot("29_long_body_scrolled")
    }

    @Test fun 휠_잘못된시간_확인꺼짐() {
        toInfo()
        scrollTo(res("ai.row.add")); tap(res("ai.row.add")); find(By.text("레슨 시간 추가")); Thread.sleep(800)
        find(res("ai.wheel.eh"))
        // 끝(06시)에 닿은 뒤에도 계속 밀기 — 시트가 닫히면 안 됨.
        repeat(6) { find(res("ai.wheel.eh")).swipe(Direction.DOWN, 1f); Thread.sleep(500); fresh() }
        assertNotNull("휠 끝까지 밀어도 시트 그대로", maybe(By.text("레슨 시간 추가")))
        settle()
        find(By.text("종료 시간은 시작 시간 이후로")); shot("30_wheel_invalid")
        val ok = find(res("ai.wheel.ok"))
        assertFalse(ok.isEnabled)
        ok.click(); settle()
        assertNotNull("시트 그대로", device.findObject(By.text("레슨 시간 추가")))
        back()
        assertEquals(3, rowCount())
    }

    @Test fun 가격없이_올리기_설정시트열림_포인트꺼짐이면_토스트없음() {
        toInfo("reward" to false)
        price("ai.price.skip"); tap(res("ai.make")); find(res("ai.edit"), 20_000)
        register(); find(res("ai.compose.title"))
        tap(res("ai.submit"))
        // 토스트는 시트 아래에 깔리므로, 시트 안 '입력 필요' 표시로 확인.
        find(res("ai.settings")); find(By.text("입력 필요")); shot("31_need_price")
        tap(res("ai.price.60000"))
        back(); gone(res("ai.settings"))
        tap(res("ai.submit"))
        find(By.text("AI로 만든 레슨"), 15_000)
        assertNull(maybe(has("레슨 등록 +"), 2_000))
        assertEquals(60000, checkNotNull(AiLessonStub.lastCreateBody()).getInt("price"))
    }

    @Test fun 반복안함_이번주_날짜로_보냄() {
        toCompose()
        tap(res("ai.compose.settings")); tap(res("ai.set.price")); tap(res("ai.price.40000"))
        back(); gone(res("ai.settings"))
        tap(res("ai.submit"))
        find(By.text("AI로 만든 레슨"), 15_000)
        val body = checkNotNull(AiLessonStub.lastCreateBody())
        assertEquals("ONEDAY", body.getString("lessonKind"))
        assertEquals(3, body.getJSONArray("schedule").length())
        assertTrue(body.getJSONArray("schedule").getJSONObject(0).has("date"))
        assertFalse(body.has("repeatWeeks"))
    }

    // ───────────────────────── 규칙 점검(뒤로 상태 · 탭 밀기 · 새로고침 · 연타 · 큰 글자) ─────────────────────────

    private fun doubleTap(s: BySelector) {
        val c = find(s).visibleCenter
        device.click(c.x, c.y); device.click(c.x, c.y); device.click(c.x, c.y)
        settle()
    }

    @Test fun 장르탭_누르기와_좌우밀기_동기화() {
        toTemplates()
        assertTrue(find(res("ai.genre.ballet")).isSelected)
        tap(res("ai.genre.contemporary"))
        find(res("ai.template.301")); assertTrue(find(res("ai.genre.contemporary")).isSelected)
        assertFalse(find(res("ai.genre.ballet")).isSelected)
        // 오른쪽으로 밀기 → 발레
        find(res("ai.templates.list.contemporary")).swipe(Direction.RIGHT, 0.8f); settle()
        find(res("ai.template.101")); assertTrue(find(res("ai.genre.ballet")).isSelected)
        // 왼쪽으로 밀기 → 현대무용
        find(res("ai.templates.list.ballet")).swipe(Direction.LEFT, 0.8f); settle()
        find(res("ai.template.301")); assertTrue(find(res("ai.genre.contemporary")).isSelected)
        shot("40_genre_swipe")
    }

    @Test fun 템플릿목록_당겨서새로고침() {
        toTemplates()
        tap(res("ai.template.102"))
        val before = AiLessonStub.calls.count { it == "GET /lesson-templates" }
        find(res("ai.templates.list.ballet")).swipe(Direction.DOWN, 0.9f)
        Thread.sleep(1_500); settle()
        assertEquals(before + 1, AiLessonStub.calls.count { it == "GET /lesson-templates" })
        assertTrue("고른 템플릿 유지", find(res("ai.template.102")).isChecked)
        shot("41_pull_refresh")
    }

    @Test fun 뒤로가기_화면마다_상태유지_중복없음() {
        toTemplates()
        tap(res("ai.genre.contemporary")); tap(res("ai.template.301")); tap(res("ai.templates.use"))
        find(res("ai.chip.career"))
        // 내 정보 → 템플릿: 현대무용 탭 · 301 선택 그대로
        back()
        assertTrue(find(res("ai.genre.contemporary")).isSelected)
        assertTrue(find(res("ai.template.301")).isChecked)
        shot("42_back_templates_kept")
        tap(res("ai.genre.ballet")); tap(res("ai.template.101")); tap(res("ai.templates.use"))
        // 칩 · 시간 줄 빼고 초안까지
        tap(res("ai.chip.career.remove")); gone(res("ai.chip.career"))
        tap(res("ai.row.remove.0")); assertEquals(2, rowCount())
        price("ai.price.50000"); tap(res("ai.make")); find(res("ai.edit"), 20_000)
        tap(res("ai.edit")); find(res("ai.field.title")).text = "뒤로 확인 제목"; settle(); tap(res("ai.edit"))
        tap(res("ai.tab.1")); tap(res("ai.photo.1"))
        // 초안 → 새 레슨(고친 것 없음) → 뒤로: 초안 수정 · 사진 선택 그대로
        register(); find(res("ai.compose.title"))
        tap(res("ai.top.back"))
        assertNull(maybe(exitTitle, 1_000))
        find(By.desc("사진 1"))
        tap(res("ai.tab.0")); assertEquals("뒤로 확인 제목", find(res("ai.draft.title")).text)
        shot("43_back_draft_kept")
        // 초안 → 내 정보: 뺀 칩 · 시간 줄 그대로
        back()
        find(res("ai.make"))
        assertNull(maybe(res("ai.chip.career"), 1_000))
        scrollTo(res("ai.row.add")); assertEquals(2, rowCount())
        shot("44_back_info_kept")
        // 내 정보 → 템플릿 → 내 레슨: 뒤로 한 번에 한 화면(중복 없음)
        back(); find(res("ai.template.101"))
        back(); find(res("lesson.ai.entry"))
    }

    @Test fun 연타_화면중복없음_요청한번() {
        open()
        tap(res("lesson.ai.entry"))
        doubleTap(By.text("AI로 만들기"))
        tap(res("ai.template.101"))
        doubleTap(res("ai.templates.use"))
        find(res("ai.chip.career"))
        price("ai.price.50000")
        doubleTap(res("ai.make"))
        find(res("ai.edit"), 20_000)
        assertEquals(1, AiLessonStub.count("POST /lesson-templates/101/draft"))
        doubleTap(res("ai.register")); pasted()
        find(res("ai.compose.title"))
        // 새 레슨 → 뒤로 한 번 = 초안(새 레슨이 두 번 쌓이지 않음)
        back(); find(res("ai.edit"))
        // 다시 만들기 연타 = 요청 한 번 더
        doubleTap(res("ai.redo"))
        find(res("ai.edit"), 20_000)
        assertEquals(2, AiLessonStub.count("POST /lesson-templates/101/draft"))
        back(); find(res("ai.make"))
        // 내 정보 → 뒤로 = 템플릿(내 정보 중복 없음)
        back(); find(res("ai.template.101"))
        // 올리기 연타 = 등록 한 번
        tap(res("ai.templates.use")); price("ai.price.50000"); tap(res("ai.make")); find(res("ai.edit"), 20_000)
        register()
        doubleTap(res("ai.submit"))
        find(By.text("AI로 만든 레슨"), 15_000)
        assertEquals(1, AiLessonStub.count("POST /lesson-products "))
    }

    // ───────────────────────── ★ 12-17 AI 초안 붙여넣기 · 글 · 사진 블록 ─────────────────────────

    @Test fun 레슨으로등록_AI초안_붙여넣기_순서_잠금() {
        toDraft()
        pickTwo()
        tap(res("ai.register"))
        // 붙여 넣는 동안 칩 + 잠금(사진 버튼 · 올리기 눌러도 그대로)
        assertEquals("AI 초안 붙여넣는 중", find(res("ai.pasting.chip"), 3_000).text)
        shot("30_pasting")
        pasted()
        find(has("AI 초안 붙여넣기 완료"), 4_000)
        // 순서: 제목 → 소개 → 사진1 → 이런 분께 → 사진2 → 커리큘럼 · 준비물 (사진 2장)
        assertEquals("성인 취미 발레 입문", find(res("ai.compose.title")).text)
        assertTrue(find(res("ai.compose.body")).text.isNotBlank())
        scrollTo(res("ai.compose.image.0"))
        assertTrue(scrollTo(res("ai.compose.text.2")).text.contains("처음 배우는 성인"))
        scrollTo(res("ai.compose.image.1"))
        val cur = scrollTo(res("ai.compose.text.4")).text
        assertTrue(cur.contains("바 기초")); assertTrue(cur.contains("레오타드"))
        shot("31_pasted")
        // 고친 것 없음 → 뒤로 = 팝업 없이 초안, 다시 열면 다시 붙여넣지 않는다
        back(); assertNull(maybe(exitTitle, 800)); find(res("ai.register")) // 사진 탭에 머문 초안 화면
        tap(res("ai.register"))
        assertNull(maybe(res("ai.pasting"), 1_200))
        assertEquals("성인 취미 발레 입문", find(res("ai.compose.title")).text)
    }

    @Test fun 붙여넣는중_뒤로_바로완성() {
        toDraft("long" to true)
        tap(res("ai.register"))
        find(res("ai.pasting"), 3_000)
        back()
        gone(res("ai.pasting"))
        assertEquals("성인 취미 발레 입문", find(res("ai.compose.title")).text)
        assertTrue(find(res("ai.compose.body")).text.lines().size >= 12)
    }

    @Test fun 글쓰기_사진넣기_가운데_커서뒤_길게누르기_삭제되돌리기() {
        toDraft("picks" to 1)
        pickTwo()
        register()
        // 첫 글 칸에 커서 → 사진 1장 = 첫 글 바로 뒤
        find(res("ai.compose.body")).click(); settle()
        tap(res("ai.compose.photo"))
        assertEquals("3/10", find(res("ai.compose.count")).text)
        Thread.sleep(1_200); fresh()
        // 0 글 · 1 새 사진 · 2 빈 글(커서) · 3 사진 ...
        assertTrue(find(res("ai.compose.text.2")).isFocused)
        shot("32_insert_middle")
        // 길게 누르기 → 시트 · 테두리
        val c = scrollTo(res("ai.compose.image.0")).visibleCenter
        device.swipe(c.x, c.y, c.x + 1, c.y + 1, 200); settle() // 길게 누르기(약 1초)
        find(res("blocks.menu")) // 선택 테두리는 시트 창 아래 — 캡처로 확인
        shot("33_long_press_sheet")
        tap(res("blocks.menu.delete"))
        assertEquals("2/10", find(res("ai.compose.count")).text)
        tap(By.text("되돌리기"))
        assertEquals("3/10", find(res("ai.compose.count")).text)
    }
}
