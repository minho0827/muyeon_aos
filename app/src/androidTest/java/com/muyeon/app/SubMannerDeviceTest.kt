package com.muyeon.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.resume.ApplicantSubMannerSection
import com.muyeon.app.ui.resume.SubConfirmBody
import com.muyeon.app.ui.submanner.SubMannerResult
import com.muyeon.app.ui.submanner.SubMannerScreen
import com.muyeon.app.ui.submanner.SubMannerViewModel
import com.muyeon.app.ui.submanner.SubRatingScreen
import com.muyeon.app.ui.submanner.SubRatingViewModel
import com.muyeon.app.ui.submanner.components.MannerThermo
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.model.account.SubManner
import com.muyeon.domain.model.account.SubMannerTag
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.model.account.SubRatingMine
import com.muyeon.domain.model.account.SubRatingOption
import com.muyeon.domain.model.account.SubRatingPending
import com.muyeon.domain.model.account.SubRatingReceived
import com.muyeon.domain.model.account.SubRatingTheirs
import com.muyeon.domain.repository.SubRatingRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-21 대타 매너 온도 · 대타 평가 — 운영 서버를 부르지 않는다(가짜 저장소 FakeRatings). 바꾼 화면만 본다.
 *   MY 화면 3상태(내용 · 빈 화면 · 오류→다시 시도) · 평가 고르기+보내기 · 잠김 · 평가 뒤 돌아오면 남길 평가만 새로
 *   · 회전(SavedStateHandle) · 지원자 화면 온도계 · 확정 팝업 금액 · 좁은 폭에서 온도계가 넘치지 않음.
 *   캡처: /sdcard/Download/manner_*.png(adb pull).
 */
@RunWith(AndroidJUnit4::class)
class SubMannerDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private var host: ComponentActivity? = null

    @After fun close() { host?.let { a -> instr.runOnMainSync { a.finish() } } }

    // ── 가짜 저장소 ──
    private class FakeRatings : SubRatingRepository {
        val mineQueue = ArrayDeque<ApiResult<MySubManner>>()
        var mineCalls = 0
        var form: SubRatingForm = formOf()
        val submits = mutableListOf<List<Any?>>()
        val paids = mutableListOf<String>()
        var failSubmit: String? = null

        override suspend fun mine(): ApiResult<MySubManner> { mineCalls++; return mineQueue.removeFirstOrNull() ?: mineQueue.lastOrNull() ?: ApiResult.Success(contentData()) }
        override suspend fun form(applicationId: Long): ApiResult<SubRatingForm> = ApiResult.Success(form)
        override suspend fun submit(applicationId: Long, mood: String, goodTags: List<String>, badTags: List<String>, paid: String?): ApiResult<SubRatingForm> {
            failSubmit?.let { return ApiResult.Error(RuntimeException(it), it) }
            submits += listOf(applicationId, mood, goodTags, badTags, paid)
            form = form.copy(mine = SubRatingMine(mood, goodTags, badTags, paid))
            return ApiResult.Success(form)
        }
        override suspend fun answerPaid(applicationId: Long, paid: String): ApiResult<SubRatingForm> {
            paids += paid
            form = form.copy(mine = form.mine?.copy(paid = paid))
            return ApiResult.Success(form)
        }
    }

    private fun fresh() { instr.uiAutomation.serviceInfo = instr.uiAutomation.serviceInfo }
    private fun find(s: BySelector, timeout: Long = 8_000): UiObject2 {
        val end = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < end) {
            device.wait(Until.findObject(s), 600)?.let { return it }
            fresh()
        }
        shot("fail_${System.currentTimeMillis()}")
        error("$s 없음")
    }
    private fun settle() { device.waitForIdle(); Thread.sleep(500); fresh() }
    private fun shot(name: String) { device.executeShellCommand("screencap -p /sdcard/Download/manner_$name.png") }

    private fun show(content: @Composable () -> Unit): ComponentActivity {
        val a = instr.startActivitySync(
            // 바탕 창 — 다른 기기 시험(ProfileSnsCopyDeviceTest)과 같이 가벼운 앱 화면을 띄우고 내용만 바꾼다.
            com.muyeon.app.ui.review.quick.QuickReviewActivity.intent(ctx, teacherId = 1, teacherName = "무용연", lessonLine = "발레 레슨")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        ) as ComponentActivity
        host = a
        instr.runOnMainSync {
            a.setContent {
                Box(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().semantics { testTagsAsResourceId = true }) { content() }
            }
        }
        instr.waitForIdleSync()
        return a
    }

    private fun <T> onMain(block: () -> T): T { var r: T? = null; instr.runOnMainSync { r = block() }; @Suppress("UNCHECKED_CAST") return r as T }

    // ── MY 대타 매너 온도 ──

    @Test fun my_내용_온도_칩_남길평가_받은평가() {
        val fake = FakeRatings()
        val vm = onMain { SubMannerViewModel(fake) }
        show { SubMannerScreen(onBack = {}, onRate = {}, viewModel = vm) }
        assertEquals("38.2℃", find(By.res("manner.thermo.value")).text)
        assertEquals("받은 평가 5개 · 대타 7회", find(By.res("manner.thermo.label")).text)
        assertNotNull(find(By.text("시간 약속을 잘 지켜요 3")))
        assertNotNull(find(By.text("공고 올린 분이 지원자 목록에서 이 온도를 봐요.")))
        assertNotNull(find(By.res("manner.rate.11")))
        assertNotNull(find(By.text("김강사 선생님 · 토요 발레 대타")))
        assertNotNull(find(By.res("manner.received.21")))
        settle(); shot("1_my_content")
    }

    @Test fun my_빈화면_첫온도() {
        val fake = FakeRatings().apply { mineQueue += ApiResult.Success(MySubManner(SubManner(36.5, false, 1, 2, emptyList()), emptyList(), emptyList(), 1)) }
        val vm = onMain { SubMannerViewModel(fake) }
        show { SubMannerScreen(onBack = {}, onRate = {}, viewModel = vm) }
        assertNotNull(find(By.res("manner.empty")))
        assertEquals("36.5℃", find(By.res("manner.thermo.value")).text)
        assertEquals("첫 온도 · 대타 2회", find(By.res("manner.thermo.label")).text)
        assertNotNull(find(By.text("지금 남길 평가가 없어요.")))
        assertNotNull(find(By.text("아직 공개된 평가가 없어요. 공개를 기다리는 평가 1개가 있어요.")))
        settle(); shot("2_my_empty")
    }

    @Test fun my_오류_다시시도() {
        val fake = FakeRatings().apply {
            mineQueue += ApiResult.Error(RuntimeException("x"), "네트워크 연결을 확인해 주세요.")
            mineQueue += ApiResult.Success(contentData())
        }
        val vm = onMain { SubMannerViewModel(fake) }
        show { SubMannerScreen(onBack = {}, onRate = {}, viewModel = vm) }
        assertNotNull(find(By.text("대타 매너 온도를 불러오지 못했어요.")))
        settle(); shot("3_my_error")
        find(By.text("다시 시도")).click()
        assertEquals("38.2℃", find(By.res("manner.thermo.value")).text)
        assertEquals(2, fake.mineCalls)
    }

    // ── 평가 화면 ──

    @Test fun 평가_고르기_보내기_정한금액() {
        val fake = FakeRatings().apply { form = formOf(side = SubRatingForm.SIDE_APPLICANT, agreedPay = 50_000) }
        val vm = onMain { SubRatingViewModel(SavedStateHandle(mapOf("id" to 77L)), fake) }
        var rated = 0
        show { SubRatingScreen(onBack = {}, onRated = { rated++ }, viewModel = vm) }
        assertEquals("박원장님(공고 올린 분)", find(By.res("rating.who")).text)
        assertEquals("약속한 페이(타임당 50,000원)를 받으셨나요?", find(By.res("rating.pay.q")).text)
        // 기분을 고르기 전에는 보낼 수 없다.
        assertFalse(find(By.res("rating.submit")).isEnabled)
        find(By.res("rating.mood.BAD")).click(); settle()
        find(By.res("rating.bad.LATE_PAY")).click(); settle()
        assertTrue(find(By.res("rating.bad.LATE_PAY")).isChecked)
        shot("4_rating_bad")
        // 좋았어요로 바꾸면 아쉬운 점은 흐려지고(막힘) 안내 문장이 바뀐다.
        find(By.res("rating.mood.GOOD")).click(); settle()
        assertEquals("상대에게는 보이지 않고 운영팀만 확인해요. 좋았어요를 고르면 남기지 않아요.", find(By.res("rating.bad.desc")).text)
        assertFalse(find(By.res("rating.bad.LATE_PAY")).isEnabled)
        find(By.res("rating.good.ON_TIME")).click()
        find(By.res("rating.pay.yes")).click(); settle()
        shot("5_rating_selected")
        find(By.res("rating.submit")).click()
        assertNotNull(find(By.text("평가를 남겼어요. 고마워요!")))
        assertEquals(listOf(listOf(77L, "GOOD", listOf("ON_TIME"), emptyList<String>(), "YES")), fake.submits)
        assertEquals(1, rated)
        assertNotNull(find(By.text("평가 고치기")))
        settle(); shot("6_rating_sent")
    }

    @Test fun 평가_잠김_상대평가_공개() {
        val fake = FakeRatings().apply {
            form = formOf(side = SubRatingForm.SIDE_AUTHOR, canRate = false, locked = true).copy(
                mine = SubRatingMine("OK", listOf("KIND"), emptyList(), null),
                partnerRated = true, theirs = SubRatingTheirs("GOOD", listOf("설명이 친절해요", "시간 약속을 잘 지켜요")),
            )
        }
        val vm = onMain { SubRatingViewModel(SavedStateHandle(mapOf("id" to 5L)), fake) }
        show { SubRatingScreen(onBack = {}, viewModel = vm) }
        assertEquals("상대 평가가 공개돼 내 평가는 고칠 수 없어요.", find(By.res("rating.info.locked")).text)
        assertNotNull(find(By.res("rating.theirs")))
        assertNotNull(find(By.text("박원장님이 남긴 평가")))
        // 라디오 역할의 selected 는 접근성에서 checked 로 보인다.
        assertTrue(find(By.res("rating.mood.OK")).isChecked)
        assertFalse(find(By.res("rating.mood.GOOD")).isEnabled)
        // 아래 버튼은 투명(접근성에도 안 보임 · 눌리지 않음) — 레이아웃 자리는 fadeAlpha 로 지킨다.
        assertNull(device.findObject(By.res("rating.submit")))
        find(By.res("rating.mood.GOOD")).click(); settle()
        assertTrue(fake.submits.isEmpty())
        assertNull(device.findObject(By.res("rating.pay")))
        shot("7_rating_locked")
    }

    @Test fun 평가_회전_고른값_유지() {
        val fake = FakeRatings()
        val saved = SavedStateHandle(mapOf("id" to 9L))
        val vm1 = onMain { SubRatingViewModel(saved, fake) }
        Thread.sleep(500)
        onMain { vm1.pickMood("BAD"); vm1.toggleBad("RUDE") }
        // 회전 = 같은 SavedStateHandle 로 새 ViewModel(서버 mine 이 있어도 고른 값을 덮지 않는다).
        fake.form = fake.form.copy(mine = SubRatingMine("GOOD", emptyList(), emptyList(), null))
        val vm2 = onMain { SubRatingViewModel(saved, fake) }
        Thread.sleep(500)
        val d = vm2.state.value.draft
        assertEquals("BAD", d.mood)
        assertEquals(listOf("RUDE"), d.bad)
    }

    @Test fun 뒤로가기_보던상태_남길평가만_새로() {
        val fake = FakeRatings()
        fake.mineQueue += ApiResult.Success(contentData())
        fake.mineQueue += ApiResult.Success(contentData().copy(pending = emptyList(), manner = SubManner(40.1, true, 9, 9, emptyList())))
        val myVm = onMain { SubMannerViewModel(fake) }
        show {
            val nav = rememberNavController()
            NavHost(nav, startDestination = "my") {
                composable("my") { e ->
                    val rated by e.savedStateHandle.getStateFlow(SubMannerResult.KEY_RATED, false).collectAsState()
                    SubMannerScreen(
                        onBack = {}, onRate = { id -> nav.navigate("rate/$id") }, rated = rated,
                        onRatedHandled = { e.savedStateHandle[SubMannerResult.KEY_RATED] = false }, viewModel = myVm,
                    )
                }
                composable("rate/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    val vm = remember { SubRatingViewModel(SavedStateHandle(mapOf("id" to (e.arguments?.getLong("id") ?: 0L))), fake) }
                    SubRatingScreen(
                        onBack = { nav.popBackStack() },
                        onRated = { nav.previousBackStackEntry?.savedStateHandle?.set(SubMannerResult.KEY_RATED, true) },
                        viewModel = vm,
                    )
                }
            }
        }
        find(By.res("manner.rate.11")).click()
        find(By.res("rating.mood.GOOD")).click(); settle()
        find(By.res("rating.submit")).click()
        find(By.text("평가 고치기"))
        device.pressBack()
        assertNotNull(find(By.res("manner.screen")))
        assertNotNull(find(By.text("지금 남길 평가가 없어요.")))
        // 온도·받은 평가는 보던 그대로(남길 평가만 바뀐다).
        assertEquals("38.2℃", find(By.res("manner.thermo.value")).text)
        assertNotNull(find(By.res("manner.received.21")))
        assertEquals(2, fake.mineCalls)
        settle(); shot("8_back_refreshed")
    }

    // ── 설정 ──

    @Test fun 설정_대타신뢰도_바로아래_매너온도줄() {
        val tokens = object : com.muyeon.domain.common.TokenStore {
            override fun accessToken() = "test-token"
            override fun myUserId(): Long? = 1L
        }
        val vm = onMain { com.muyeon.app.ui.settings.SettingsViewModel(org.koin.java.KoinJavaComponent.get(com.muyeon.domain.usecase.my.LogoutUseCase::class.java), tokens) }
        val opened = mutableListOf<String>()
        show {
            com.muyeon.app.ui.settings.SettingsScreen(
                onBack = {}, onOpenPath = { opened += it }, onNotificationSettings = {}, onBlockedUsers = {}, onLoggedOut = {}, viewModel = vm,
            )
        }
        val trust = find(By.text("대타 신뢰도"))
        val manner = find(By.text("대타 매너 온도"))
        assertTrue("매너 온도 줄이 신뢰도 줄 바로 아래가 아님", manner.visibleBounds.top > trust.visibleBounds.bottom - 1)
        val gap = manner.visibleBounds.top - trust.visibleBounds.bottom
        assertTrue("두 줄 사이가 너무 멀다 gap=$gap", gap < (80 * ctx.resources.displayMetrics.density))
        settle(); shot("0_settings_row")
        manner.click(); settle()
        assertEquals(listOf("/subManner"), opened)
    }

    // ── 지원자 화면 ──

    @Test fun 지원자_대타정보_온도계_평가하기() {
        var tapped = 0
        show {
            Column(Modifier.padding(20.dp)) {
                ApplicantSubMannerSection(SubManner(38.2, true, 4, 6, listOf(SubMannerTag("ON_TIME", "시간 약속을 잘 지켜요", 3))), canRate = true, onRate = { tapped++ })
            }
        }
        assertEquals("38.2℃", find(By.res("manner.thermo.value")).text)
        assertEquals("대타 매너 온도", find(By.res("manner.thermo.label")).text)
        assertNotNull(find(By.text("시간 약속을 잘 지켜요 3")))
        find(By.res("applicant.rate")).click()
        settle()
        assertEquals(1, tapped)
        shot("9_applicant_subinfo")
    }

    @Test fun 확정팝업_정한금액_기록안내() {
        show {
            var input by remember { mutableStateOf("") }
            Column(Modifier.padding(20.dp)) { SubConfirmBody("김강사 · 경력 3~5년 · 매너 38.2℃", askPay = true, payInput = input) { input = it } }
        }
        assertEquals("김강사 · 경력 3~5년 · 매너 38.2℃", find(By.res("applicant.confirm.who")).text)
        // 금액 안내 줄은 처음엔 투명(자리만) — 아래 마감 안내 줄 위치가 입력 뒤에도 그대로여야 한다.
        val before = find(By.res("applicant.confirm.subNote")).visibleBounds
        find(By.res("applicant.confirm.pay")).text = "50000"
        settle()
        assertEquals("타임당 50,000원으로 기록돼요.", find(By.res("applicant.confirm.payNote")).text)
        assertEquals(before.top, find(By.res("applicant.confirm.subNote")).visibleBounds.top)
        shot("10_confirm_pay")
    }

    @Test fun 좁은폭_온도계_넘치지않음() {
        show {
            Column(Modifier.padding(16.dp)) {
                Box(Modifier.width(200.dp)) {
                    MannerThermo(SubManner(44.9, true, 99, 120, emptyList()), label = "받은 평가 99개 · 대타 120회 아주 긴 라벨 글자")
                }
            }
        }
        val value = find(By.res("manner.thermo.value"))
        val label = find(By.res("manner.thermo.label"))
        val thermo = find(By.res("manner.thermo"))
        assertEquals("44.9℃", value.text)
        assertTrue("숫자가 카드 밖 value=${value.visibleBounds} card=${thermo.visibleBounds}", value.visibleBounds.right <= thermo.visibleBounds.right)
        assertTrue("라벨이 숫자를 덮음", label.visibleBounds.right <= value.visibleBounds.left)
        val px = (200 * ctx.resources.displayMetrics.density).toInt()
        assertTrue("온도계 폭 ${thermo.visibleBounds.width()} > $px", thermo.visibleBounds.width() <= px + 1)
        settle(); shot("11_narrow")
    }

    companion object {
        fun contentData() = MySubManner(
            manner = SubManner(38.2, true, 5, 7, listOf(SubMannerTag("ON_TIME", "시간 약속을 잘 지켜요", 3), SubMannerTag("KIND", "설명이 친절해요", 2))),
            pending = listOf(SubRatingPending(11, 3, "토요 발레 대타", "2026-12-20", "10:00", SubRatingForm.SIDE_AUTHOR, "김강사", "2026-12-27T01:00:00.000Z")),
            received = listOf(SubRatingReceived(21, "수요 성인반 대타", "좋았어요", listOf("시간 약속을 잘 지켜요"), "2026-12-15T03:00:00.000Z")),
            waitingCount = 0,
        )

        fun formOf(side: String = SubRatingForm.SIDE_AUTHOR, canRate: Boolean = true, locked: Boolean = false, agreedPay: Int? = null) = SubRatingForm(
            applicationId = 77, postingTitle = "토요 발레 대타", classDate = "2026-12-20", classTime = "10:00", side = side, partnerName = "박원장",
            canRate = canRate, locked = locked, notYet = false, closed = false, canEditPaid = side == SubRatingForm.SIDE_APPLICANT,
            moods = listOf(SubRatingOption("GOOD", "좋았어요"), SubRatingOption("OK", "보통이에요"), SubRatingOption("BAD", "아쉬워요")),
            goodTags = listOf(SubRatingOption("ON_TIME", "시간 약속을 잘 지켜요"), SubRatingOption("KIND", "설명이 친절해요"), SubRatingOption("PREPARED", "수업 준비가 잘 돼 있어요")),
            badTags = listOf(SubRatingOption("LATE_PAY", "페이가 늦었어요"), SubRatingOption("RUDE", "말투가 아쉬웠어요")),
            mine = null, partnerRated = false, theirs = null, agreedPay = agreedPay,
        )
    }
}
