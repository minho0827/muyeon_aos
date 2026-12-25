package com.muyeon.app.ui.benefits.debug

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.ui.benefits.BenefitsResult
import com.muyeon.app.ui.benefits.BenefitsScreen
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.points.PointsResult
import com.muyeon.app.ui.points.PointsScreen
import com.muyeon.app.ui.quote.respond.QuoteRespondActions
import com.muyeon.app.ui.quote.respond.QuoteRespondApi
import com.muyeon.app.ui.quote.respond.QuoteRespondScreen
import com.muyeon.app.ui.quote.respond.QuoteRespondState
import com.muyeon.app.ui.resume.ResumeApi
import com.muyeon.app.ui.resume.ResumeEditScreen
import com.muyeon.app.ui.resume.ResumeMode

/**
 * ★ 2026-12-16 디버그 빌드 전용 — 운영 서버 없이(PointsStub) 포인트 2차 화면을 진짜 화면 그대로 연다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.benefits.debug.PointsDebugActivity
 *     --es screen benefits     benefits(혜택 — 미션 [참여]는 시험용 빈 화면으로) | quote(견적 보내기 — 402 → 모으기) | resume(강사 프로필 저장 +500P)
 *     --es benefits ok         ok | off | error | network
 *     --ei failTimes 1
 *     --el balance 50
 *     --ez checked false       오늘 출석함
 *     --ez drawn false         오늘 뽑기함
 *     --ez many true           미션 19줄(스크롤 시험)
 *     --ez reward true         프로필 저장 응답 reward
 *     --ez rewardWaiting false 무용수 프로필처럼 7일 뒤 적립(waitingUntil — 동전 없이 '적립 예정')
 *     --el slow 0              GET /benefits 늦게(ms)
 *     --ez keep false          가짜 서버 값을 처음으로 돌리지 않음(같은 프로세스에서 이어서)
 *     --es sns go              ★ 12-18 sns_instagram 시작: go | waiting(관리자 확인 중) | rejected(반려 · 다시 올리기)
 *     --ei proofFail 0         SNS 인증 보내기 500 횟수
 *
 *   ★ 2026-12-17 3차 화면:
 *     --es screen postings      내 공고(끌어올리기 · 내일 다시 · 강조 중 · 반려됨) — 카드 [공고 보기]는 시험용 빈 화면으로
 *     --es screen quoteDetail   내 레슨 요청 201(알림 받은/본 강사님 · 재알림 · 조건 넓혀 다시 보내기)
 *     --es screen subs|casting|hire  공개 목록(끌어올림 칩 + 주황 테두리)
 *     --ez phase3 true         false = 스위치 꺼짐(새 칸 없음 · 새 길 404)
 *     --ez resendZero false    다시 보내기 미리 세기 늘 0명
 *     --ei resendLeft 3
 *     --ei boostFail 0         다시 보내기 정보 실패 횟수(오류 → 다시 시도)
 *
 *   ★ 2026-12-17 대표 사진 기본 이미지(비트) — CoverStub:
 *     --es screen coverJob|coverSub|coverCasting|coverLesson   쓰기 화면(저장하면 '저장 완료' 화면)
 *     --es screen hire|casting  목록 카드(사진 없는 줄 = 비트 이미지)
 *     --ez cover true          false = 스위치 꺼짐(예전 사진 칸 그대로)
 *     --ei coverFail 0         GET /default-covers 실패 횟수(오류 = 예전 칸)
 *
 *   ★ 12-17 관리자 금액 바꿈 흉내: --es costs "POSTING_BUMP=400,REMIND=150,LESSON_REQUEST_BROADCAST=700,drawMin=30,drawMax=300,streakDays=4,streakBonus=3"
 *
 *   ★ 12-17 포인트 구매(가짜 스토어 FakePointBilling):
 *     --es screen purchase|points|quote   구매 화면 · 포인트 화면 [포인트 구매] · 견적 402 → 부족 시트 [포인트 구매]
 *     --es purchaseMode ok      ok | cancel | fail | unavailable | pending
 *     --ez purchase true        false = 구매 스위치 꺼짐(버튼 없음)
 *     --ei purchaseFail 0       서버 확인 실패(500) 횟수
 *     --es purchaseOwned P3000  결제됐는데 서버 확인 못 한 구매 하나(앱 시작 재전송) · --ez resend true 로 바로 재전송
 *
 *   ★ 12-17 홈 위 바 P 동전:
 *     --es screen home          홈(로그인 흉내) — P 동전 → 혜택. --es benefits off 면 P 없음(GET /points/me enabled=false)
 *
 *   ★ 12-18 미션 [참여]를 진짜 앱 경로로(NativeRoutes → NativeActionRouter — 앱 화면이 없는 주소만 시험용 빈 화면):
 *     --ez realOpen false       true = 진짜 경로(예: AI로 레슨 만들기 → AiLessonActivity)
 *     --es aiTemplates ok       ok | off(AI 꺼짐 → 일반 개설) — AiLessonStub GET /lesson-templates
 *     --ez profileReady true    false = 프로필 미등록(AI 화면에 '프로필 등록 필요' 팝업)
 *
 *   요청 기록: adb logcat -s PointsStub
 */
class PointsDebugActivity : ResultActivity() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PointsStub.install()
        if (savedInstanceState == null && !intent.getBooleanExtra("keep", false)) {
            PointsStub.reset(configOf(intent))
            // ★ 12-17 포인트 계속 모으기 A안 — --ez earn false(스위치 꺼짐) · --es qna ok|empty|error|off · --ez identity · --ez mission · --ei promoLessons
            com.muyeon.app.ui.earnloop.debug.EarnLoopStub.reset(
                com.muyeon.app.ui.earnloop.debug.EarnLoopStub.Config(
                    on = intent.getBooleanExtra("earn", true), qna = intent.getStringExtra("qna") ?: "ok", qnaFail = intent.getIntExtra("qnaFail", 1),
                    identity = intent.getBooleanExtra("identity", false), mission = intent.getBooleanExtra("mission", true), promoLessons = intent.getIntExtra("promoLessons", 2),
                    consent = intent.getBooleanExtra("consent", true), consentView = intent.getBooleanExtra("consentView", true), askerVerified = intent.getBooleanExtra("askerVerified", true), answerRole = intent.getBooleanExtra("answerRole", false),
                    grow = growOf(intent),
                ),
            )
            if (!intent.getBooleanExtra("keepDraft", false)) getSharedPreferences("qna_draft", MODE_PRIVATE).edit().clear().commit()
            if (intent.getBooleanExtra("realOpen", false)) {
                // 진짜 경로는 로그인 검사를 거친다 — 가짜 토큰(요청은 가짜 서버가 받는다).
                //  채팅 소켓은 진짜 서버에 붙어 가짜 토큰을 TOKEN_EXPIRED 로 돌려보낸다 — 이 화면이 떠 있는 동안 강제 로그아웃을 막는다(onDestroy 에서 풂).
                if (com.muyeon.app.utils.TokenManager.getAccessToken(this).isNullOrBlank()) com.muyeon.app.utils.TokenManager.saveTokens(this, FAKE_TOKEN, FAKE_TOKEN)
                holdForceLogout(true)
                com.muyeon.app.ui.ailesson.debug.AiLessonStub.reset()
                com.muyeon.app.ui.ailesson.debug.AiLessonStub.config = com.muyeon.app.ui.ailesson.debug.AiLessonStub.Config(
                    templates = intent.getStringExtra("aiTemplates") ?: "ok",
                    profileReady = intent.getBooleanExtra("profileReady", true),
                )
                com.muyeon.app.ui.ailesson.PrefsAiLessonDraftStore(this).clear()
            }
            com.muyeon.app.ui.cover.debug.CoverStub.reset(intent.getBooleanExtra("cover", true), intent.getIntExtra("coverFail", 0))
            // ★ 12-18 파워 공고 — --ez power true(false = 스위치 꺼짐 404) · --ez powerSeen false(안내 본 적)
            com.muyeon.app.ui.postingai.debug.PostingAiStub.reset(intent.getStringExtra("postingAi") ?: "ok")
            if (!intent.getBooleanExtra("keepDraft", false)) getSharedPreferences("posting_draft", MODE_PRIVATE).edit().clear().commit()
            com.muyeon.app.ui.jobposting.power.debug.PowerStub.reset(intent.getBooleanExtra("power", true), intent.getBooleanExtra("powerSeen", false))
            com.muyeon.app.ui.blocks.debug.BlocksStub.reset(intent.getBooleanExtra("legacy", false))
            if (!intent.getBooleanExtra("keepDraft", false)) com.muyeon.app.ui.lesson.LessonWizardDraftStore(this).run { clear(null); clear(501) }
            runCatching { org.koin.core.context.GlobalContext.get().get<com.muyeon.app.ui.cover.DefaultCoverRepository>().clearCache() }
            // ★ 12-17 금액은 가짜 서버 값으로 다시 받는다(저장 값 비움 → 지금 값 → 가짜 서버 값).
            com.muyeon.app.ui.points.PointCosts.resetForTest(this)
            com.muyeon.app.ui.points.PointCosts.refresh(force = true)
            // ★ 12-17 포인트 구매 — 가짜 스토어로 바꿔 끼운다(구독 창구 · 운영 스토어는 건드리지 않음).
            val owned = intent.getStringExtra("purchaseOwned")?.takeIf { it.isNotBlank() }?.let {
                listOf(com.muyeon.app.ui.points.purchase.StorePurchase("kr.co.muyeon.app.points.${it.removePrefix("P")}", "tok-owned-$it", "GPA.OWNED"))
            }.orEmpty()
            com.muyeon.app.ui.points.purchase.debug.FakePointBilling.reset(intent.getStringExtra("purchaseMode") ?: "ok", owned)
            org.koin.core.context.loadKoinModules(
                org.koin.dsl.module {
                    single<com.muyeon.app.ui.points.purchase.PointBilling> { com.muyeon.app.ui.points.purchase.debug.FakePointBilling }
                    single { com.muyeon.app.ui.points.purchase.PointPurchaseSync(get(), get()) }
                },
            )
            // ★ 12-18 구매 스위치는 1분 동안 다시 안 묻는다 — 시험마다 가짜 서버 값으로 바로 다시 받는다(앞 시험의 꺼짐이 남지 않게).
            org.koin.core.context.GlobalContext.get().get<com.muyeon.app.ui.points.purchase.PointPurchaseSync>().refreshVisible(force = true)
            if (intent.getBooleanExtra("resend", false)) org.koin.core.context.GlobalContext.get().get<com.muyeon.app.ui.points.purchase.PointPurchaseSync>().flushUnfinished()
        }
        val screen = intent.getStringExtra("screen") ?: "benefits"
        // ★ 12-17 홈 — 로그인 흉내(토큰이 없으면 가짜 토큰) · 포인트 값은 새로 받는다.
        if (screen == "home") {
            val koin = org.koin.core.context.GlobalContext.get()
            val real = koin.get<com.muyeon.domain.common.TokenStore>()
            koin.loadModules(
                listOf(
                    org.koin.dsl.module {
                        single<com.muyeon.domain.common.TokenStore> {
                            object : com.muyeon.domain.common.TokenStore {
                                override fun accessToken() = real.accessToken() ?: "debug"
                                override fun myUserId(): Long? = real.myUserId() ?: 9L
                            }
                        }
                        single { com.muyeon.app.ui.benefits.BenefitsAccess(get(), get(), get()) }
                    },
                ),
                allowOverride = true,
            )
        }
        // ★ 12-17 글 · 사진 블록 — 사진 고르기는 가짜(고를 때마다 picks 장).
        com.muyeon.app.ui.blocks.debug.BlocksStub.installPicker(intent.getIntExtra("picks", 2))
        setEdgeContent {
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                when (screen) {
                    "quote" -> Quote()
                    "home" -> Home()
                    "coverJob", "coverSub", "jobEdit", "subEdit", "coverCasting", "coverLesson" -> CoverWrite(screen)
                    "blocksLesson", "blocksLessonEdit", "blocksJob", "blocksJobEdit" -> BlocksWrite(screen)
                    "lessonDetail" -> com.muyeon.app.ui.lesson.LessonContentDetailScreen(
                        api = remember { com.muyeon.app.ui.lesson.LessonBrowseApi(null) }, lessonProductId = 501,
                        onClose = { finish() }, onSelectLesson = {}, onSelectTeacher = {},
                    )
                    "purchase" -> com.muyeon.app.ui.points.purchase.PointPurchaseScreen(onBack = { finish() })
                    // ★ 12-17 포인트 계속 모으기 A안
                    "qna" -> com.muyeon.app.ui.earnloop.qna.DanceQnaHost(onBack = { finish() }, onOpenPath = { p -> Toast.makeText(this@PointsDebugActivity, p, Toast.LENGTH_SHORT).show() })
                    "promo" -> com.muyeon.app.ui.earnloop.promo.LessonPromoScreen(onBack = { finish() }, onCreateLesson = { Toast.makeText(this@PointsDebugActivity, "/lessons/create", Toast.LENGTH_SHORT).show() })
                    "sentQuotes" -> Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White)) {
                        MainTopBar(title = "보낸 견적", primary = false, onBack = { finish() })
                        com.muyeon.app.ui.quote.SentQuotesList(api = remember { com.muyeon.app.ui.quote.QuoteApi(null) }, onOpen = { })
                    }
                    "points" -> com.muyeon.app.ui.points.PointsScreen(onBack = { finish() })
                    "resume" -> Resume()
                    "postings" -> Postings()
                    "quoteDetail" -> QuoteDetail()
                    "subs" -> com.muyeon.app.ui.recruit.SubsScreen(recruitActions())
                    "hire" -> com.muyeon.app.ui.recruit.HireScreen(recruitActions())
                    "casting" -> com.muyeon.app.ui.castingstage.screens.StageCastingListScreen(
                        remember { com.muyeon.app.ui.castingstage.data.CastingStageApi(null) }, onBack = { finish() }, onOpen = { },
                    )
                    else -> Benefits()
                }
            }
        }
    }

    override fun onDestroy() {
        if (intent.getBooleanExtra("realOpen", false) && isFinishing) {
            if (com.muyeon.app.utils.TokenManager.getAccessToken(this) == FAKE_TOKEN) com.muyeon.app.utils.TokenManager.clearTokens(this)
            holdForceLogout(false)
        }
        super.onDestroy()
    }

    private companion object { const val FAKE_TOKEN = "points.stub.token" }

    /** 디버그 전용 — ForceLogout 의 '처리 중' 깃발을 세워 두면 trigger 가 아무것도 안 한다. */
    private fun holdForceLogout(hold: Boolean) {
        runCatching {
            val f = com.muyeon.app.chat.socket.ForceLogout::class.java.getDeclaredField("handled").apply { isAccessible = true }
            (f.get(null) as java.util.concurrent.atomic.AtomicBoolean).set(hold)
        }
    }

    /** ★ 12-18 --ez realOpen true — 앱 셸(MainActivity.openPath)과 같은 경로표로 앱 화면을 연다. 열었으면 true. */
    private fun openReal(path: String): Boolean {
        if (!intent.getBooleanExtra("realOpen", false)) return false
        val t = com.muyeon.app.navigation.NativeRoutes.resolve(path) as? com.muyeon.app.navigation.NativeRoutes.Target.Action ?: return false
        return com.muyeon.app.webview.NativeActionRouter.open(this, t.action, org.json.JSONObject(t.data))
    }

    /** 혜택 — 앱 셸(AppNavHost)과 같은 쌓기: 미션 [참여] = 위에 화면 한 장, 뒤로 = 혜택(보던 자리). */
    @Composable
    private fun Benefits() {
        val nav = rememberNavController()
        NavHost(nav, startDestination = "benefits") {
            composable("benefits") { entry ->
                val pointsReturned by entry.savedStateHandle.getStateFlow(PointsResult.KEY_REFRESH, false).collectAsState()
                val top = { nav.currentBackStackEntry == entry }
                BenefitsScreen(
                    onBack = { if (top()) finish() },
                    onMyPoints = { if (top()) nav.navigate("points") },
                    onStyle = { if (top()) nav.navigate("target?path=/style") },
                    onLessons = { if (top()) nav.navigate("target?path=/lessons") },
                    returned = pointsReturned,
                    onReturnHandled = { entry.savedStateHandle[PointsResult.KEY_REFRESH] = false },
                    onOpenPath = { p -> if (top() && !openReal(p)) nav.navigate("target?path=" + android.net.Uri.encode(p)) },
                    onOpenExternal = { url -> if (top()) nav.navigate("target?path=" + android.net.Uri.encode(url)) },
                    onBeetStore = { if (top()) nav.navigate("beetStore") },
                )
            }
            composable("beetStore") { entry ->
                val open = { p: String -> if (nav.currentBackStackEntry == entry) nav.navigate("target?path=" + android.net.Uri.encode(p)) }
                com.muyeon.app.ui.earnloop.beet.grow.store.BeetStoreScreen(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }, onOpenPath = open, onOpenExternal = open, onInvite = { if (nav.currentBackStackEntry == entry) nav.navigate("snackInvite") })
            }
            composable("snackInvite") { entry -> com.muyeon.app.ui.earnloop.beet.invite.SnackInviteScreen(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }) }
            composable("target?path={path}") { entry ->
                val path = entry.arguments?.getString("path").orEmpty()
                val back = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }
                BackHandler { back() }
                Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).testTag("debug.target")) {
                    MainTopBar(title = "이동한 화면", primary = false, onBack = { back() })
                    Text(path, Modifier.padding(20.dp).testTag("debug.target.path"))
                }
            }
            composable("points") { entry ->
                val benefitsReturned by entry.savedStateHandle.getStateFlow(BenefitsResult.KEY_REFRESH, false).collectAsState()
                PointsScreen(
                    onBack = {
                        if (nav.currentBackStackEntry == entry) {
                            nav.previousBackStackEntry?.savedStateHandle?.set(PointsResult.KEY_REFRESH, true)
                            nav.popBackStack()
                        }
                    },
                    onBenefits = {
                        if (nav.currentBackStackEntry == entry) {
                            nav.previousBackStackEntry?.savedStateHandle?.set(PointsResult.KEY_REFRESH, true)
                            nav.popBackStack()
                        }
                    },
                    returned = benefitsReturned,
                    onReturnHandled = { entry.savedStateHandle[BenefitsResult.KEY_REFRESH] = false },
                )
            }
        }
    }

    /** ★ 12-17 홈 — 앱 셸과 같은 쌓기: 위 바 P 동전 = 위에 혜택 한 장, 뒤로 = 홈. */
    @Composable
    private fun Home() {
        val nav = rememberNavController()
        NavHost(nav, startDestination = "home") {
            composable("home") { entry ->
                com.muyeon.app.ui.home.HomeScreen(
                    isLoggedIn = true,
                    actions = com.muyeon.app.ui.home.HomeActions(
                        openPath = { }, native = { _, _ -> }, openTab = { }, login = { }, dial = { }, mail = { },
                        openBenefits = { if (nav.currentBackStackEntry == entry) nav.navigate("benefits") },
                    ),
                )
            }
            composable("benefits") { entry ->
                val top = { nav.currentBackStackEntry == entry }
                BenefitsScreen(
                    onBack = { if (top()) nav.popBackStack() },
                    onMyPoints = { }, onStyle = { }, onLessons = { },
                    onOpenPath = { }, onOpenExternal = { },
                )
            }
        }
    }

    /** ★ 12-17 쓰기 화면 — 저장하면 '저장 완료'(본문은 CoverStub.saved). */
    @Composable
    private fun CoverWrite(screen: String) {
        var saved by rememberSaveable { mutableStateOf(false) }
        if (saved) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).testTag("debug.cover.saved")) { Text("저장 완료", Modifier.padding(20.dp)) }
            return
        }
        when (screen) {
            "coverJob" -> com.muyeon.app.ui.jobposting.JobPostingWizardScreen(
                api = remember { com.muyeon.app.ui.jobposting.JobPostingApi(null) }, jobId = null, onClose = { finish() }, onSaved = { saved = true },
                prefillId = intent.getStringExtra("prefill"),
            )
            // ★ 12-24 임시저장(602 · 702) · 마감(603) 공고 고치기.
            "jobEdit" -> com.muyeon.app.ui.jobposting.JobPostingWizardScreen(
                api = remember { com.muyeon.app.ui.jobposting.JobPostingApi(null) }, jobId = intent.getIntExtra("id", 602), onClose = { finish() }, onSaved = { saved = true },
            )
            "subEdit" -> com.muyeon.app.ui.subwizard.SubWizardScreen(onClose = { finish() }, onCreated = { saved = true }, editId = intent.getIntExtra("id", 702).toLong())
            "coverSub" -> com.muyeon.app.ui.subwizard.SubWizardScreen(onClose = { finish() }, onCreated = { saved = true })
            "coverCasting" -> com.muyeon.app.ui.castingstage.create.CastingCreateScreen(
                api = remember { com.muyeon.app.ui.castingstage.data.CastingStageApi(null) }, onClose = { finish() }, onCreated = { saved = true },
            )
            else -> com.muyeon.app.ui.lesson.LessonWizardScreen(
                api = remember { com.muyeon.app.ui.lesson.LessonWizardApi(null) }, lessonId = null, onClose = { finish() }, onCreated = { saved = true },
            )
        }
    }

    /** ★ 12-17 글 · 사진 블록 쓰기(새 글 · 고치기 레슨 501 · 채용 601) — 저장하면 '저장 완료'(본문은 CoverStub.saved). */
    @Composable
    private fun BlocksWrite(screen: String) {
        var saved by rememberSaveable { mutableStateOf(false) }
        if (saved) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).testTag("debug.cover.saved")) { Text("저장 완료", Modifier.padding(20.dp)) }
            return
        }
        when (screen) {
            "blocksJob", "blocksJobEdit" -> com.muyeon.app.ui.jobposting.JobPostingWizardScreen(
                api = remember { com.muyeon.app.ui.jobposting.JobPostingApi(null) }, jobId = if (screen == "blocksJobEdit") 601 else null,
                onClose = { finish() }, onSaved = { saved = true },
            )
            else -> com.muyeon.app.ui.lesson.LessonWizardScreen(
                api = remember { com.muyeon.app.ui.lesson.LessonWizardApi(null) }, lessonId = if (screen == "blocksLessonEdit") 501 else null,
                onClose = { finish() }, onCreated = { saved = true },
            )
        }
    }

    /** 견적 요청 하나 → 작성 시트 — QuoteGateDebugActivity 의 respond 와 같은 진짜 화면. */
    @Composable
    private fun Quote() {
        var compose by rememberSaveable { mutableStateOf(true) }
        val state = remember { QuoteRespondState(QuoteRespondApi(this), 101, { true }, compose, { compose = false }) }
        LaunchedEffect(Unit) { state.load() }
        QuoteRespondScreen(
            state,
            QuoteRespondActions({ finish() }, { id, _ -> Toast.makeText(this, "채팅방 $id", Toast.LENGTH_SHORT).show() }, { finish() }, { finish() }, {}, {}, {}, { _, _ -> }),
        )
    }

    /** 강사 이력서 새로 쓰기 → [저장] → +500P 팝업. */
    @Composable
    private fun Resume() {
        val api = remember { ResumeApi(null) }
        var saved by rememberSaveable { mutableStateOf(false) }
        if (saved) {
            Box(Modifier.fillMaxSize().testTag("debug.resume.saved")) { Text("저장 완료", Modifier.padding(20.dp)) }
            return
        }
        ResumeEditScreen(api = api, resumeId = null, mode = ResumeMode.TEACHER, onClose = { finish() }, onSaved = { saved = true })
    }

    /** ★ 3차 내 공고 — 앱 셸과 같은 쌓기: 카드 = 위에 화면 한 장, 뒤로 = 내 공고(보던 자리). */
    @Composable
    private fun Postings() {
        val nav = rememberNavController()
        val api = remember { com.muyeon.app.ui.jobposting.JobPostingApi(null) }
        NavHost(nav, startDestination = "postings") {
            composable("postings") { entry ->
                val top = { nav.currentBackStackEntry == entry }
                com.muyeon.app.ui.jobposting.MyPostingsScreen(
                    api = api,
                    onClose = { if (top()) finish() },
                    onEdit = { k, id -> if (top()) nav.navigate("target?path=" + android.net.Uri.encode("edit/$k/$id")) },
                    onCreate = { if (top()) nav.navigate("target?path=create") },
                    onApplicants = { k, id -> if (top()) nav.navigate("target?path=" + android.net.Uri.encode("applicants/$k/$id")) },
                    onView = { p -> if (top()) nav.navigate("target?path=" + android.net.Uri.encode("view/${p.kind}/${p.id}")) },
                )
            }
            composable("target?path={path}") { entry ->
                val path = entry.arguments?.getString("path").orEmpty()
                val back = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }
                BackHandler { back() }
                Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).testTag("debug.target")) {
                    MainTopBar(title = "이동한 화면", primary = false, onBack = { back() })
                    Text(path, Modifier.padding(20.dp).testTag("debug.target.path"))
                }
            }
        }
    }

    /** ★ 3차 내 레슨 요청 201 — QuoteHubActivity 의 받은 제안 상세와 같은 진짜 화면. */
    @Composable
    private fun QuoteDetail() {
        val api = remember { com.muyeon.app.ui.quote.QuoteApi(null) }
        com.muyeon.app.ui.quote.ReceivedQuoteDetailScreen(api = api, quoteId = 201, onBack = { finish() }, onOpenProfile = { }, onOpenChat = { })
    }

    private fun recruitActions() = com.muyeon.app.ui.recruit.RecruitActions(
        openPath = { p -> Toast.makeText(this, p, Toast.LENGTH_SHORT).show() }, native = { _, _ -> }, login = { },
    )

    /**
     * ★ 12-25 비트 키우기 — --es grow EGG|DROP|PEACH_BEAT|SKY_MATE|MINT_MASTER --ei growWaters 3 --es growOwner 이름(빈 글 = 모름) --es growName 몽글이 --ei growFeels 3
     *   --es growSnacks "jelly=3,cake=2"(빈 글 = 0개 · none = 표 없음) --ei growCells 5 --ez growWatered --ez growFed --es growBlock week_cap|month_cap --ei growFail 1 --es growStore open|waiting|done|rejected
     */
    private fun growOf(i: Intent) = com.muyeon.app.ui.earnloop.debug.GrowStub.Setup(
        form = i.getStringExtra("grow"), waters = i.getIntExtra("growWaters", 0), owner = (i.getStringExtra("growOwner") ?: "봄이").ifBlank { null }, name = i.getStringExtra("growName"),
        feels = i.getIntExtra("growFeels", 0), snacks = (i.getStringExtra("growSnacks") ?: "jelly=3").takeIf { it != "none" }, cells = i.getIntExtra("growCells", 5),
        watered = i.getBooleanExtra("growWatered", false), fed = i.getBooleanExtra("growFed", false), block = i.getStringExtra("growBlock"), fail = i.getIntExtra("growFail", 0), store = i.getStringExtra("growStore") ?: "open",
        buy = i.getStringExtra("growBuy") ?: "ok", lost = i.getBooleanExtra("growLost", false), invite = i.getStringExtra("growInvite") ?: "ok",
    )

    private fun configOf(i: Intent) = PointsStub.Config(
        benefits = i.getStringExtra("benefits") ?: "ok",
        failTimes = i.getIntExtra("failTimes", 1),
        balance = i.getLongExtra("balance", 50),
        checkedToday = i.getBooleanExtra("checked", false),
        drawn = i.getBooleanExtra("drawn", false),
        many = i.getBooleanExtra("many", true),
        reward = i.getBooleanExtra("reward", true),
        rewardWaiting = i.getBooleanExtra("rewardWaiting", false),
        slowMs = i.getLongExtra("slow", 0),
        phase3 = i.getBooleanExtra("phase3", true),
        resendZero = i.getBooleanExtra("resendZero", false),
        resendLeft = i.getIntExtra("resendLeft", 3),
        boostFail = i.getIntExtra("boostFail", 0),
        costs = i.getStringExtra("costs").orEmpty(),
        purchase = i.getBooleanExtra("purchase", true),
        showSpend = i.getBooleanExtra("showSpend", true),
        purchaseFail = i.getIntExtra("purchaseFail", 0),
        sns = i.getStringExtra("sns") ?: "go",
        proofFail = i.getIntExtra("proofFail", 0),
    )
}
