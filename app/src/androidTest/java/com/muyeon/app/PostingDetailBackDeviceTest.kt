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
import com.muyeon.app.ui.main.MainActivity
import com.muyeon.app.ui.postingdetail.debug.PostingDetailStub
import com.muyeon.app.ui.postingdetail.debug.PostingDetailStub.Config
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * ★ 2026-12-10 공고 상세(채용·대타·공연) 뒤로가기 — 진짜 앱 화면 + 가짜 서버(PostingDetailStub). 운영 서버로 나가는 요청 없음.
 *   adb shell am instrument -w -e class com.muyeon.app.PostingDetailBackDeviceTest com.muyeon.app.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class PostingDetailBackDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private val jobTitle = By.text("공고 상세")
    private val subTitle = By.text("대타공고 상세")
    private val castingTitle = By.text("공연 공고 상세")
    private val apply = By.text("이력서로 지원하기")

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun settle(ms: Long = 900) { Thread.sleep(ms); fresh() }
    private fun shot(name: String) { device.takeScreenshot(java.io.File(ctx.getExternalFilesDir(null), "posting_$name.png")) }
    private fun find(s: BySelector): UiObject2 {
        repeat(20) { fresh(); device.wait(Until.findObject(s), 500)?.let { return it } }
        shot("fail"); throw AssertionError("$s 없음")
    }
    private fun gone(s: BySelector) { settle(); assertNull("$s 남아 있음", device.findObject(s)) }
    private fun tap(s: BySelector) = find(s).click()
    private fun part(t: String) = By.text(Pattern.compile(".*" + Pattern.quote(t) + ".*", Pattern.DOTALL))
    private fun bounds(s: BySelector): Rect = find(s).visibleBounds
    private fun count(call: String) = PostingDetailStub.calls.count { it == call || it.startsWith("$call ") }
    private fun swipeUp(times: Int = 1) = repeat(times) { device.swipe(540, 1700, 540, 900, 60); settle(700) }
    private fun back() { device.pressBack(); settle() }
    private fun edgeBack() { device.swipe(1, 1200, 540, 1200, 12); settle() }
    private fun topBack() { tap(By.desc("뒤로가기")); settle() }

    private fun open(path: String, c: Config = Config(loggedIn = true)) {
        instr.runOnMainSync { PostingDetailStub.install(); PostingDetailStub.reset(c) }
        ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_PATH, path).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        settle(3000)
    }

    /** 로그인이 필요한 목록 — 주소 대신 탭 위 화면 경로로(토큰 없이 열려고). */
    private fun openRoute(route: String) {
        instr.runOnMainSync {
            val a = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).filterIsInstance<MainActivity>().first()
            androidx.lifecycle.ViewModelProvider(a)[com.muyeon.app.ui.main.MainViewModel::class.java].openRoute(route)
        }
        settle(2000)
    }

    /** 화면 안에 다 보일 때까지 민다. */
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(25) {
            fresh()
            device.findObject(s)?.let { if (it.visibleBounds.bottom < 2100 && it.visibleBounds.top > 420) return it }
            device.swipe(540, 1500, 540, 1000, 60); Thread.sleep(500)
        }
        shot("fail"); throw AssertionError("$s 못 찾음")
    }

    /** 목록에서 [item] 을 열고 되돌아왔을 때 같은 자리인지 — 시스템 뒤로 · 위 바 뒤로 · 가장자리 밀기. */
    private fun listKeepsPlace(path: String, item: String, detail: BySelector, listCall: String, route: String? = null) {
        open(path)
        route?.let(::openRoute)
        scrollTo(By.text(item)); settle()
        for (go in listOf(::back, ::topBack, ::edgeBack)) {
            val was = bounds(By.text(item))
            val calls = count(listCall)
            tap(By.text(item)); find(detail); settle()
            go()
            assertEquals("$path 자리", was, bounds(By.text(item)))
            gone(detail)
            assertEquals("$path 다시 받지 않는다", calls, count(listCall))
        }
        shot("list_${item.take(2)}")
    }

    @Test fun 목록_채용() = listKeepsPlace("/jobs", "채용 공고 111", jobTitle, "GET /jobs/page")
    @Test fun 목록_대타() = listKeepsPlace("/subs", "대타 공고 118", subTitle, "GET /subs")
    @Test fun 목록_공연탭() = listKeepsPlace("/casting", "공연 공고 110", castingTitle, "GET /casting/page")
    @Test fun 목록_공연전체() = listKeepsPlace("/casting/all", "공연 공고 110", castingTitle, "GET /casting/page")
    @Test fun 목록_내지원() = listKeepsPlace("/home", "지원 공고 112", subTitle, "GET /me/applications/page", route = "myApplications")
    @Test fun 목록_찜() {
        open("/home"); (101..118).forEach { PostingDetailStub.scrapped += "SUB:$it" }
        openRoute("likes"); scrollTo(By.text("찜한 공고 112")); settle()
        val was = bounds(By.text("찜한 공고 112"))
        tap(By.text("찜한 공고 112")); find(subTitle); settle(); tap(By.desc("좋아요 취소")); find(By.desc("좋아요")); settle(); back()
        gone(By.text("찜한 공고 112")); assertNotNull(device.findObject(By.text("찜한 공고 111"))); shot("likes"); check(was.top > 0)
    }

    private fun stack(path: String, title: BySelector, prefix: String) {
        open(path); find(title)
        scrollTo(By.text("$prefix 103")); settle()
        val first = bounds(By.text("$prefix 103"))
        tap(By.text("$prefix 103")); find(title); settle(1500)
        scrollTo(By.text("$prefix 106")); settle()
        val second = bounds(By.text("$prefix 106"))
        tap(By.text("$prefix 106")); settle(1500); find(By.text("$prefix 106"))
        back(); assertEquals("둘째 자리", second, bounds(By.text("$prefix 106")))
        back(); assertEquals("첫째 자리", first, bounds(By.text("$prefix 103")))
        back(); gone(title)
        assertEquals("앱 안에 남는다", ctx.packageName, device.currentPackageName)
        shot("stack_$prefix")
    }

    @Test fun 비슷한공고_쌓고_차례로_뒤로_채용() = stack("/jobs/101", jobTitle, "채용 공고")
    @Test fun 비슷한공고_쌓고_차례로_뒤로_대타() = stack("/subs/101", subTitle, "대타 공고")
    @Test fun 비슷한공고_쌓고_차례로_뒤로_공연() = stack("/casting/101", castingTitle, "공연 공고")

    @Test fun 빠르게_두번_누르면_하나만() {
        for ((path, item, title) in listOf(Triple("/jobs", "채용 공고 101", jobTitle), Triple("/subs", "대타 공고 102", subTitle), Triple("/casting", "공연 공고 101", castingTitle))) {
            open(path)
            val c = find(By.text(item)).visibleCenter
            device.click(c.x, c.y); device.click(c.x, c.y)
            find(title); settle(1500); back(); gone(title); find(By.text(item))
        }
        open("/jobs/101"); val c = scrollTo(By.text("채용 공고 103")).visibleCenter
        device.click(c.x, c.y); device.click(c.x, c.y); settle(1500)
        back(); find(By.text("비슷한 공고")); back(); gone(jobTitle)
    }

    @Test fun 뒤로를_빠르게_두번_눌러도_빈_화면이_아니다() {
        for ((path, item, title) in listOf(Triple("/jobs", "채용 공고 101", jobTitle), Triple("/subs", "대타 공고 102", subTitle), Triple("/casting", "공연 공고 101", castingTitle))) {
            open(path); tap(By.text(item)); find(title); settle()
            val c = find(By.desc("뒤로가기")).visibleCenter
            device.click(c.x, c.y); device.click(c.x, c.y); settle(1500)
            gone(title); find(By.text(item))
        }
    }

    @Test fun 바로_열고_뒤로_홈() {
        for ((path, title) in listOf("/jobs/101" to jobTitle, "/subs/101" to subTitle, "/casting/101" to castingTitle)) {
            open(path); find(title); back(); gone(title)
            assertEquals(ctx.packageName, device.currentPackageName)
            find(By.text("홈")); shot("deeplink_${title.hashCode()}")
        }
    }

    @Test fun 다른_화면_다녀와도_자리와_찜() {
        open("/jobs/101"); find(jobTitle)
        tap(By.desc("좋아요")); find(By.desc("좋아요 취소"))
        assertEquals(1, count("POST /jobs/101/scrap"))
        scrollTo(By.text("학원 정보 더보기 ›")); settle()
        val was = bounds(By.text("학원 정보 더보기 ›"))
        fun same(what: String) { assertEquals(what, was, bounds(By.text("학원 정보 더보기 ›"))); assertNotNull(what, device.findObject(By.desc("좋아요 취소"))) }
        tap(By.text("학원 정보 더보기 ›")); settle(2500); assertNull(device.findObject(jobTitle)); shot("academy"); back(); find(jobTitle); same("학원 프로필")
        tap(By.desc("공유하기")); settle(2500); shot("share"); back(); find(jobTitle); same("공유")
        device.pressHome(); settle(1500); device.pressRecentApps(); settle(1500); device.click(540, 1100); settle(2000); same("홈 다녀옴")
        tap(apply); find(By.text("지원할까요?")); settle(); shot("apply_sheet"); back(); gone(By.text("지원할까요?")); same("지원 시트")
        // 30초 안에 돌아오면 다시 받지 않는다(이 시험은 그보다 길어 한 번까지).
        assertTrue("상세를 다시 받은 수", PostingDetailStub.calls.count { it == "GET /jobs/101" } <= 2)
    }

    @Test fun 시트와_팝업은_그것만_닫는다() {
        open("/jobs/101")
        scrollTo(By.text("신고")); settle(); tap(By.text("신고")); settle(1200); shot("report"); back(); find(jobTitle); find(By.text("신고"))
        open("/jobs/101", Config(loggedIn = true, owner = true))
        find(jobTitle); settle(); tap(By.text("삭제")); settle(); shot("owner_delete"); back(); find(jobTitle); find(By.text("수정"))
        open("/jobs/101", Config(loggedIn = true, resumes = 0))
        tap(apply); find(part("저장된 이력서가 없어요")); settle(); shot("no_resume"); back(); find(apply)
    }

    @Test fun 로그인_다녀와도_자리() {
        for ((path, title) in listOf("/jobs/101" to jobTitle, "/subs/101" to subTitle, "/casting/101" to castingTitle)) {
            open(path, Config()); find(title); swipeUp(2)
            val label = device.findObjects(By.textContains("번째 줄")).firstOrNull()?.text ?: device.findObjects(By.clazz("android.widget.TextView")).first { it.visibleBounds.top > 500 }.text
            val was = bounds(By.text(label))
            tap(apply); settle(2500); shot("login"); assertNull("로그인 화면", device.findObject(title)); back(); find(title)
            assertEquals(path, was, bounds(By.text(label)))
        }
    }

    @Test fun 지원_흐름() {
        for ((path, title) in listOf("/jobs/101" to jobTitle, "/subs/101" to subTitle)) {
            open(path); find(title); tap(apply); find(By.text("지원할까요?")); settle(); tap(By.text("지원하기"))
            find(By.text("지원한 공고예요")); settle(); shot("applied${path.replace('/', '_')}")
            assertEquals(1, PostingDetailStub.calls.count { it.startsWith("POST $path/apply") })
        }
        open("/jobs/101", Config(loggedIn = true, applyError = "이미 마감된 공고예요."))
        tap(apply); find(By.text("지원할까요?")); settle(); tap(By.text("지원하기")); settle(1500); shot("apply_error"); find(jobTitle)
    }

    @Test fun 목록의_찜이_상세에서_바뀐_대로() {
        open("/jobs"); tap(By.text("채용 공고 101")); find(jobTitle); settle(); tap(By.desc("좋아요")); find(By.desc("좋아요 취소")); settle(); back()
        find(By.desc("좋아요 취소")); assertEquals(1, device.findObjects(By.desc("좋아요 취소")).size); shot("list_liked")
    }

    @Test fun 지우고_돌아오면_그_줄만_빠진다() {
        open("/jobs", Config(loggedIn = true, owner = true))
        scrollTo(By.text("채용 공고 111")); settle()
        val keep = bounds(By.text("채용 공고 109"))
        tap(By.text("채용 공고 111")); find(jobTitle); settle(); tap(By.text("삭제")); settle()
        device.findObjects(By.text("삭제")).last().click(); settle(2500)
        gone(jobTitle); assertNull(device.findObject(By.text("채용 공고 111"))); assertEquals(keep, bounds(By.text("채용 공고 109"))); shot("list_deleted")
        open("/casting", Config(loggedIn = true, owner = true))
        scrollTo(By.text("공연 공고 110")); settle(); val c = bounds(By.text("공연 공고 109"))
        tap(By.text("공연 공고 110")); find(castingTitle); settle(); tap(By.text("삭제")); settle()
        device.findObjects(By.text("삭제")).last().click(); settle(2500)
        gone(castingTitle); assertNull(device.findObject(By.text("공연 공고 110"))); assertEquals(c, bounds(By.text("공연 공고 109")))
    }

    @Test fun 없는_공고와_연결_실패() {
        open("/jobs/404"); find(By.text("공고를 찾을 수 없습니다.")); tap(By.text("채용 공고 405")); settle(1500); find(apply); back(); find(By.text("다른 공고 보기")); shot("gone")
        tap(By.text("다른 공고 보기")); settle(2000); find(By.text("채용 공고 101"))
        open("/subs/101", Config(loggedIn = true, offline = true)); find(By.text("공고를 불러오지 못했어요.")); shot("offline")
        PostingDetailStub.config = Config(loggedIn = true); tap(By.text("다시 시도")); find(apply)
    }

    @Test fun 채용_탭은_정확히_간다() {
        open("/jobs/101"); find(jobTitle); swipeUp()
        for (t in listOf("비슷한 공고", "모집 정보", "학원 정보", "비슷한 공고", "학원 정보")) {
            repeat(2) { fresh(); device.findObjects(By.text(t)).minBy { it.visibleBounds.top }.visibleCenter.let { device.click(it.x, it.y) }; Thread.sleep(80) }
            settle(1500); shot("tab_$t")
            assertTrue("$t 선택", find(By.text(t)).visibleBounds.top < 700)
            if (t != "비슷한 공고") {
                val b = device.findObjects(By.text(t)).map { it.visibleBounds.top }.sorted()
                assertTrue("$t 제목이 탭 바로 아래 $b", b.size > 1 && b[1] in 350..650)
            }
        }
        tap(By.desc("맨 위로")); settle(1500); find(By.text("접수 기간"))
    }

    @Test fun 남은_시간이_흐른다() {
        open("/casting/101")
        val a = find(By.text(Pattern.compile(".*\\d\\d:\\d\\d:\\d\\d"))).text
        Thread.sleep(2500); val b = find(By.text(Pattern.compile(".*\\d\\d:\\d\\d:\\d\\d"))).text
        assertTrue("$a → $b", a != b)
    }
}
