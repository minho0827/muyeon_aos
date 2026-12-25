package com.muyeon.app.ui.quote

import com.muyeon.app.ui.bit.homeEnabledOrFalse
import com.muyeon.app.ui.common.setEdgeContent

import com.muyeon.app.result.launchScreen
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import androidx.lifecycle.lifecycleScope
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.NativeWebRoute
import com.muyeon.app.webview.WebCallbacks
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * 견적 문진 풀스크린 — 웹 `openQuoteWizard` 브릿지로 진입.
 *  iOS `presentQuoteWizardDirect` 대응(카테고리/지정강사/프리필 인자 동일).
 *
 *  결과: QUOTES(제출하면 받은 요청 목록·대시보드가 다시 읽는다).
 */
class QuoteWizardActivity : com.muyeon.app.result.ResultActivity() {

    override val defaultResultKeys = setOf(com.muyeon.app.result.ResultKeys.QUOTES)

    companion object {
        private const val EXTRA_CATEGORY = "categoryId"
        private const val EXTRA_TARGET_TEACHER = "targetTeacherId"
        // '같은 조건으로 견적 요청' 프리필 — class/age/format 옵션 id 와 지역(iOS prefill).
        private const val EXTRA_PREFILL = "prefill"
        private const val EXTRA_REGION = "region"
        private const val EXTRA_REGION_CODE = "regionCode"
        // ★ 2026-12-19 이어쓰기 알림 · 딥링크(/quoteRequest?draft=1) — 묻지 않고 서버 초안으로 바로 이어 쓴다.
        private const val EXTRA_RESUME_DRAFT = "resumeDraft"
        // 인트로 최초 1회 노출 기록(기기 기준) — iOS UserDefaults "muyeon.quoteIntroSeen" 대응.
        private const val QUOTE_PREFS = "muyeon.quote"
        private const val KEY_INTRO_SEEN = "muyeon.quoteIntroSeen"
        // ★ 2026-12-19 비회원 기기 한 번 · 회원은 계정별(같은 실행 중 다시 안 뜨게 서버 기록과 함께).
        private const val KEY_INTRO_SEEN_GUEST = "quote_intro_seen_guest"
        private const val KEY_INTRO_SEEN_ACCT = "quote_intro_seen_acct."

        fun intent(
            context: Context,
            categoryId: String?,
            targetTeacherId: String?,
            /** 문진 프리필 — {"class":[...],"age":[...],"format":[...]} JSON. */
            prefillJson: String? = null,
            region: String? = null,
            regionCode: String? = null,
            resumeDraft: Boolean = false,
        ): Intent = Intent(context, QuoteWizardActivity::class.java)
            .putExtra(EXTRA_CATEGORY, categoryId ?: "")
            .putExtra(EXTRA_TARGET_TEACHER, targetTeacherId ?: "")
            .putExtra(EXTRA_PREFILL, prefillJson ?: "")
            .putExtra(EXTRA_REGION, region ?: "")
            .putExtra(EXTRA_REGION_CODE, regionCode ?: "")
            .putExtra(EXTRA_RESUME_DRAFT, resumeDraft)

        fun start(
            context: Context,
            categoryId: String?,
            targetTeacherId: String?,
            prefillJson: String? = null,
            region: String? = null,
            regionCode: String? = null,
            resumeDraft: Boolean = false,
        ) = context.launchScreen(intent(context, categoryId, targetTeacherId, prefillJson, region, regionCode, resumeDraft))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ★ 2026-11-16 지금 유형으로 막지 않는다 — 첫 단계 "수강생 / 학원" 질문이 요청 종류를 정한다.
        //  ★ 11-23 단, 학원 원장 회원의 '여러 강사에게'(강사 없음) 요청만은 막는다(아래 broadcastGate).
        val categoryId = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
        val targetTeacherId = intent.getStringExtra(EXTRA_TARGET_TEACHER).orEmpty()
        val seed = seedAnswersOf(
            intent.getStringExtra(EXTRA_PREFILL).orEmpty(),
            intent.getStringExtra(EXTRA_REGION).orEmpty(),
            intent.getStringExtra(EXTRA_REGION_CODE).orEmpty(),
        )

        val resumeDraft = intent.getBooleanExtra(EXTRA_RESUME_DRAFT, false)

        setEdgeContent {
            // ★ 2026-12-19 서버에 쓰던 레슨 요청이 있으면 — 알림 · 딥링크로 왔으면 바로 이어 쓰고, 그냥 열었으면 묻는다(기존 공용 팝업).
            //  비로그인은 확인하지 않는다(초안은 회원 것).
            val draftRepo = org.koin.compose.koinInject<com.muyeon.app.ui.quote.draft.QuoteDraftRepository>()
            val draftSaver = org.koin.compose.koinInject<com.muyeon.app.ui.quote.draft.QuoteDraftSaver>()
            val loggedIn = remember { !TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty() }
            var draftGate by remember {
                mutableStateOf(if (loggedIn) com.muyeon.app.ui.quote.draft.QuoteDraftGate.Checking else com.muyeon.app.ui.quote.draft.QuoteDraftGate.None)
            }
            LaunchedEffect(Unit) {
                if (draftGate != com.muyeon.app.ui.quote.draft.QuoteDraftGate.Checking) return@LaunchedEffect
                draftGate = com.muyeon.app.ui.quote.draft.QuoteDraftGate.decide(
                    draftRepo.get().getOrNull(), fromPush = resumeDraft,
                    categoryId = categoryId, targetTeacherId = targetTeacherId, prefilled = seed.isNotEmpty(),
                )
            }
            when (val g = draftGate) {
                com.muyeon.app.ui.quote.draft.QuoteDraftGate.Checking -> Unit
                is com.muyeon.app.ui.quote.draft.QuoteDraftGate.Ask -> com.muyeon.app.ui.quote.draft.QuoteDraftResumeDialog(
                    onResume = { draftGate = com.muyeon.app.ui.quote.draft.QuoteDraftGate.Resume(g.draft) },
                    onNew = { draftSaver.discard(); draftGate = com.muyeon.app.ui.quote.draft.QuoteDraftGate.None },
                )
                is com.muyeon.app.ui.quote.draft.QuoteDraftGate.Resume -> WizardEntry(
                    categoryId = g.draft.categoryId ?: categoryId,
                    targetTeacherId = if (g.draft.direct) g.draft.target.orEmpty() else "",
                    seed = emptyMap(),
                    draft = g.draft,
                )
                com.muyeon.app.ui.quote.draft.QuoteDraftGate.None -> WizardEntry(categoryId, targetTeacherId, seed, draft = null)
            }
        }
    }

    /** 문진 입구 — 학원 원장 여러 강사 막기 · 첫 안내 · 종류 고르기 · 문진. [draft] 가 있으면 첫 안내는 건너뛴다. */
    @Composable
    private fun WizardEntry(
        categoryId: String,
        targetTeacherId: String,
        seed: Map<String, QuoteAnswer>,
        draft: com.muyeon.app.ui.quote.draft.LessonQuoteDraft?,
    ) {
            // ★ 2026-11-23 강사 없이 열면 서버 broadcastAllowed 확인 — false(학원 원장 회원)면 위저드 대신 1:1 안내.
            //  비로그인·확인 실패(예전 서버)는 막지 않는다 — 서버가 제출 때 403 QUOTE_DIRECT_ONLY 로 막는다.
            var broadcastGate by remember { mutableStateOf(if (targetTeacherId.isEmpty()) "checking" else "ok") }
            LaunchedEffect(Unit) {
                if (broadcastGate != "checking") return@LaunchedEffect
                val token = TokenManager.getAccessToken(this@QuoteWizardActivity)
                val allowed = token.isNullOrEmpty() || QuoteApi(token).requestQuota().getOrNull()?.broadcastAllowed != false
                broadcastGate = if (allowed) "ok" else "blocked"
            }
            if (broadcastGate == "checking") return
            if (broadcastGate == "blocked") {
                DirectOnlyDialog(message = null, onTeachers = { openHomeTeachersAndFinish() }, onDismiss = { finish() })
                return
            }
            // 최초 1회 인트로("강사를 찾고 계신가요?") — 종류 선택으로 바로 떨어지는 갑작스러움 해소.
            //  강사 지정(1:1) 요청은 프로필 맥락이 있어 스킵(iOS presentQuoteWizard 규칙 동일).
            //  ★ 2026-12-19 확정: 로그인 = 서버 quoteIntroDue(기준일 뒤 가입 + 요청 0건 + 안 봄)를 따른다 · 닫는 모든 길(✕ · 시작 · 뒤로)에서 기록.
            //   비로그인 = 기기당 한 번(quote_intro_seen_guest). 예전 서버(칸 없음)는 예전 기기 기록.
            val prefs = remember { getSharedPreferences(QUOTE_PREFS, MODE_PRIVATE) }
            val token = remember { TokenManager.getAccessToken(this@QuoteWizardActivity) }
            val acct = remember(token) { TokenManager.accountKey(token) }
            var showIntro by remember { mutableStateOf(false) }
            var introChecked by remember { mutableStateOf(targetTeacherId.isNotEmpty() || draft != null) }
            LaunchedEffect(Unit) {
                if (introChecked) return@LaunchedEffect
                val loggedIn = !token.isNullOrEmpty()
                val answer = if (!loggedIn) QuoteIntroRule.Answer.FAILED
                    else QuoteIntroRule.parse(com.muyeon.app.ui.resume.ResumeApi(token).uiFlagsRaw())
                showIntro = QuoteIntroRule.shouldShow(
                    targeted = false, loggedIn = loggedIn, answer = answer,
                    accountSeenLocal = acct != null && prefs.getBoolean(KEY_INTRO_SEEN_ACCT + acct, false),
                    guestSeen = prefs.getBoolean(KEY_INTRO_SEEN_GUEST, false),
                    legacySeen = prefs.getBoolean(KEY_INTRO_SEEN, false),
                )
                introChecked = true
            }
            // 닫는 모든 길에서 기록 — 기다리지 않는다(실패해도 화면은 진행).
            val markIntroSeen: () -> Unit = {
                val e = prefs.edit().putBoolean(KEY_INTRO_SEEN, true)
                if (token.isNullOrEmpty()) e.putBoolean(KEY_INTRO_SEEN_GUEST, true)
                else {
                    acct?.let { e.putBoolean(KEY_INTRO_SEEN_ACCT + it, true) }
                    kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { com.muyeon.app.ui.resume.ResumeApi(token).markUiFlag(QuoteIntroRule.FLAG_KEY) }
                    }
                }
                e.apply()
            }
            if (!introChecked) return
            // 카테고리 미지정(웹 "새 견적 요청하기")이면 종류 선택부터 — iOS presentQuoteCategory 대응.
            var selected by remember { mutableStateOf(QuoteCategory.find(categoryId)) }
            val cat = selected

            when {
                showIntro -> {
                    androidx.activity.compose.BackHandler { markIntroSeen(); finish() }
                    QuoteIntroScreen(
                        onStart = { markIntroSeen(); showIntro = false },
                        onClose = { markIntroSeen(); finish() },
                    )
                }
                cat == null -> QuoteCategoryScreen(onSelect = { selected = it }, onClose = { finish() })
                else -> WizardFlow(cat, targetTeacherId, seed, draft)
            }
    }

    /** 종류가 정해진 뒤의 문진 → 로딩 → 완료 흐름. */
    @Composable
    private fun WizardFlow(
        category: QuoteCategory,
        targetTeacherId: String,
        seedAnswers: Map<String, QuoteAnswer>,
        draft: com.muyeon.app.ui.quote.draft.LessonQuoteDraft? = null,
    ) {
            // ★ 2026-11-10 '설문이 바뀌었어요'(QUESTION_SET_INVALID 등) 뒤 처음부터 다시 — 키가 바뀌면 설문을 새로 받는다.
            var restartKey by remember { mutableStateOf(0) }
            val repo = remember { QuestionnaireRepository(this@QuoteWizardActivity, TokenManager.getAccessToken(this@QuoteWizardActivity)) }
            val bitRepo = org.koin.compose.koinInject<com.muyeon.app.ui.bit.BitRefineRepository>()
            val vm = remember(category.id, restartKey) {
                // ★ 2026-12-19 초안은 처음 연 문진에만(설문이 바뀌어 처음부터 다시 하면 쓰지 않는다).
                QuoteWizardViewModel(
                    category, seedAnswers, isDirect = targetTeacherId.isNotEmpty(), repo = repo,
                    targetTeacherId = targetTeacherId.ifEmpty { null }, draft = draft.takeIf { restartKey == 0 && it?.categoryId.let { c -> c == null || c == category.id } },
                    hintRepo = bitRepo,
                )
            }
            var showExit by remember { mutableStateOf(false) }
            // ★ 2026-12-19 쓰던 내용 서버 저장 — 단계가 바뀔 때 0.8초 묶어서, 나갈 때 · 앱이 뒤로 갈 때는 바로(로그인 회원만).
            val draftSaver = org.koin.compose.koinInject<com.muyeon.app.ui.quote.draft.QuoteDraftSaver>()
            val canSaveDraft = !TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty()
            // ★ 2026-12-15 비트 — 추가 작성 칸 힌트 칩(풀은 답이 바뀔 때만 받고, 새로고침은 기기 안에서) · 비트 다듬기 화면.
            val hintPicker = remember { com.muyeon.app.ui.bit.BitHintPicker() }
            val hintState by vm.requestHints.state.collectAsState()
            val hintPool = hintState.pool
            var hintDeck by androidx.compose.runtime.saveable.rememberSaveable(category.id, restartKey, stateSaver = com.muyeon.app.ui.bit.BitHintDeck.SAVER) {
                mutableStateOf(draft?.takeIf { restartKey == 0 }?.let { com.muyeon.app.ui.bit.BitHintDeck.restored(it.hints) } ?: com.muyeon.app.ui.bit.BitHintDeck())
            }
            fun saveDraftNow() { if (canSaveDraft) vm.draftSnapshot(targetTeacherId, hintDeck)?.let(draftSaver::flush) }
            var bitLaunching by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            // ★ 2026-12-25 앞에서 고른 수업 · 나이 · 성별에 맞는 칩 — 답을 바꾸면 다시 받는다. 문의 질문은 칩이 오면 칩 화면으로 연다.
            LaunchedEffect(vm, vm.hintProfile) { vm.hintProfile?.let { vm.requestHints.load(it) } }
            LaunchedEffect(vm, vm.inquiryPending) { vm.openInquiry() }
            LaunchedEffect(vm) { vm.onBitHome(bitRepo.homeEnabledOrFalse()) }
            val bitLauncher = androidx.activity.compose.rememberLauncherForActivityResult(com.muyeon.app.ui.bit.BitRefineContract()) { outcome ->
                bitLaunching = false
                vm.applyBitOutcome(outcome)
                hintDeck = hintDeck.syncWithText(vm.detailText, hintPool)
            }
            val bitBinding = com.muyeon.app.ui.bit.BitWizardBinding(
                pool = hintPool,
                deck = hintDeck,
                loggedIn = !TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty(),
                launching = bitLaunching,
                onShowChips = { hintDeck = hintDeck.filled(hintPool, hintPicker).syncWithText(vm.detailText, hintPool) },
                onToggleHint = { h ->
                    val (deck, text) = hintDeck.toggle(h, vm.detailText)
                    hintDeck = deck
                    vm.setDetailText(text)
                },
                onRefreshHints = { hintDeck = hintDeck.refreshed(hintPool, hintPicker) },
                onTextEdited = { t -> hintDeck = hintDeck.syncWithText(t, hintPool) },
                onOpenBit = {
                    if (!bitLaunching && vm.detailText.isNotBlank()) {
                        bitLaunching = true
                        bitLauncher.launch(
                            com.muyeon.app.ui.bit.BitRefineArgs(
                                categoryId = category.id,
                                questionSetId = vm.questionSetId,
                                targetTeacherId = targetTeacherId.ifEmpty { null },
                                requesterType = vm.requesterType ?: REQUESTER_TYPE_GENERAL,
                                answersJson = QuoteCreateBody.answers(vm.submitAnswers(), excludeQuestionId = com.muyeon.app.ui.bit.BitDetailRules.DETAIL_QID).toString(),
                                text = vm.detailText,
                                resumeRefineId = com.muyeon.app.ui.bit.BitDetailRules.resumeId(vm.bitLink),
                            ),
                        )
                    }
                },
            )
            // 단계: wizard → loading(매칭 로딩) → done(완료 안내). iOS 흐름 동일.
            var phase by remember { mutableStateOf("wizard") }
            /** ★ 2026-12-25 방금 보낸 요청 — 완료 화면의 비트 상담 입구가 쓴다. */
            var sentQuoteId by remember { mutableStateOf(0) }
            LaunchedEffect(vm, vm.currentIndex, vm.loading) {
                if (canSaveDraft && phase == "wizard" && !vm.loading) vm.draftSnapshot(targetTeacherId, hintDeck)?.let(draftSaver::schedule)
            }
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            val phaseNow by rememberUpdatedState(phase)
            DisposableEffect(lifecycleOwner, vm) {
                val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
                    if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP && phaseNow == "wizard" && !vm.loading) saveDraftNow()
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }
            // 제출 결과(null=진행중)와 로딩 애니메이션 종료를 둘 다 기다린 뒤에만 완료/실패를 판정한다.
            //  (예전엔 애니메이션이 먼저 끝나면 결과 미도착(null)을 성공으로 처리해 403 도 완료 화면이 떴다.)
            var submitResult by remember { mutableStateOf<Result<CreatedQuote>?>(null) }
            // ★ 2026-11-10 공고 같이 올리기 제출 결과(완료 화면).
            var crossResults by remember { mutableStateOf<List<CrossPostResult>>(emptyList()) }
            // ★ 11-10 요청에 쓴 세트의 완료 문구(null → 기본 문구).
            var completion by remember { mutableStateOf<QuestionnaireCompletion?>(null) }
            var questionnaireChanged by remember { mutableStateOf<String?>(null) }
            var loadingDone by remember { mutableStateOf(false) }
            // ★ 2026-11-07 강사 구인 확인 — 처음엔 "ASK"(의심되면 서버가 409 RECRUIT_CHECK 로 묻는다), 답한 뒤엔 "NO"/"YES".
            //  질문·공고 안내 팝업 문구(서버 message)와 다시 보낼 답변을 들고 있는다(웹 QuoteCreate 와 같다).
            var recruitAnswer by remember { mutableStateOf<String?>(null) }
            var recruitAsk by remember { mutableStateOf<String?>(null) }
            var recruitRedirect by remember { mutableStateOf<String?>(null) }
            // ★ 2026-11-07 서버가 준 공고 작성 경로(SUB·JOB, ?prefill=<id> 포함) — 없으면 고정 경로로.
            var recruitPaths by remember { mutableStateOf<Map<String, String>?>(null) }
            var lastAnswers by remember { mutableStateOf<Map<String, QuoteAnswer>>(emptyMap()) }
            // ★ 2026-11-08 원장·공연팀 레슨 요청 월 횟수 — 다 썼으면 팝업(서버 문구·공고 경로), 남은 횟수는 [보내기] 위 한 줄.
            var lessonLimit by remember { mutableStateOf<ApiMessageException?>(null) }
            // ★ 2026-11-23 학원 원장 회원의 여러 강사 요청(403 QUOTE_DIRECT_ONLY) — 서버 문구.
            var directOnly by remember { mutableStateOf<String?>(null) }
            var quotaRemaining by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(Unit) {
                val token = TokenManager.getAccessToken(this@QuoteWizardActivity)
                if (!token.isNullOrEmpty()) {
                    // 실패하면 숨김(줄이 없어도 보내기는 된다 — 서버가 판정한다).
                    quotaRemaining = QuoteApi(token).requestQuota().getOrNull()?.takeIf { it.applies }?.remaining?.coerceAtLeast(0)
                }
            }

            // ★ 2026-11-17 비회원 — 문진은 끝까지 쓸 수 있고, [보내기] 때 로그인 화면으로 보낸다(예전엔 '로그인이 필요해요' 토스트만).
            //  로그인 화면은 결과 모드라 로그인하면 이 화면으로 돌아오고, 쓴 답을 그대로 다시 보낸다.
            var resumeAfterLogin by remember { mutableStateOf(false) }
            val loginForSubmit = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
            ) { res -> if (res.resultCode == RESULT_OK && !TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty()) resumeAfterLogin = true }

            fun startSubmit(answers: Map<String, QuoteAnswer>) {
                lastAnswers = answers
                if (TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty()) {
                    loginForSubmit.launch(com.muyeon.app.ui.auth.LoginActivity.resultIntent(this@QuoteWizardActivity))
                    return
                }
                submitResult = null
                loadingDone = false
                phase = "loading"
                // 같이 올리기 — 마지막 단계 체크박스에서 체크된 종류만(비회원은 안 보낸다). 세트를 못 받았으면(폴백) 유형·세트 번호를 보내지 않는다.
                val cross = if (TokenManager.getAccessToken(this@QuoteWizardActivity).isNullOrEmpty()) emptyList() else vm.checkedCrossPostKinds
                // ★ 2026-12-15 비트 — 추가 작성 칸 대상(GENERAL)일 때만 refineId·hintIds·shownHintIds.
                val bitTarget = com.muyeon.app.ui.bit.BitDetailRules.isTarget(com.muyeon.app.ui.bit.BitDetailRules.DETAIL_QID, vm.requesterType)
                val bitParams = if (bitTarget) vm.hintIds(hintDeck).let { BitSubmitParams(vm.bitLink?.refineId, it.picked, it.shown) } else BitSubmitParams()
                submit(answers, category.id, targetTeacherId, recruitAnswer ?: "ASK", vm.requesterType, vm.questionSetId, cross, bitParams) { r -> submitResult = r }
            }

            LaunchedEffect(resumeAfterLogin) {
                if (resumeAfterLogin) { resumeAfterLogin = false; if (lastAnswers.isNotEmpty()) startSubmit(lastAnswers) }
            }

            LaunchedEffect(phase, loadingDone, submitResult) {
                val r = submitResult ?: return@LaunchedEffect
                if (phase != "loading") return@LaunchedEffect
                // ★ 2026-11-07 강사 구인 확인 응답은 로딩 애니메이션을 기다리지 않고 바로 문진으로 돌아가 팝업을 띄운다.
                val apiErr = r.exceptionOrNull() as? ApiMessageException
                val code = apiErr?.code
                // ★ 2026-11-08 이미 대화 중인 강사 — 위저드를 닫고 그 채팅방으로(서버 문구는 토스트로 짧게).
                val chatRoomId = apiErr?.roomId
                if (code == QUOTE_CHAT_EXISTS_CODE && chatRoomId != null) {
                    Toast.makeText(this@QuoteWizardActivity, apiErr.message.ifEmpty { getString(com.muyeon.app.R.string.lrq_chat_exists_default) }, Toast.LENGTH_SHORT).show()
                    com.muyeon.app.ui.chat.ChatActivity.startRoom(this@QuoteWizardActivity, chatRoomId)
                    finish()
                    return@LaunchedEffect
                }
                // ★ 2026-11-08 이번 달 레슨 요청을 다 씀 — 로딩을 기다리지 않고 문진으로 돌아가 팝업.
                if (code == QUOTE_DIRECT_ONLY_CODE) {
                    directOnly = apiErr.message
                    phase = "wizard"
                    return@LaunchedEffect
                }
                if (code == LESSON_REQUEST_LIMIT_CODE) {
                    lessonLimit = apiErr
                    quotaRemaining = 0
                    phase = "wizard"
                    return@LaunchedEffect
                }
                // ★ 2026-11-10 설문이 바뀜(유형이 꺼짐·세트 버전 바뀜) — 안내 후 설문을 새로 받아 처음부터.
                if (code == "REQUESTER_TYPE_UNAVAILABLE" || code == "QUESTION_SET_INVALID") {
                    questionnaireChanged = apiErr.message
                    phase = "wizard"
                    return@LaunchedEffect
                }
                // ★ 2026-11-10 답이 세트와 안 맞음 — 서버 문구를 바로 보여 주고 문진으로.
                if (code == "QUOTE_ANSWERS_INVALID") {
                    Toast.makeText(this@QuoteWizardActivity, apiErr.message.ifEmpty { "답변을 다시 확인해 주세요." }, Toast.LENGTH_LONG).show()
                    phase = "wizard"
                    return@LaunchedEffect
                }
                if (code == "RECRUIT_CHECK" || code == "RECRUIT_REDIRECT") {
                    val m = r.exceptionOrNull()?.message
                    if (code == "RECRUIT_CHECK") recruitAsk = m?.ifEmpty { null } ?: RECRUIT_QUESTION
                    else {
                        recruitRedirect = m?.ifEmpty { null } ?: RECRUIT_REDIRECT_TEXT
                        recruitPaths = (r.exceptionOrNull() as? ApiMessageException)?.paths
                    }
                    phase = "wizard"
                    return@LaunchedEffect
                }
                if (!loadingDone) return@LaunchedEffect
                r.onSuccess { created ->
                    // ★ 2026-12-19 보냈으면 쓰던 내용을 지운다(서버도 스스로 지운다).
                    draftSaver.discard()
                    crossResults = created.crossPosts
                    sentQuoteId = created.id
                    completion = vm.questionSet?.completion
                    // 웹이 받은견적 목록으로 라우팅한다(iOS notifyWebQuoteSubmitted).
                    WebCallbacks.quoteSubmitted(this@QuoteWizardActivity)
                    phase = "done"
                }.onFailure { e ->
                    // 서버 거절 사유(무용수 SWITCH_REQUIRED·대상 불가 등)를 그대로 노출.
                    val msg = (e as? ApiMessageException)?.message ?: "요청에 실패했어요. 잠시 후 다시 시도해 주세요."
                    Toast.makeText(this@QuoteWizardActivity, msg, Toast.LENGTH_LONG).show()
                    phase = "wizard"
                }
            }

            // 이탈시트 추천 콘텐츠 — 시트가 뜨기 전에 미리 로드(iOS 프리페치와 동일: 통째로 한번에 노출).
            var exitLessons by remember { mutableStateOf<List<LessonContentItem>>(emptyList()) }
            val genre = category.title.replace(" 레슨", "")
            val regionCode = vm.answers.values.firstOrNull { !it.regionCode.isNullOrEmpty() }?.regionCode
            LaunchedEffect(genre, regionCode) {
                exitLessons = LessonContentRepo.loadForExit(
                    token = TokenManager.getAccessToken(this@QuoteWizardActivity),
                    genre = genre,
                    regionCode = regionCode,
                )
            }

            // ★ 2026-12-15 시스템 뒤로(예측 뒤로 포함) = X 단추와 같게 — 진행 중이면 이탈 시트, 첫 질문이면 닫기. 시트가 떠 있으면 계속 작성.
            androidx.activity.compose.BackHandler(enabled = phase == "wizard") {
                when {
                    showExit -> showExit = false
                    vm.currentIndex > 0 -> showExit = true
                    else -> { saveDraftNow(); finish() }
                }
            }

            when (phase) {
              "loading" -> {
                QuoteSubmitLoadingScreen(
                    categoryTitle = category.title,
                    isDirect = targetTeacherId.isNotEmpty(),
                    // 로딩(≈2.8s)과 제출을 병렬 진행 — 판정은 위 LaunchedEffect 가 결과 도착 후에 한다.
                    onDone = { loadingDone = true },
                )
              }
              "done" -> {
                // 완료 화면 위에서 알림 허용을 묻는다 — 답을 기다리는 지금이 허용 이유가 가장 분명한 때(iOS 와 같음, 2026-10-25).
                var askPush by remember { mutableStateOf(false) }
                val willAskPush = remember { com.muyeon.app.utils.PushPrimer.shouldAsk(this@QuoteWizardActivity) }
                // ★ 2026-12-25 비트 상담 — 알림 창을 물어보는 때면 그 답 뒤에 팝업(창 두 개가 겹치지 않게).
                var pushAnswered by remember { mutableStateOf(!willAskPush) }
                val consult = com.muyeon.app.ui.bitconsult.entry.rememberBitConsultEntry(
                    sentQuoteId, popup = true, popupHeld = !pushAnswered,
                    onOpenQuote = {
                        com.muyeon.app.ui.quote.QuoteHubActivity.start(this@QuoteWizardActivity, isPro = false, quoteId = sentQuoteId)
                        finish()
                    },
                )
                LaunchedEffect(Unit) {
                    if (willAskPush) {
                        com.muyeon.app.utils.PushPrimer.markAsked(this@QuoteWizardActivity)
                        kotlinx.coroutines.delay(600)
                        askPush = true
                    }
                }
                Box(Modifier.fillMaxSize()) {
                    QuoteSubmittedScreen(
                        onViewQuotes = { openWebAndFinish("/myQuotes") },
                        onGoHome = { openWebAndFinish("/home") },
                        onClose = { finish() },
                        crossPosts = crossResults,
                        completion = completion,
                        // 공고 상세(/jobs/:id)·학원 인증(/my/memberType?verify=ACADEMY → 학원 인증 화면)·공고 수정(/jobs/:id/edit)·
                        //  공고 쓰기(/jobs/create) — 모두 앱 화면 표(NativeRoutes)가 받는다.
                        onCrossPost = { cp -> cp.path?.let { openWebAndFinish(it) } },
                        bitSlot = { consult.Button(Modifier.padding(top = 20.dp)) },
                    )
                    if (askPush) {
                        com.muyeon.app.ui.onboarding.NotificationConsentSheet(onFinish = { g ->
                            askPush = false
                            pushAnswered = true
                            WebCallbacks.notificationConsent(this@QuoteWizardActivity, g)
                        })
                    }
                }
              }
              else -> {
            Box(Modifier.fillMaxSize()) {
                QuoteWizardScreen(
                    vm = vm,
                    token = TokenManager.getAccessToken(this@QuoteWizardActivity),
                    onClose = {
                        // 문진 진행 중이면 이탈 방지 시트, 첫 질문이면 바로 닫기(iOS 동일).
                        if (vm.currentIndex > 0) showExit = true else { saveDraftNow(); finish() }
                    },
                    onComplete = { answers -> startSubmit(answers) },
                    isDirect = targetTeacherId.isNotEmpty(),
                    submitNote = quotaRemaining?.let { androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.lrq_remaining, it) },
                    bit = bitBinding,
                )
                if (showExit) {
                    QuoteExitSheet(
                        lessons = exitLessons,
                        isDirect = targetTeacherId.isNotEmpty(),
                        onStop = { saveDraftNow(); finish() },
                        onContinue = { showExit = false },
                        // 둘러보기·콘텐츠 상세 네이티브(iOS presentLessonBrowse / presentLessonContentDetail).
                        onSeeAll = {
                            com.muyeon.app.ui.lesson.LessonBrowseActivity.startBrowse(this@QuoteWizardActivity)
                        },
                        onSelectLesson = { id ->
                            // 견적을 그만둘 때 띄운 추천 레슨 → 상세 아래 버튼은 [같은 조건으로 견적 요청하기].
                            com.muyeon.app.ui.lesson.LessonBrowseActivity.startDetail(
                                this@QuoteWizardActivity, id, com.muyeon.app.ui.lesson.LessonDetailSource.QUOTE_RECOMMEND,
                            )
                        },
                    )
                }
                questionnaireChanged?.let { msg ->
                    com.muyeon.app.ui.common.MuyeonDialog(
                        title = "설문이 바뀌었어요",
                        message = msg.ifEmpty { "새 질문으로 처음부터 다시 안내해 드릴게요." },
                        actions = listOf(
                            com.muyeon.app.ui.common.MuyeonDialogAction("다시 시작하기", com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY) {
                                questionnaireChanged = null
                                repo.clear()
                                recruitAnswer = null
                                restartKey += 1
                            },
                        ),
                        force = true,
                        onDismiss = { questionnaireChanged = null },
                    )
                }
                // ★ 2026-11-07 강사 구인 확인 — 의심되는 요청에만 서버가 묻는다. 답해야 보낸다(닫기 없음, 웹과 같음).
                //  같은 답변으로 다시 보낸다: NO 는 접수, YES 는 서버가 RECRUIT_REDIRECT(공고 안내)로 돌려준다.
                recruitAsk?.let { title ->
                    com.muyeon.app.ui.common.MuyeonDialog(
                        title = title,
                        message = "레슨 요청은 직접 배우고 싶은 분과 강사님을 이어 드리는 기능이에요. 학원 강사님은 공고로 더 빠르게 찾으실 수 있어요.",
                        actions = listOf(
                            com.muyeon.app.ui.common.MuyeonDialogAction("아니요, 배우려고요", com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY) {
                                recruitAnswer = "NO"; startSubmit(lastAnswers)
                            },
                            com.muyeon.app.ui.common.MuyeonDialogAction("네, 강사 구해요", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL) {
                                recruitAnswer = "YES"; startSubmit(lastAnswers)
                            },
                        ),
                        force = true,
                        onDismiss = { recruitAsk = null },
                    )
                }
                // ★ 2026-11-08 레슨 요청 월 횟수 소진 — 공고 경로(요청 내용 미리 채움)는 앱 화면으로(MainActivity.openPath → 앱 공고 등록).
                directOnly?.let { m ->
                    DirectOnlyDialog(message = m, onTeachers = { openHomeTeachersAndFinish() }, onDismiss = { directOnly = null })
                }
                lessonLimit?.let { e ->
                    LessonRequestLimitDialog(
                        message = e.message,
                        onJob = { openWebAndFinish(recruitPath(e.paths, "JOB", "/jobs/create")) },
                        onSub = { openWebAndFinish(recruitPath(e.paths, "SUB", "/subs/create")) },
                        onDismiss = { lessonLimit = null },
                        showPostings = !e.generalLessonLimit,
                    )
                }
                // ★ 2026-11-07 강사는 공고로 — 보내지 않고 위저드를 닫으며 웹 공고 작성 화면으로 보낸다
                //  (웹 /jobs/create·/subs/create 가 비회원·미인증 안내까지 맡는다 — 웹 goPosting 과 같은 경로).
                recruitRedirect?.let { body ->
                    com.muyeon.app.ui.common.MuyeonDialog(
                        title = "강사님은 공고로 찾아 주세요",
                        message = body,
                        actions = listOf(
                            com.muyeon.app.ui.common.MuyeonDialogAction("채용 공고 쓰기", com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY) {
                                openWebAndFinish(recruitPath(recruitPaths, "JOB", "/jobs/create"))
                            },
                            com.muyeon.app.ui.common.MuyeonDialogAction("대타 공고 쓰기", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL) {
                                openWebAndFinish(recruitPath(recruitPaths, "SUB", "/subs/create"))
                            },
                        ),
                        onDismiss = { recruitRedirect = null },
                    )
                }
            }
              }
            }
    }

    /**
     * ★ 2026-11-07 공고 작성 경로 — 서버 경로가 기대한 화면(fallback 으로 시작, 뒤는 ?쿼리만)이면 그대로, 아니면 고정 경로.
     *  NativeWebRoute.openWebAndFinish → MainActivity.openPath → NativeRoutes 가 앱 화면으로 연다:
     *  /jobs/create?prefill=<id> → 채용 공고 위저드(JobPostingActivity.startForm(prefillId) — GET /quotes/recruit-prefill/<id> 로 빈 칸만 채움),
     *  /subs/create?prefill=<id> → 대타 위저드(SubWizard). 따옴표·역슬래시·공백이 섞인 값은 받지 않는다.
     */
    private fun recruitPath(paths: Map<String, String>?, key: String, fallback: String): String {
        val p = paths?.get(key)?.trim().orEmpty()
        val ok = (p == fallback || p.startsWith("$fallback?")) && p.none { it == '\'' || it == '\\' || it.isWhitespace() }
        return if (ok) p else fallback
    }

    /** 완료 화면 CTA — 웹 화면으로 이동하고 위저드 종료. */
    private fun openWebAndFinish(path: String) = NativeWebRoute.openWebAndFinish(this, path)

    /** ★ 2026-11-23 홈 강사 목록(웹 /teachers 와 같은 목록 — AppBridgeInterface openHomeTeachers 와 같다)으로 가며 위저드를 닫는다. */
    private fun openHomeTeachersAndFinish() {
        com.muyeon.app.ui.home.HomeModeRequests.request(com.muyeon.app.ui.home.HomeMode.TEACHERS)
        com.muyeon.app.ui.main.MainActivity.openTab(this, com.muyeon.app.ui.main.MainTab.HOME)
        finish()
    }

    /** POST /api/quotes — iOS QuoteService.createQuote 와 동일 페이로드. */
    private fun submit(
        answers: Map<String, QuoteAnswer>,
        categoryId: String,
        targetTeacherId: String,
        recruitCheck: String,
        requesterType: String?,
        questionSetId: Int?,
        crossPost: List<String>,
        bit: BitSubmitParams,
        onDone: (Result<CreatedQuote>) -> Unit,
    ) {
        val token = TokenManager.getAccessToken(this)
        if (token.isNullOrEmpty()) { onDone(Result.failure(ApiMessageException("로그인이 필요해요."))); return }

        // ★ 2026-12-15 본문 만들기는 QuoteCreateBody(단위 시험) — 예전과 같은 키 + 비트 refineId·hintIds·shownHintIds.
        val body = QuoteCreateBody.build(
            answers = answers,
            categoryId = categoryId,
            targetTeacherId = targetTeacherId,
            recruitCheck = recruitCheck,
            requesterType = requesterType,
            questionSetId = questionSetId,
            crossPost = crossPost,
            refineId = bit.refineId,
            hintIds = bit.hintIds,
            shownHintIds = bit.shownHintIds,
        )

        // QuoteApi 경유 — X-Active-Type 헤더 부착 + 4xx message(ApiMessageException) 보존.
        lifecycleScope.launch { onDone(QuoteApi(token).createQuote(body)) }
    }
}

/** ★ 2026-12-15 POST /quotes 에 같이 싣는 비트 값. */
private data class BitSubmitParams(
    val refineId: Int? = null,
    val hintIds: List<String> = emptyList(),
    val shownHintIds: List<String> = emptyList(),
)

// ★ 2026-11-07 강사 구인 확인 — 서버 문구가 없을 때 쓰는 기본 문구(웹 QuoteCreate·서버 recruit-check 와 같게).
private const val RECRUIT_QUESTION = "혹시 학원에서 함께할 강사님을 찾고 계신가요?"
private const val RECRUIT_REDIRECT_TEXT = "채용이나 대타 공고를 올리면 조건에 맞는 강사님들께 바로 알려 드려요. 공고는 학원 또는 강사 인증 후에 올릴 수 있어요."

/**
 * 이탈 방지 바텀시트 — iOS `QuoteWizardExitSheet` 1:1(딜레이/애니메이션 없이 즉시 표시).
 *  딤 40% + 흰 시트(상단 라운드 24) / 제목 20sp bold / 부제 15sp regular 가운데 / 버튼 48 높이.
 */
@Composable
private fun QuoteExitSheet(
    lessons: List<LessonContentItem> = emptyList(),
    onStop: () -> Unit,
    onContinue: () -> Unit,
    onSeeAll: () -> Unit = {},
    onSelectLesson: (Int) -> Unit = {},
    isDirect: Boolean = false,   // 지정 견적(강사 한 명에게 바로) — 받는 견적 수 대신 전달 문구
) {
    val dimSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val sheetSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66000000))   // iOS: 검정 0.4 (color000000 opacity 0.4)
            // 딤 탭 → 계속 작성(iOS onTapGesture 동일). ripple 없음.
            .clickable(interactionSource = dimSource, indication = null) { onContinue() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(QuoteColors.white)
                .clickable(interactionSource = sheetSource, indication = null) { /* 시트 탭 소비 */ }
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Text(
                "거의 다 왔어요!",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                color = QuoteColors.c101116,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (isDirect) "지금 한 번만 작성하면\n선택한 선생님께 바로 견적 요청이 전달돼요."
                else "지금 한 번만 작성하면\n평균 4개 이상의 견적을 받을 수 있어요.",
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp,
                color = QuoteColors.c6D6E71, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuotePrimaryButton("그만하기", Modifier.weight(1f), filled = false, onClick = onStop)
                QuotePrimaryButton("계속 작성하기", Modifier.weight(1f), filled = true, onClick = onContinue)
            }
            if (lessons.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                androidx.compose.material3.Divider(color = QuoteColors.cEAEAEA)
                Spacer(Modifier.height(20.dp))
                ExitRecommendSection(lessons = lessons, onSeeAll = onSeeAll, onSelectLesson = onSelectLesson)
            }
        }
    }
}

/**
 * 서버 quote-prefill 응답 → 문진 시드 답변.
 *  키(class/age/format)와 옵션 id 체계가 문진과 같아 그대로 얹는다(iOS 와 동일한 전제).
 *  지역은 별도 문항이라 region/regionCode 를 그 문항에 넣는다.
 */
private fun seedAnswersOf(prefillJson: String, region: String, regionCode: String): Map<String, QuoteAnswer> {
    val out = mutableMapOf<String, QuoteAnswer>()
    if (prefillJson.isNotEmpty()) {
        runCatching {
            val o = org.json.JSONObject(prefillJson)
            o.keys().forEach { k ->
                val arr = o.optJSONArray(k) ?: return@forEach
                var ids = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotEmpty() }
                // age 는 단일 선택 문항인데 서버는 배열로 준다 — 첫 값만 얹는다(복수면 UI 가 깨진다).
                if (k == "age") ids = ids.take(1)
                if (ids.isNotEmpty()) out[k] = QuoteAnswer(questionId = k, selectedOptionIds = ids)
            }
        }
    }
    if (region.isNotEmpty()) {
        out["region"] = QuoteAnswer(questionId = "region", region = region, regionCode = regionCode.ifEmpty { null })
    }
    return out
}
