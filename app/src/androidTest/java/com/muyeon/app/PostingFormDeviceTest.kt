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
import com.muyeon.app.ui.cover.debug.CoverStub
import com.muyeon.app.ui.jobposting.power.debug.PowerStub
import com.muyeon.app.ui.postingai.debug.PostingAiStub
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-24 채용공고 한 페이지 + 채용 · 대타 AI로 쓰기 + 나가기(임시저장 · 삭제) + 이어 쓰기. 가짜 서버(PostingAiStub · CoverStub).
 *   캡처: /sdcard/Android/data/com.muyeon.app/files/pform_*.png
 */
@RunWith(AndroidJUnit4::class)
class PostingFormDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)

    private fun res(t: String) = By.res(t)
    private fun resLike(p: String) = By.res(Pattern.compile(p))
    private fun has(part: String) = By.text(Pattern.compile(".*" + Pattern.quote(part) + ".*", Pattern.DOTALL))
    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun shot(n: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "pform_$n.png")) }
    private fun settle(ms: Long = 600) { device.waitForIdle(); Thread.sleep(ms); fresh() }
    private fun find(s: BySelector, t: Long = 10_000): UiObject2 {
        val end = System.currentTimeMillis() + t
        while (System.currentTimeMillis() < end) { device.wait(Until.findObject(s), 600)?.let { return it }; fresh() }
        shot("fail_" + System.currentTimeMillis()); error("$s 없음")
    }
    private fun maybe(s: BySelector, t: Long = 1_200) = device.wait(Until.findObject(s), t)
    private fun gone(s: BySelector) = assertTrue("$s 남아 있음", device.wait(Until.gone(s), 10_000))
    private fun tap(s: BySelector) {
        repeat(4) { try { find(s).click(); settle(); return } catch (_: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300); fresh() } }
        find(s).click(); settle()
    }
    private fun swipe(up: Boolean) {
        val x = device.displayWidth - 12; val a = (device.displayHeight * .70).toInt(); val b = (device.displayHeight * .42).toInt()
        if (up) device.swipe(x, a, x, b, 100) else device.swipe(x, b, x, a, 100)
        device.waitForIdle(); Thread.sleep(500); fresh()
    }
    /** 아래 고정 줄 위, 위 제목 줄 아래에 보일 때까지. */
    private fun see(s: BySelector): UiObject2 {
        fun ok() = device.findObject(s)?.takeIf { val v = it.visibleBounds; v.height() > 10 && v.top > device.displayHeight * .1 && v.bottom <= (device.findObject(res("job.submit"))?.visibleBounds?.top ?: (device.displayHeight * .8).toInt()) }
        repeat(18) { fresh(); ok()?.let { return it }; swipe(true) }
        repeat(26) { ok()?.let { return it }; swipe(false) }
        return find(s)
    }
    private fun tapSee(s: BySelector) { see(s).click(); settle() }

    private fun open(screen: String, vararg extras: Pair<String, Any>) {
        val i = Intent(ctx, PointsDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("screen", screen)
        extras.forEach { (k, v) -> when (v) { is String -> i.putExtra(k, v); is Int -> i.putExtra(k, v); is Boolean -> i.putExtra(k, v); is Long -> i.putExtra(k, v) } }
        ctx.startActivity(i); settle(1_200)
    }
    private fun ai(kind: String) = PostingAiStub.calls.filter { it.startsWith("POST /posting-ai/$kind") }
    private fun saved() = CoverStub.saved.toList()
    private fun json(line: String) = JSONObject(line.substring(line.indexOf('{')))
    private val exitTitle = By.text("이 화면을 나가시겠습니까?")

    private fun makeJobText() {
        tapSee(res("postingAi.open"))
        find(By.text("AI로 공고 작성"))
        tap(By.text("밝은 에너지"))
    }

    @Test fun a_채용_한페이지_AI로쓰고_등록() {
        open("coverJob", "balance" to 5000L, "prefill" to "power-demo", "power" to false)
        find(By.text("채용공고 등록")); find(By.text("모집 정보"))
        assertNull("단계 버튼 없음", maybe(By.text("다음"), 500))
        shot("01_top")
        see(res("job.time")); shot("02_work")
        tapSee(res("postingAi.open"))
        find(By.text("AI로 공고 작성")); find(has("발레")); shot("03_pick")
        assertTrue("장르가 칩 요청에 실린다", PostingAiStub.calls.any { it.startsWith("GET /posting-ai/job") && "발레" in it })
        val before = device.findObjects(resLike("postingAi\\.chip\\..*")).mapNotNull { it.resourceName }
        tap(By.text("밝은 에너지"))
        tap(res("postingAi.refresh")); shot("04_refresh")
        val after = device.findObjects(resLike("postingAi\\.chip\\..*")).mapNotNull { it.resourceName }
        assertNotEquals("새로고침하면 다른 칩", before, after)
        find(By.text("밝은 에너지"))
        tap(res("postingAi.make"))
        find(By.text("AI가 작성한 공고"), 20_000); settle(); shot("05_result")
        assertEquals(1, ai("job").size)
        assertTrue(ai("job")[0], "\"chipIds\":[100]" in ai("job")[0] && "발레" in ai("job")[0])
        tap(res("postingAi.put"))
        find(By.text("바꾸기")); shot("06_replace"); tap(By.text("바꾸기"))
        gone(res("postingAi.sheet")); see(has("이런 분을 찾아요")); shot("07_filled")
        see(res("job.photos")); shot("08_photos")
        tapSee(res("job.more")); see(res("job.moreFields")); shot("09_more")
        tap(res("job.submit"))
        find(res("debug.cover.saved"))
        val body = json(saved().single { it.startsWith("POST /jobs") })
        assertEquals("OPEN", body.getString("status")); assertEquals(901, body.getInt("aiRunId"))
        assertEquals("직접 쓴(미리 채운) 제목은 그대로", "발레 강사 모집 · 강남 성인반", body.getString("title"))
        assertTrue(body.toString(), "이런 분을 찾아요" in body.toString())
    }

    @Test fun b_빠진칸이면_그칸으로() {
        open("coverJob", "power" to false)
        see(res("job.photos"))
        tap(res("job.submit"))
        assertTrue("장르로 올라감", find(By.text("발레")).visibleBounds.top > 0)
        find(By.text("필수 항목이에요")); shot("10_missing")
        assertTrue(saved().isEmpty())
        tap(By.text("발레"))
        see(has("발레 강사 구해요")); shot("11_auto_title")
    }

    @Test fun c_나가기_3버튼_임시저장() {
        open("coverJob", "power" to false)
        device.pressBack(); settle()
        assertNull("바뀐 게 없으면 바로 나간다", maybe(By.text("채용공고 등록"), 800))
        open("coverJob", "power" to false)
        tap(By.text("발레"))
        device.pressBack(); find(exitTitle); shot("12_exit")
        tap(By.text("취소")); gone(exitTitle); find(By.text("채용공고 등록"))
        device.pressBack(); find(exitTitle); tap(By.text("나가기"))
        find(res("debug.cover.saved"))
        val b = json(saved().single { it.startsWith("POST /jobs") })
        assertEquals("DRAFT", b.getString("status")); assertEquals("", b.getString("region")); assertEquals("발레 강사 구해요", b.getString("title"))
        open("coverJob", "power" to false, "keepDraft" to true)
        assertNull("저장했으니 이어 쓰기 묻지 않음", maybe(By.text("작성 중인 공고가 있어요"), 1_000))
    }

    @Test fun d_갑자기_꺼져도_이어쓰기() {
        open("coverJob", "power" to false)
        tap(By.text("발레")); settle()
        open("coverJob", "power" to false, "keepDraft" to true)
        find(By.text("작성 중인 공고가 있어요")); shot("13_resume")
        tap(By.text("이어서 작성")); see(has("발레 강사 구해요"))
        open("coverJob", "power" to false, "keepDraft" to true)
        tap(By.text("삭제하고 새로 작성")); settle()
        device.pressBack(); settle()
        assertNull("새로 쓰기는 빈 화면", maybe(exitTitle, 800))
    }

    @Test fun e_임시저장공고_등록하면_공개_삭제하면_지움() {
        open("jobEdit", "id" to 602)
        see(res("job.photo.cover")); shot("14_draft_edit")
        assertEquals(1, device.findObjects(res("job.photo.cover")).size)
        tapSee(res("job.photo.remove"))
        device.pressBack(); find(exitTitle); tap(By.text("삭제하고 나가기"))
        find(res("debug.cover.saved"))
        assertTrue(PostingAiStub.calls.any { it.startsWith("DELETE /me/postings/JOB/602") })
        assertTrue(saved().isEmpty())
    }

    @Test fun f_마감공고_고쳐도_마감그대로() {
        open("jobEdit", "id" to 603)
        find(By.text("채용공고 수정")); see(By.text("09:35")); shot("15_closed_time")
        see(res("job.photos"))
        tapSee(res("job.more"))
        val f = see(By.clazz("android.widget.EditText")); f.text = "학원"; settle()
        device.pressBack(); settle(); if (maybe(exitTitle, 500) == null) { device.pressBack(); settle() }
        find(exitTitle); find(By.text("저장 안 하고 나가기")); shot("16_exit_published")
        tap(By.text("저장하고 나가기"))
        find(res("debug.cover.saved"))
        val b = json(saved().single { it.startsWith("PATCH /jobs/603") })
        assertEquals("CLOSED", b.getString("status")); assertEquals("09:35 ~ 11:05", b.getString("time"))
        assertTrue("사진 그대로", "03.jpg" in b.toString() && "04.jpg" in b.toString())
    }

    @Test fun g_AI_실패_부족_꺼짐() {
        open("coverJob", "power" to false, "prefill" to "power-demo", "postingAi" to "fail", "balance" to 5000L)
        makeJobText(); tap(res("postingAi.make"))
        find(res("postingAi.make"), 15_000); assertEquals(1, ai("job").size); shot("17_fail")
        open("coverJob", "power" to false, "prefill" to "power-demo", "balance" to 100L)
        tapSee(res("postingAi.open")); find(has("P 부족")); shot("18_short")
        assertTrue(ai("job").isEmpty())
        open("coverJob", "power" to false, "prefill" to "power-demo", "postingAi" to "off")
        see(By.text("공고 내용")); assertNull("꺼짐이면 버튼 없음", maybe(By.text("AI로 쓰기 · 500P"), 800))
        assertFalse(PowerStub.on)
    }

    @Test fun h_대타_AI와_임시저장() {
        open("coverSub", "balance" to 5000L)
        tapSee(By.text("발레"))
        tapSee(res("postingAi.open")); find(By.text("AI로 공고 작성")); tap(By.text("밝은 에너지")); shot("19_sub_pick")
        tap(res("postingAi.make")); find(By.text("AI가 작성한 공고"), 20_000); settle(); tap(res("postingAi.put"))
        see(has("이런 분을 찾아요")); shot("20_sub_filled")
        assertEquals(1, ai("sub").size)
        device.pressBack(); find(exitTitle); tap(By.text("나가기")); find(res("debug.cover.saved"))
        val b = json(saved().single { it.startsWith("POST /subs") })
        assertEquals("DRAFT", b.getString("status")); assertEquals(901, b.getInt("aiRunId"))
        assertFalse("빈 칸은 보내지 않는다", b.has("target") || b.has("classDate") || b.has("classTime") || b.has("scheduleType"))
    }

    @Test fun i_대타_임시저장_삭제하고나가기_이어쓰기() {
        open("subEdit", "id" to 702)
        tapSee(By.text("한국무용"))
        device.pressBack(); find(exitTitle); tap(By.text("삭제하고 나가기")); find(res("debug.cover.saved"))
        assertTrue(PostingAiStub.calls.any { it.startsWith("DELETE /me/postings/SUB/702") })
        open("coverSub"); tapSee(By.text("발레")); settle()
        open("coverSub", "keepDraft" to true)
        tap(By.text("이어서 작성"))
        device.pressBack(); find(exitTitle); tap(By.text("삭제하고 나가기")); settle()
        open("coverSub", "keepDraft" to true)
        assertNull(maybe(By.text("작성 중인 공고가 있어요"), 1_000))
        assertTrue("삭제하고 나가면 서버에 남기지 않음", saved().isEmpty())
    }

    @Test fun k_이미지로완성_금액_부족_주소검색() {
        open("coverJob", "power" to false, "picks" to 1, "balance" to 1000L)
        find(By.text("✨ 기존 공고 이미지로 완성")); find(By.text("이미지 첨부 · 300P")); shot("25_image_card")
        tap(res("aiImage.button"))
        // 읽은 값대로 버튼이 선택된다.
        listOf("발레", "취미반", "성인").forEach { t -> see(By.text(t)); assertTrue("$t 선택됨", device.findObjects(By.text(t)).any { o -> generateSequence(o) { it.parent }.take(3).any { it.isSelected || it.isChecked } }) }
        shot("35_image_chips")
        see(has("이미지에서 읽은 내용")); see(By.text("이미지 발레 강사 모집")); shot("26_image_done")
        assertTrue(PostingAiStub.calls.single { it.startsWith("POST /ai-autofill/job") }.contains("\"pay\":true"))
        open("coverJob", "power" to false, "balance" to 100L)
        tap(res("aiImage.button")); find(has("P 부족")); shot("28_image_short")
        assertTrue(PostingAiStub.calls.none { it.startsWith("POST /ai-autofill") })
    }

    /** ★ 12-24 학원명 · 주소 필수 — 프로필로 자동 채움, 없으면 그 칸으로, 카카오 주소 검색 시트. */
    @Test fun m_학원명_주소_필수_자동채움_주소검색() {
        open("coverJob", "power" to false, "prefill" to "power-demo")
        see(By.text("무용연 발레")); see(has("테헤란로 1")); shot("33_academy_filled")
        PostingAiStub.noAddress = true
        try {
            open("coverJob", "power" to false, "prefill" to "power-demo")
            tap(res("job.submit")); find(has("필수 항목이에요")); find(By.text("주소 검색")); shot("34_address_missing")
            assertTrue("주소 없이는 등록 안 됨", saved().none { it.startsWith("POST /jobs") })
            tap(By.text("주소 검색")); find(By.text("도로명·건물명 검색")); shot("27_address")
        } finally { PostingAiStub.noAddress = false }
    }

    /** ★ 12-24 한 페이지에서도 파워 공고 그대로 — 켜기 · 카드 미리보기 · 합계 · 확인 · 저장 본문 · 채용 목록 맨 위. */
    @Test fun l_파워공고_켜고등록_목록맨위노출() {
        open("coverJob", "balance" to 5000L, "prefill" to "power-demo", "power" to true, "powerSeen" to true)
        val toggle = see(res("power.toggle")); find(By.text("+300P")); shot("29_power_off")
        toggle.click(); settle(1_000)
        see(res("power.preview")); find(By.text("공고 200P + 파워 공고 300P")); shot("30_power_on")
        tap(res("job.submit"))
        find(res("power.confirm")); shot("31_power_confirm")
        tap(res("power.confirm.pay"))
        find(res("debug.cover.saved"))
        val body = JSONObject(PowerStub.sent.single())
        assertTrue(body.getBoolean("power")); assertTrue(body.toString(), body.getJSONObject("powerStyle").has("anim"))
        assertEquals("OPEN", body.getString("status"))
        open("hire", "power" to true)
        find(res("power.rail")); find(res("power.rail.901")); shot("32_power_rail")
        open("coverJob", "power" to false)
        see(res("job.more")); assertNull("스위치가 꺼지면 없음", maybe(res("power.section"), 500))
    }

    /** 만드는 중 뒤로가기는 닫히지 않는다(포인트가 빠졌는데 결과를 못 받는 일 없게). */
    @Test fun j_만드는중_뒤로() {
        open("coverJob", "power" to true, "powerSeen" to true, "prefill" to "power-demo", "postingAi" to "slow", "balance" to 5000L)
        tapSee(res("postingAi.open")); find(res("postingAi.make"))
        find(res("postingAi.make")).click(); Thread.sleep(900); device.pressBack() // 만드는 중(4초)에 누른다
        find(By.text("AI가 작성한 공고"), 20_000); settle(); shot("24_back_result")
    }
}
