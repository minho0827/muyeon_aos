package com.muyeon.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.muyeon.app.ui.account.WithdrawScreen
import com.muyeon.app.ui.account.WithdrawStep
import com.muyeon.app.ui.account.WithdrawViewModel
import com.muyeon.app.ui.policy.PolicyScreen
import com.muyeon.app.ui.policy.PolicyViewModel
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.MyAccount
import com.muyeon.domain.model.account.SubTrust
import com.muyeon.domain.model.account.WithdrawalInfo
import com.muyeon.domain.model.account.WithdrawalNotice
import com.muyeon.domain.model.account.WithdrawalPoints
import com.muyeon.domain.model.account.WithdrawalReasonGroup
import com.muyeon.domain.model.policy.PolicyDoc
import com.muyeon.domain.repository.AccountRepository
import com.muyeon.domain.repository.PolicyRepository
import com.muyeon.domain.repository.SessionController
import com.muyeon.domain.usecase.account.WithdrawUseCase
import com.muyeon.domain.usecase.my.LogoutUseCase
import com.muyeon.domain.usecase.policy.GetPolicyUseCase
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ★ 2026-12-21 멤버십 정리 — 탈퇴 포인트 소멸 동의 · 포인트 이용약관. 운영 서버를 부르지 않는다(가짜 저장소). 바꾼 화면만 본다.
 *   캡처: /sdcard/Download/wd_*.png(adb pull).
 */
@RunWith(AndroidJUnit4::class)
class WithdrawPointsDeviceTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val device = UiDevice.getInstance(instr)
    private var host: ComponentActivity? = null

    @After fun close() { host?.let { a -> instr.runOnMainSync { a.finish() } } }

    // ── 가짜 저장소 ──
    private class FakeAccount : AccountRepository {
        val infos = ArrayDeque<WithdrawalInfo>()
        var infoCalls = 0
        val sent = mutableListOf<List<String>>()
        val results = ArrayDeque<ApiResult<String?>>()
        override suspend fun withdrawalInfo(): ApiResult<WithdrawalInfo> { infoCalls++; return ApiResult.Success(infos.removeFirstOrNull() ?: last!!) }
        var last: WithdrawalInfo? = null
        override suspend fun withdraw(reasonCode: String, reasonText: String?, agreements: List<String>, passwordMode: Boolean, secret: String): ApiResult<String?> {
            sent += agreements
            return results.removeFirstOrNull() ?: ApiResult.Success("2027-03-21")
        }
        override suspend fun me(): ApiResult<MyAccount> = error("x")
        override suspend fun update(name: String?, image: String): ApiResult<MyAccount> = error("x")
        override suspend fun startIdentity(returnTo: String): ApiResult<String> = error("x")
        override suspend fun linkIdentity(token: String): ApiResult<MyAccount> = error("x")
        override suspend fun lessonGenres(): ApiResult<List<String>> = error("x")
        override suspend fun saveLessonGenres(genres: List<String>): ApiResult<Unit> = error("x")
        override suspend fun changePassword(newPassword: String): ApiResult<Unit> = error("x")
        override suspend fun subTrust(): ApiResult<SubTrust> = error("x")
    }

    private fun info(points: WithdrawalPoints?, required: List<String>?) = WithdrawalInfo(
        nickname = "김무용", requiresPassword = false, confirmText = "탈퇴합니다", provider = "kakao", retentionMonths = 3,
        rejoinableFrom = "2027-03-21", blockers = emptyList(),
        warnings = listOfNotNull(
            points?.takeIf { it.balance > 0 }?.let {
                WithdrawalNotice("POINTS", "포인트 %,dP가 사라져요".format(it.balance),
                    "모은 포인트 %,dP · 구매한 포인트 %,dP — 탈퇴하면 모두 사라지고 다시 가입해도 되돌릴 수 없어요".format(it.earned, it.purchased), null)
            },
        ),
        autoCancel = emptyList(), summary = mapOf("posts" to 2),
        reasonGroups = listOf(WithdrawalReasonGroup("common", "탈퇴 사유", listOf("NOT_USE" to "자주 쓰지 않아요"))),
        points = points, requiredAgreements = required,
    )

    private val base = listOf("dataDeleted", "retention", "rejoinBlocked")
    private val withPoints = base + "pointsForfeit"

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
    private fun shot(name: String) { device.executeShellCommand("screencap -p /sdcard/Download/wd_$name.png") }
    private fun scrollTo(s: BySelector): UiObject2 {
        repeat(12) {
            device.findObject(s)?.let { return it }
            device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 0.8f)
            settle()
        }
        return find(s)
    }

    private fun show(content: @Composable () -> Unit): ComponentActivity {
        val a = instr.startActivitySync(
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

    private fun vmOf(fake: FakeAccount) = onMain {
        WithdrawViewModel(WithdrawUseCase(fake), LogoutUseCase(object : SessionController { override fun logout() {} }))
    }

    private val pointsRow = "(필수) 보유 포인트 1,500P(구매한 포인트 500P 포함)가 모두 사라지는 것을 확인했어요"

    @Test fun 포인트_안내와_소멸동의_모두동의에_포함() {
        val fake = FakeAccount().apply { last = info(WithdrawalPoints(1500, 1000, 500), withPoints) }
        val vm = vmOf(fake)
        show { WithdrawScreen(onClose = {}, onOpenPath = {}, onLoggedOut = {}, viewModel = vm) }
        assertNotNull(find(By.text("포인트 1,500P가 사라져요 · 모은 포인트 1,000P · 구매한 포인트 500P — 탈퇴하면 모두 사라지고 다시 가입해도 되돌릴 수 없어요")))
        settle(); shot("1_points_warning")
        val row = scrollTo(By.text(pointsRow))
        settle(); shot("2_points_agreement")
        // 기본 3개만 고르면 아직 진행 못 한다.
        listOf(
            "(필수) 내 정보와 이용기록이 삭제되며 복구할 수 없음을 확인했습니다.",
            "(필수) 법령에 따라 일부 기록이 정해진 기간 보관됨에 동의합니다.",
            "(필수) 탈퇴 후 3개월간 같은 이메일·휴대폰으로 재가입할 수 없음을 확인했습니다.",
        ).forEach { find(By.text(it)).click(); settle() }
        assertFalse(onMain { vm.state.value.canProceed })
        assertFalse(find(By.res("withdraw.primary")).isEnabled)
        row.click(); settle()
        assertTrue(onMain { vm.state.value.canProceed })
        assertTrue(find(By.res("withdraw.primary")).isEnabled)
        // 모두 동의 끄고 켜면 포인트 동의도 같이.
        find(By.text("안내 사항을 모두 확인했으며 이에 동의합니다")).click(); settle()
        assertTrue(onMain { vm.state.value.checked.isEmpty() })
        find(By.text("안내 사항을 모두 확인했으며 이에 동의합니다")).click(); settle()
        assertEquals(withPoints.toSet(), onMain { vm.state.value.checked })
        shot("3_all_checked")
    }

    @Test fun 구매포인트가_없으면_괄호없음() {
        val fake = FakeAccount().apply { last = info(WithdrawalPoints(300, 300, 0), withPoints) }
        val vm = vmOf(fake)
        show { WithdrawScreen(onClose = {}, onOpenPath = {}, onLoggedOut = {}, viewModel = vm) }
        scrollTo(By.text("(필수) 보유 포인트 300P가 모두 사라지는 것을 확인했어요"))
        settle(); shot("4_points_no_purchased")
    }

    @Test fun 옛서버는_동의3개_포인트줄없음() {
        val fake = FakeAccount().apply { last = info(null, null) }
        val vm = vmOf(fake)
        show { WithdrawScreen(onClose = {}, onOpenPath = {}, onLoggedOut = {}, viewModel = vm) }
        scrollTo(By.text("(필수) 탈퇴 후 3개월간 같은 이메일·휴대폰으로 재가입할 수 없음을 확인했습니다."))
        assertNull(device.findObject(By.textContains("보유 포인트")))
        assertEquals(base, onMain { vm.state.value.agreementKeys })
    }

    @Test fun 동의빠짐_안내단계로_되돌아와_다시받고_탈퇴() {
        val fake = FakeAccount().apply {
            infos += info(null, base)                                   // 화면을 열 때는 포인트 없음
            last = info(WithdrawalPoints(1500, 1000, 500), withPoints)  // 그 사이 포인트가 생김
            results += ApiResult.Error(RuntimeException("x"), "포인트 소멸에 동의해 주세요.", 400, "WITHDRAW_AGREEMENT_REQUIRED")
        }
        val vm = vmOf(fake)
        var loggedOut = 0
        show { WithdrawScreen(onClose = {}, onOpenPath = {}, onLoggedOut = { loggedOut++ }, viewModel = vm) }
        scrollTo(By.text("안내 사항을 모두 확인했으며 이에 동의합니다")).click(); settle()
        find(By.text("동의하고 탈퇴하기")).click(); settle()
        find(By.text("자주 쓰지 않아요")).click(); settle()
        find(By.text("다음")).click(); settle()
        find(By.res("withdraw.secret")).text = "탈퇴합니다"; settle()
        find(By.text("탈퇴하기")).click(); settle()
        // 안내 단계로 돌아와 서버 문구를 보이고, 새 동의(포인트)는 체크가 풀린 채.
        assertNotNull(find(By.text("포인트 소멸에 동의해 주세요.")))  // 안내 단계 아래로 자동으로 내려 보인다
        assertEquals(WithdrawStep.INFO, onMain { vm.state.value.step })
        assertEquals(2, fake.infoCalls)
        assertEquals(base.toSet(), onMain { vm.state.value.checked })
        assertFalse(find(By.res("withdraw.primary")).isEnabled)
        settle(); shot("5_agreement_required")
        scrollTo(By.text(pointsRow)).click(); settle()
        find(By.text("동의하고 탈퇴하기")).click(); settle()
        find(By.text("다음")).click(); settle()
        find(By.res("withdraw.secret")).text = "탈퇴합니다"; settle()
        find(By.text("탈퇴하기")).click(); settle()
        assertNotNull(find(By.textContains("2027-03-21")))
        shot("6_done")
        assertEquals(listOf(base, withPoints), fake.sent)
    }

    // ── 포인트 이용약관 ──

    @Test fun 설정_약관줄_포인트이용약관() {
        val tokens = object : com.muyeon.domain.common.TokenStore {
            override fun accessToken() = "test-token"
            override fun myUserId(): Long? = 1L
        }
        val vm = onMain { com.muyeon.app.ui.settings.SettingsViewModel(org.koin.java.KoinJavaComponent.get(LogoutUseCase::class.java), tokens) }
        val opened = mutableListOf<String>()
        show {
            com.muyeon.app.ui.settings.SettingsScreen(onBack = {}, onOpenPath = { opened += it }, onNotificationSettings = {}, onBlockedUsers = {}, onLoggedOut = {}, viewModel = vm)
        }
        val row = scrollTo(By.text("포인트 이용약관"))
        assertNull(device.findObject(By.text("유료서비스 이용약관")))
        settle(); shot("7_settings_policy_row")
        row.click(); settle()
        assertEquals(listOf("/policy?doc=paid"), opened)
    }

    @Test fun 약관_기본문구_포인트이용약관() {
        // 서버를 못 부를 때 쓰는 앱 기본 문구(assets) — 새 버전(2027-01-21)이어야 한다.
        val docs = JSONObject(ctx.assets.open("policy_fallbacks.json").bufferedReader().use { it.readText() }).getJSONObject("documents")
        val repo = object : PolicyRepository {
            override suspend fun current(docKey: String): ApiResult<PolicyDoc> = ApiResult.Error(RuntimeException("offline"))
            override suspend fun version(docKey: String, version: String): ApiResult<PolicyDoc> = ApiResult.Error(RuntimeException("offline"))
            override fun fallback(docKey: String): String? = docs.optJSONObject(docKey)?.optString("md")
        }
        assertEquals("포인트 이용약관", docs.getJSONObject("paid").getString("title"))
        val vm = onMain { PolicyViewModel("paid", null, GetPolicyUseCase(repo)) }
        show { PolicyScreen(version = null, onBack = {}, onOpenVersion = {}, viewModel = vm) }
        assertNotNull(find(By.text("무용연 포인트 이용약관")))
        settle(); shot("8_policy_paid_fallback")
    }
}
