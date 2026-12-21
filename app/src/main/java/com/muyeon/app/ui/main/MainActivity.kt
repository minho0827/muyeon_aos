package com.muyeon.app.ui.main

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import com.muyeon.app.navigation.AppNavHost
import com.muyeon.app.navigation.AppResults
import com.muyeon.app.result.ResultHost
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.resultKeys
import com.muyeon.app.result.resultPayload
import com.muyeon.app.theme.MuyeonTheme
import com.muyeon.app.ui.chat.ChatActivity
import com.muyeon.app.ui.floating.FloatingApi
import com.muyeon.app.ui.floating.FloatingOverlay
import com.muyeon.app.ui.floating.FloatingState
import com.muyeon.app.ui.onboarding.OnboardingActivity
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole
import com.muyeon.app.webview.ActiveTypeSheet
import com.muyeon.app.webview.WebViewActivity
import com.muyeon.domain.model.member.ActiveType
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * ★ 2026-11-07 앱 루트 — 하단 탭바 + 앱 탭 화면(홈·강사·커뮤니티·공연·MY). docs/ARCHITECTURE.md
 *
 *  · 웹 페이지(상세·글쓰기·로그인·구인구직 탭 …)는 이 위에 [WebViewActivity] 창으로 쌓인다.
 *    웹 창에서 앱 탭 주소(/home 등)로 가면 그 창을 닫고 이 화면의 탭으로 돌아온다([openTab]).
 *  · 푸시·링크 목적지: 앱 탭 주소면 탭을 고르고, 아니면 웹 창으로 연다([handleEntry]).
 *  · 이 화면이 띄운 네이티브 화면의 결과 키는 [AppResults] 로 탭 화면 ViewModel 에 알린다.
 */
class MainActivity : ComponentActivity(), ResultHost {

    private val viewModel: MainViewModel by viewModel()
    /** ★ 2026-12-09 친구 초대 이벤트 팝업(앱 하나). */
    private val invitePopup: com.muyeon.app.ui.invite.InvitePopupObserver by inject()
    /** ★ 2026-12-20 가입 축하 시트(앱 하나). */
    private val signupWelcome: com.muyeon.app.ui.points.welcome.SignupWelcomeObserver by inject()

    private val nativeResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val keys = result.data.resultKeys()
        AppResults.publish(keys)
        // 네이티브 화면이 '로그인 필요'로 닫혔다 → 앱 로그인 화면(마치면 하려던 화면·동작을 이어서 연다 — LoginResume).
        if (ResultKeys.LOGIN_REQUIRED in keys) {
            pendingAfterLogin = com.muyeon.app.ui.common.market.LoginResume.fromBundle(result.data.resultPayload()?.getBundle(ResultKeys.LOGIN_REQUIRED))
            loginLauncher.launch(com.muyeon.app.ui.auth.LoginActivity.resultIntent(this))
        }
        if (ResultKeys.CHAT_ROOMS in keys || ResultKeys.CHAT_ROOM in keys || ResultKeys.NOTIFICATIONS in keys) FloatingState.requestRefresh()
    }

    override fun launchForResult(intent: Intent) = nativeResultLauncher.launch(intent)

    /** 로그인 후 이어서 할 일(LoginResume) — 앱 로그인 화면이 성공으로 닫히면 한 번 연다. */
    private var pendingAfterLogin: com.muyeon.app.ui.common.market.LoginResume? = null
    private val loginLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val r = pendingAfterLogin
        pendingAfterLogin = null
        viewModel.onResume()
        if (result.resultCode == RESULT_OK && r != null) com.muyeon.app.webview.NativeActionRouter.open(this, r.action, r.paramsJson())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        liveCount++
        // 상태바·내비게이션 바까지 앱이 그린다(위 바 주황 · 탭바 흰색이 그 아래까지). 아이콘은 밝은 바탕용이 기본,
        //  내비게이션 바 회색 막(대비 보정)은 끈다 — 흰 탭바가 그대로 이어지게.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        ActiveRole.bind(this)
        // 앱이 켜져 있고 토큰이 있으면 네이티브 소켓을 늘 붙여 둔다 — 어느 화면이 떠 있어도 force-logout·배지를 듣는다.
        com.muyeon.app.chat.socket.ChatSocketLifecycleObserver.ensureAttached(this)
        com.muyeon.app.chat.socket.ChatSocketManager.connect(this)

        setContent {
            MuyeonTheme(darkTheme = false, dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    AppNavHost(mainViewModel = viewModel, onMyLongPress = ::showTypeSheet, onOpenWeb = ::openWeb, onOpenPath = { path -> openPath(path, viaLink = false) })
                    // ★ 2026-12-08 스타일탭 오픈 이벤트 — 좋아요 10개 달성 팝업·요청 알림(어느 화면 위에든).
                    com.muyeon.app.ui.gift.GiftGoalHost()
                    // ★ 2026-12-20 가입 축하 시트 — 기프티콘 팝업 뒤 · 친구 초대 팝업 앞. [포인트 내역] = 기존 포인트 화면.
                    com.muyeon.app.ui.points.welcome.SignupWelcomeHost(
                        onPointsHistory = { viewModel.openRoute(com.muyeon.app.navigation.Screen.Points.route) },
                    )
                    // ★ 2026-12-09 친구 초대 이벤트 팝업 — 기프티콘 팝업이 떠 있으면 그 뒤로.
                    com.muyeon.app.ui.invite.InvitePopupHost(onOpenPath = ::openWeb)
                    FloatingOverlay(
                        api = remember { FloatingApi { TokenManager.getAccessToken(this@MainActivity) } },
                        onOpenChatList = { ChatActivity.startList(this@MainActivity, "") },
                        // 인증 완료 '시작하기' — 그 유형으로 바꾸고 첫 화면으로(웹 __onRoleApproved: 전문 유형은 /jobs).
                        onRoleApproved = { role -> viewModel.onTypePicked(role) },
                    )
                    // 연결 실패·타임아웃 → '다시 시도'(웹 GlobalNetworkOverlay 와 같은 문구·버튼).
                    val retry by NetworkRetryHost.pending.collectAsStateWithLifecycle()
                    com.muyeon.app.common_components.dialog.CustomDialog(
                        title = getString(R.string.net_retry_title),
                        content = getString(R.string.net_retry_body),
                        leftButtonText = getString(R.string.common_close),
                        rightButtonText = getString(R.string.common_retry),
                        buttonCount = 2,
                        alignment = com.muyeon.app.common_components.dialog.ContentAlignment.Middle,
                        onDismiss = { NetworkRetryHost.resolve(false) },
                        onLeftButtonClick = { NetworkRetryHost.resolve(false) },
                        onRightButtonClick = { NetworkRetryHost.resolve(true) },
                        showPopup = retry,
                    )
                    com.muyeon.app.common_components.dialog.CustomDialog(
                        title = getString(R.string.main_exit_title),
                        content = null,
                        leftButtonText = getString(R.string.common_cancel),
                        rightButtonText = getString(R.string.main_exit_confirm),
                        buttonCount = 2,
                        alignment = com.muyeon.app.common_components.dialog.ContentAlignment.Middle,
                        onDismiss = { showExit = false },
                        onLeftButtonClick = { showExit = false },
                        onRightButtonClick = { showExit = false; finish() },
                        showPopup = showExit,
                    )
                    // ★ 2026-12-05 앱 전체 위 배너 — 보낸 뒤 "○○님에게 보냈어요 [보기]" · 앱 쓰는 중 채팅 푸시(ChatActivity 와 상태 하나).
                    com.muyeon.app.ui.common.banner.TopBannerHost()
                }
            }
        }

        // ★ 2026-11-16 셸 이벤트는 다른 화면이 위에 떠 있어도(셸 STOPPED) 받는다 — 채팅·견적 응답 등에서 공통 관문으로
        //  유형을 바꿔도 전환 토스트가 뜨고, '유형 추가'면 회원유형 화면이 그 위에 열린다(ShellTypeSwitch).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) { viewModel.events.collect(::onEvent) }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { s ->
                        // 플로팅(채팅 버튼) 표시 판정은 웹 라우트 기준이다 — 앱 탭도 같은 주소를 알린다.
                        //  ★ 12-05 상세 화면이 떠 있으면 상세 경로를 그대로 둔다(AppNavHost 가 알린 값).
                        FloatingState.syncShellRoute(MainTab.fromKey(s.selectedKey)?.webPath)
                    }
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // 2계층(구인구직·커뮤니티·공간)이면 1계층으로, 홈이 아니면 홈으로, 홈이면 종료 확인.
                if (viewModel.backToMain()) return
                if (viewModel.state.value.selectedKey != MainTab.HOME.key) viewModel.selectTab(MainTab.HOME)
                else confirmExit()
            }
        })

        // ★ 2026-12-06 디버그 빌드 실기기 확인용 — `--ez shopFake true` 면 쇼핑 화면을 가짜 데이터로(운영 서버에 쇼핑 API 가 아직 없을 때).
        com.muyeon.app.ui.shop.ShopDataSwitch.applyFromIntent(com.muyeon.app.BuildConfig.DEBUG, intent?.getBooleanExtra(com.muyeon.app.ui.shop.ShopDataSwitch.EXTRA_FAKE, false) == true)
        if (savedInstanceState == null) handleEntry(intent)
        applyDebugInvitePopup(intent)
        applyDebugSignupWelcome(intent)
    }

    /**
     * ★ 2026-12-09 디버그 빌드 실기기 확인용 — `--ei debugInvitePopup n` 이면 친구 초대 팝업을 도와준 친구 n명(가짜 수치)으로 띄운다.
     *   로그인·서버 없이. -1 이면 기기에 남긴 '다시 보지 않기'·오늘 띄움 기록을 지운다. 릴리스 빌드는 아무 일도 하지 않는다.
     */
    private fun applyDebugInvitePopup(intent: Intent?) {
        if (!com.muyeon.app.BuildConfig.DEBUG || intent?.hasExtra(EXTRA_DEBUG_INVITE_POPUP) != true) return
        val n = intent.getIntExtra(EXTRA_DEBUG_INVITE_POPUP, 0)
        intent.removeExtra(EXTRA_DEBUG_INVITE_POPUP)
        if (n < 0) invitePopup.debugReset() else invitePopup.debugShow(n)
    }

    /** ★ 2026-12-20 디버그 빌드 실기기 확인용 — `--ei debugSignupWelcome n` 이면 가입 축하 시트를 nP · 견적 200P 로 띄운다. */
    private fun applyDebugSignupWelcome(intent: Intent?) {
        if (!com.muyeon.app.BuildConfig.DEBUG || intent?.hasExtra(EXTRA_DEBUG_SIGNUP_WELCOME) != true) return
        val n = intent.getIntExtra(EXTRA_DEBUG_SIGNUP_WELCOME, 1000)
        intent.removeExtra(EXTRA_DEBUG_SIGNUP_WELCOME)
        signupWelcome.debugShow(n.toLong(), 200)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleEntry(intent)
        applyDebugInvitePopup(intent)
        applyDebugSignupWelcome(intent)
    }

    override fun onStart() {
        super.onStart()
        // 앱을 켰다·앞으로 돌아왔다 — 공연 칸 새 글 점.
        viewModel.onForeground()
        // ★ 2026-12-18 친구 초대 팝업은 앱을 켜거나 돌아올 때 저절로 띄우지 않는다(사용자 요청 — 앱 시작하자마자 뜨면 불편).
        //   팝업 코드(InvitePopupObserver·InvitePopupHost)는 남겨 둠 — 나중에 혜택 화면에서 사용자가 뭔가 했을 때 check() 로 띄울 수 있다.
    }

    override fun onPause() {
        NetworkRetryHost.hostVisible = false
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        NetworkRetryHost.hostVisible = true
        // 웹 창에서 로그인·로그아웃·유형 전환을 하고 돌아왔을 수 있다.
        viewModel.onResume()
        viewModel.detectRegionIfNeeded { DeviceLocation.lastKnown(this) }
        FloatingState.requestRefresh()
        ActiveRole.syncFromServer(this)
        // ★ 2026-12-20 가입 축하 — 로그인하고 돌아온 첫 화면에서 한 번(서버가 show 일 때만).
        signupWelcome.check()
        FloatingState.syncShellRoute(MainTab.fromKey(viewModel.state.value.selectedKey)?.webPath)
    }

    override fun onDestroy() {
        liveCount--
        super.onDestroy()
    }

    /** 들어온 목적지 — 탭 지정 / 웹 경로(네이티브 화면 복귀·푸시·링크). */
    private fun handleEntry(intent: Intent) {
        intent.getStringExtra(EXTRA_TAB)?.let { key ->
            intent.removeExtra(EXTRA_TAB)
            MainTab.fromKey(key)?.let(viewModel::selectTab)
        }
        if (intent.getStringExtra(EXTRA_NOTIFICATION_URL).isNullOrEmpty() && com.muyeon.app.utils.AppLinkManager.consumeInto(intent)) {
            com.muyeon.app.analytics.Analytics.deeplinkOpen(intent.getStringExtra("type"), intent.getStringExtra(EXTRA_NOTIFICATION_URL))
            intent.getStringExtra(EXTRA_NOTIFICATION_URL)?.let { openPath(it, viaLink = true) }
            intent.removeExtra(EXTRA_NOTIFICATION_URL)
            return
        }
        // ★ 2026-12-05 스타일 알림(STYLE_LIKE·STYLE_COMMENT·STYLE_REPLY·STYLE_MENTION 태그) — data.stylePostId 로 앱 스타일 상세(주소가 없어도).
        val stylePostId = intent.getStringExtra("stylePostId")?.toLongOrNull()
        if (stylePostId != null && stylePostId > 0 && intent.getStringExtra("type") in STYLE_PUSH_TYPES) {
            intent.removeExtra("stylePostId")
            com.muyeon.app.analytics.Analytics.pushOpen(intent.getStringExtra("type"), intent.getStringExtra(EXTRA_NOTIFICATION_URL))
            intent.removeExtra(EXTRA_NOTIFICATION_URL)
            // ★ 12-05 댓글·답글 알림은 commentId 를 붙인다 — 상세가 댓글 시트를 열고 그 댓글로 내려가 칠한다(iOS CustomAppDelegate 같음).
            val commentId = intent.getStringExtra("commentId")?.toLongOrNull()?.takeIf { it > 0 && intent.getStringExtra("type") != "STYLE_LIKE" }
            intent.removeExtra("commentId")
            viewModel.openRoute(com.muyeon.app.navigation.Screen.StylePost.build(stylePostId, commentId))
            return
        }
        // ★ 2026-12-21 대타 평가 알림(SUB_RATE_REQUEST·SUB_RATE_REMIND·SUB_PAY_CHECK) — data.applicationId 로 앱 평가 화면(주소가 없어도).
        val rateAppId = intent.getStringExtra("applicationId")?.toLongOrNull()
        if (rateAppId != null && rateAppId > 0 && intent.getStringExtra("type") in SUB_RATE_PUSH_TYPES) {
            intent.removeExtra("applicationId")
            com.muyeon.app.analytics.Analytics.pushOpen(intent.getStringExtra("type"), intent.getStringExtra(EXTRA_NOTIFICATION_URL))
            intent.removeExtra(EXTRA_NOTIFICATION_URL)
            openPath("/sub-rating/$rateAppId", viaLink = false)
            return
        }
        intent.getStringExtra(EXTRA_NOTIFICATION_URL)?.takeIf { it.isNotEmpty() }?.let { url ->
            intent.removeExtra(EXTRA_NOTIFICATION_URL)
            com.muyeon.app.analytics.Analytics.pushOpen(intent.getStringExtra("type"), url)
            // ★ 2026-11-08 푸시 data 우선(iOS CustomAppDelegate.routePushPayload 와 같다) —
            //  lessonId(레슨 일정·변경·취소·리마인더) → 그 레슨 상세, reviewTeacherId(후기 도착) → 받은 후기.
            val lessonId = intent.getStringExtra("lessonId")?.toIntOrNull()?.also { intent.removeExtra("lessonId") }
            val reviewTeacherId = intent.getStringExtra("reviewTeacherId")?.toIntOrNull()?.also { intent.removeExtra("reviewTeacherId") }
            // ★ 2026-12-19 레슨 요청 이어쓰기 알림(type QUOTE_DRAFT_REMIND · screen quoteDraft) — 서버 초안으로 바로 이어 쓴다.
            val quoteDraft = intent.getStringExtra("type") == "QUOTE_DRAFT_REMIND" || intent.getStringExtra("screen") == "quoteDraft"
            when {
                quoteDraft -> com.muyeon.app.ui.quote.QuoteWizardActivity.start(this, null, null, resumeDraft = true)
                lessonId != null && lessonId > 0 -> com.muyeon.app.ui.lesson.LessonActivity.startDetail(this, lessonId)
                reviewTeacherId != null && reviewTeacherId > 0 -> com.muyeon.app.ui.resume.ResumeActivity.startReviewList(this, reviewTeacherId)
                else -> openPath(url, viaLink = false)
            }
        }
        if (intent.getBooleanExtra(EXTRA_STAGE, false)) {
            intent.removeExtra(EXTRA_STAGE)
            val route = intent.getStringExtra(EXTRA_STAGE_ROUTE).also { intent.removeExtra(EXTRA_STAGE_ROUTE) }
            openCastingStage(route)
        }
        intent.getStringExtra(EXTRA_PATH)?.takeIf { it.isNotEmpty() }?.let { path ->
            intent.removeExtra(EXTRA_PATH)
            val backToNoti = intent.getBooleanExtra(EXTRA_RETURN_NOTI, false).also { intent.removeExtra(EXTRA_RETURN_NOTI) }
            openPath(path, viaLink = false, returnToNotifications = backToNoti)
        }
    }

    /** 경로 열기 — 앱 탭 주소면 탭, 아니면 웹 창. 다른 사이트 주소는 웹 창이 그대로 연다. */
    /** 웹 창 열기 — 단, 웹이 열리자마자 네이티브로 넘기는 주소(이력서 관리·레슨 일정)는 웹 창 없이 바로(두 겹 방지). */
    private fun openWeb(path: String) {
        // ★ 2026-11-08 웹 로그인 주소(/login?redirect=…) — 앱 로그인 화면으로(셸의 login 액션·MY 비회원 [로그인] 이 모두 이 길).
        if (com.muyeon.app.ui.auth.LoginActivity.isLoginPath(path)) { com.muyeon.app.ui.auth.LoginActivity.startFromPath(this, path); return }
        val t = com.muyeon.app.navigation.NativeRoutes.resolve(path)
        if (t is com.muyeon.app.navigation.NativeRoutes.Target.Action &&
            com.muyeon.app.webview.NativeActionRouter.open(this, t.action, org.json.JSONObject(t.data))) return
        // ★ 2026-11-08 탭 위 앱 화면(공지·FAQ·찜 … MY 메뉴에서 옮긴 화면)도 웹 창 없이 바로.
        if (t is com.muyeon.app.navigation.NativeRoutes.Target.Route) { openRoute(t, path); return }
        WebViewActivity.startPath(this, path)
    }

    private fun openPath(urlOrPath: String, viaLink: Boolean, returnToNotifications: Boolean = false) {
        val base = com.muyeon.app.utils.Constants.getBaseUrl(this).trimEnd('/')
        val path = if (urlOrPath.startsWith(base)) urlOrPath.removePrefix(base).ifEmpty { "/" } else urlOrPath
        if (com.muyeon.app.ui.auth.LoginActivity.isLoginPath(path)) { com.muyeon.app.ui.auth.LoginActivity.startFromPath(this, path); return }
        when (val target = com.muyeon.app.navigation.NativeRoutes.resolve(path)) {
            is com.muyeon.app.navigation.NativeRoutes.Target.Tab -> {
                viewModel.backToTabs()
                // ★ 12-09 [스타일 둘러보기](/style?chip=latest)만 기본 칩([전체]).
                //   그냥 /style(웹 화면 왼쪽 위 뒤로가기 등)은 보던 칩([이벤트]) 그대로 — 뒤로 나왔는데 [전체]로 바뀌던 문제.
                if (target.tab == MainTab.STYLE && com.muyeon.app.ui.style.StyleChipLink.wantsUploadSheet(path)) viewModel.openStyleUpload()
                else if (target.tab == MainTab.STYLE && com.muyeon.app.ui.style.StyleChipLink.wantsDefaultChip(path)) viewModel.openStyleDefault()
                else viewModel.selectTab(target.tab)
                return
            }
            is com.muyeon.app.navigation.NativeRoutes.Target.Route -> { openRoute(target, path, returnToNotifications); return }
            is com.muyeon.app.navigation.NativeRoutes.Target.Action -> {
                if (com.muyeon.app.webview.NativeActionRouter.open(this, target.action, org.json.JSONObject(target.data))) return
            }
            null -> Unit
        }
        WebViewActivity.startPath(this, path, viaLink = viaLink)
    }

    /** 탭 위 앱 화면 — 로그인해야 보는 화면인데 비회원이면 앱 로그인 화면부터(마치면 [path] 로 openPath — 그 주소가 다시 이 화면을 연다). */
    private fun openRoute(t: com.muyeon.app.navigation.NativeRoutes.Target.Route, path: String, returnToNotifications: Boolean = false) {
        if (t.auth && TokenManager.getAccessToken(this).isNullOrBlank()) {
            com.muyeon.app.ui.auth.LoginActivity.start(this, path)
            return
        }
        viewModel.openRoute(t.route, returnToNotifications)
    }

    private fun onEvent(e: MainEvent) {
        when (e) {
            is MainEvent.OpenWebPath -> openPath(e.path, viaLink = false)
            is MainEvent.TypeSwitched -> {
                Toast.makeText(this, getString(R.string.main_type_switched, ActiveRole.label(e.type)), Toast.LENGTH_SHORT).show()
                // 전문 유형으로 바뀌면 첫 화면은 홈(웹은 그 자리에 머문다 — 강사 탭은 새 목록에 없어 홈으로 간다).
            }
            MainEvent.TypeSwitchFailed -> Toast.makeText(this, R.string.main_type_switch_failed, Toast.LENGTH_SHORT).show()
            is MainEvent.Message -> Toast.makeText(this, e.text, Toast.LENGTH_SHORT).show()
            is MainEvent.OpenRoleManage -> OnboardingActivity.startRoleManage(this, e.launch.rolesJson, e.launch.heroImage, e.activeType, completeInApp = true)
        }
    }

    /**
     * 캐스팅·무대 열기 — 커뮤니티 2계층의 캐스팅 탭(모든 회원에게 있다).
     *  [route] 링크로 열 그 화면(CastingStageActivity.linkRoute 값) — 그 위에 쌓는다.
     */
    private fun openCastingStage(route: String?) {
        val r = com.muyeon.app.ui.castingstage.StageRoutes.SHELL
        viewModel.selectTab(MainTab.CASTING)
        route?.let { viewModel.openRoute(r.link(it)) }
    }

    /** MY 길게 누르기 — 내 유형 시트(웹 ActiveTypeSheet 와 같은 줄 구성). */
    private fun showTypeSheet() {
        val s = viewModel.state.value
        if (!s.isLoggedIn || s.switchableTypes.isEmpty()) return
        val rows = s.switchableTypes.map { it to typeSheetLabel(it) }
        ActiveTypeSheet.showNative(this, rows, s.activeType, emptySet(), viewModel::onTypePicked)
    }

    /** 종료 확인 — 웹뷰 시절과 같은 무용연 팝업(CustomDialog). */
    private var showExit by androidx.compose.runtime.mutableStateOf(false)

    private fun confirmExit() { showExit = true }

    companion object {
        const val EXTRA_TAB = "muyeon.main.tab"
        const val EXTRA_PATH = "muyeon.main.path"
        /** ★ 2026-12-14 알림에서 연 탭 위 상세 — 뒤로 나오면 알림을 다시 연다. */
        const val EXTRA_RETURN_NOTI = "muyeon.main.returnNoti"
        /** ★ 2026-12-09 디버그 빌드 전용 — 친구 초대 팝업 강제 표시(applyDebugInvitePopup). */
        const val EXTRA_DEBUG_INVITE_POPUP = "debugInvitePopup"
        const val EXTRA_DEBUG_SIGNUP_WELCOME = "debugSignupWelcome"
        /** 푸시·링크 목적지(기존 WebViewActivity 와 같은 키 — SplashActivity·FCM 이 이 키로 싣는다). */
        const val EXTRA_NOTIFICATION_URL = "notification_url"
        /** ★ 2026-12-05 스타일 알림 data.type(서버 style.service notifySafe). */
        val STYLE_PUSH_TYPES = setOf("STYLE_LIKE", "STYLE_COMMENT", "STYLE_REPLY", "STYLE_MENTION")
        /** ★ 2026-12-21 대타 평가 알림 data.type(서버 sub-rating.service sendAsk · recheckPay). */
        val SUB_RATE_PUSH_TYPES = setOf("SUB_RATE_REQUEST", "SUB_RATE_REMIND", "SUB_PAY_CHECK")

        @Volatile private var liveCount = 0
        val isAlive: Boolean get() = liveCount > 0

        /** 유형 시트 한 줄 이름 — 유형 정보 표의 긴 이름(학원·원장 · 공연팀·기획자). */
        fun typeSheetLabel(type: String): String = com.muyeon.domain.model.member.ActiveTypeInfos.of(type).long

        private fun intent(context: Context) = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        /** 앱 탭으로 — 위에 쌓인 창(웹·네이티브)을 닫는다. 앱이 꺼져 있었으면 새로 띄운다. */
        fun openTab(context: Context, tab: MainTab) {
            val i = intent(context).putExtra(EXTRA_TAB, tab.key)
            if (!isAlive) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(i)
        }

        /** 경로로 — 앱 탭 주소면 탭, 아니면 웹 창(위 창들은 닫힌다). NativeWebRoute 가 쓴다. */
        fun openPath(context: Context, path: String, returnToNotifications: Boolean = false) {
            val i = intent(context).putExtra(EXTRA_PATH, path)
            if (returnToNotifications) i.putExtra(EXTRA_RETURN_NOTI, true)
            if (!isAlive) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(i)
        }

        const val EXTRA_STAGE = "muyeon.main.stage"
        const val EXTRA_STAGE_ROUTE = "muyeon.main.stage.route"

        /** 캐스팅·무대(웹 openCastingStage · 다른 화면 링크) — 셸 안 화면으로 연다. 위에 쌓인 창은 닫힌다. */
        fun openCastingStage(context: Context, route: String?) {
            val i = intent(context).putExtra(EXTRA_STAGE, true).putExtra(EXTRA_STAGE_ROUTE, route)
            if (!isAlive) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(i)
        }

        /** 앱 시작(SplashRouter) — 푸시·링크 extras 를 그대로 옮겨 싣는다. */
        fun launch(context: Context, extras: Bundle?) {
            val i = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            extras?.let(i::putExtras)
            context.startActivity(i)
        }
    }
}
