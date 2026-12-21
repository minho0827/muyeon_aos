package com.muyeon.app.ui.resume

import com.muyeon.app.ui.common.setEdgeContent

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.muyeon.app.result.OnResultKeys
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.ReturnResultKeys
import com.muyeon.app.result.launchScreen
import com.muyeon.app.ui.chat.ChatActivity
import com.muyeon.app.ui.quote.QuoteWizardActivity
import com.muyeon.app.ui.review.ReviewApi
import com.muyeon.app.ui.review.ReviewEditSheet
import com.muyeon.app.ui.review.ReviewQuickEditSheet
import com.muyeon.app.ui.review.ReviewListScreen
import com.muyeon.app.ui.review.ReviewWriteScreen
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.NativeWebRoute
import com.muyeon.app.webview.WebCallbacks
import kotlinx.coroutines.launch

/**
 * 이력서/공개프로필/리뷰 컨테이너 — 웹 브릿지 진입점.
 *  iOS `WebViewModel+ResumeScreens.swift` / `+ReviewWrite.swift` 의 present* 대응.
 *
 *  경로: list ↔ edit / visibility ↔ preview(공개프로필) / profile ↔ reviews ↔ write / applicant
 *
 *  결과: RESUME·PROFILE·REVIEWS(이력서·공개범위·후기 어느 것이든 바뀌었을 수 있다).
 */
class ResumeActivity : ResultActivity() {

    override val defaultResultKeys = setOf(ResultKeys.RESUME, ResultKeys.PROFILE, ResultKeys.REVIEWS)

    companion object {
        private const val EXTRA_ROUTE = "route"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_RESUME_ID = "resumeId"
        private const val EXTRA_USER_ID = "userId"
        private const val EXTRA_SRC = "src"
        private const val EXTRA_RECRUIT = "recruit"
        private const val EXTRA_JOB_ID = "postingId"
        private const val EXTRA_KIND = "applicationKind"
        private const val EXTRA_APPLICATION_ID = "applicationId"
        private const val EXTRA_TEACHER_NAME = "teacherName"
        private const val EXTRA_LESSON_TYPE = "lessonType"
        private const val EXTRA_RATING = "rating"
        private const val EXTRA_CONTENT = "content"
        private const val EXTRA_SEEK_PROFILE = "seekProfile"
        private const val EXTRA_FOR_QUOTE = "forQuote"

        /** ★ 2026-12-10 결과 플래그 — 저장하고 닫혔다(저장 없이 나오면 없다). [quoteProfileIntent] 로 연 길만. */
        const val RESULT_SAVED = "resume.saved"

        /** 이력서 목록(mode=teacher|dancer). */
        fun startList(context: Context, mode: String?) =
            context.go(intent(context, "list").putExtra(EXTRA_MODE, mode ?: ""))

        /** 이력서 편집 인텐트 — 네이티브 부모(공개 프로필 등)가 결과 런처로 띄울 때. */
        fun editIntent(context: Context, resumeId: Int?, mode: String?, seekProfile: Boolean = false): Intent =
            intent(context, "edit")
                .putExtra(EXTRA_RESUME_ID, resumeId ?: 0)
                .putExtra(EXTRA_MODE, mode ?: "")
                .putExtra(EXTRA_SEEK_PROFILE, seekProfile)

        /** 이력서 편집(resumeId 없으면 신규). seekProfile=구직 프로필 등록 모드. */
        fun startEdit(context: Context, resumeId: Int?, mode: String?, seekProfile: Boolean = false, aiDraftId: String? = null) =
            context.go(editIntent(context, resumeId, mode, seekProfile).putExtra(com.muyeon.app.ui.assistant.AssistantDraft.EXTRA, aiDraftId))

        /** ★ 2026-12-10 견적을 보내려면 필요한 프로필 작성 — 저장하고 닫히면 결과에 [RESULT_SAVED]. */
        fun quoteProfileIntent(context: Context, resumeId: Int?, role: String?): Intent =
            editIntent(context, resumeId, ResumeMode.forActiveType(role).raw, seekProfile = true).putExtra(EXTRA_FOR_QUOTE, true)

        fun startVisibility(context: Context, mode: String?) =
            context.go(intent(context, "visibility").putExtra(EXTRA_MODE, mode ?: ""))

        fun profileIntent(context: Context, userId: Int, src: String? = null, recruit: Boolean = false): Intent =
            intent(context, "profile").putExtra(EXTRA_USER_ID, userId).putExtra(EXTRA_SRC, src ?: "")
                .putExtra(EXTRA_RECRUIT, recruit)

        // recruit = 웹 mode "recruit"(학원·공연팀 시점) — 하단 CTA 가 무료 [채팅하기](iOS recruitMode).
        fun startProfile(context: Context, userId: Int, src: String? = null, recruit: Boolean = false) =
            context.go(profileIntent(context, userId, src, recruit))

        fun startReviewList(context: Context, teacherId: Int) =
            context.go(intent(context, "reviews").putExtra(EXTRA_USER_ID, teacherId))

        fun startReviewWrite(context: Context, teacherId: Int, teacherName: String?, lessonType: String?) =
            context.go(
                intent(context, "write")
                    .putExtra(EXTRA_USER_ID, teacherId)
                    .putExtra(EXTRA_TEACHER_NAME, teacherName ?: "")
                    .putExtra(EXTRA_LESSON_TYPE, lessonType ?: ""),
            )

        /** 내 후기 수정(작성 화면 수정 모드) — 결과 런처로 띄우면 저장 뒤 REVIEWS 키가 돌아온다. */
        fun myReviewEditIntent(context: Context, teacherId: Int, teacherName: String?): Intent =
            intent(context, "myReviewEdit")
                .putExtra(EXTRA_USER_ID, teacherId)
                .putExtra(EXTRA_TEACHER_NAME, teacherName ?: "")

        fun startMyReviewEdit(context: Context, teacherId: Int, teacherName: String?) =
            context.go(myReviewEditIntent(context, teacherId, teacherName))

        /** 지원자 이력서(원장). kind=JOB(구인) | SUB(대타) — postingId 가 각각 jobId/subId. */
        /**
         * 리뷰 수정 시트. 저장 API 는 웹이 __onReviewEdited 로 수행하므로 teacherId 가 필요 없다
         * (웹 openReviewEdit payload 에도 rating/content 만 온다).
         */
        fun startReviewEdit(context: Context, rating: Int, content: String) =
            context.go(
                intent(context, "reviewEdit")
                    .putExtra(EXTRA_RATING, rating)
                    .putExtra(EXTRA_CONTENT, content),
            )

        fun startApplicant(context: Context, postingId: Int, applicationId: Int, kind: String?) =
            context.go(
                intent(context, "applicant")
                    .putExtra(EXTRA_JOB_ID, postingId)
                    .putExtra(EXTRA_APPLICATION_ID, applicationId)
                    .putExtra(EXTRA_KIND, kind ?: "JOB"),
            )

        private fun intent(context: Context, route: String) =
            Intent(context, ResumeActivity::class.java).putExtra(EXTRA_ROUTE, route)

        private fun Context.go(i: Intent) = launchScreen(i)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val route = intent.getStringExtra(EXTRA_ROUTE) ?: "list"
        val mode = ResumeMode.from(intent.getStringExtra(EXTRA_MODE)?.ifEmpty { null })
        val resumeIdExtra = intent.getIntExtra(EXTRA_RESUME_ID, 0)
        val startUserId = intent.getIntExtra(EXTRA_USER_ID, 0)
        // ★ 2026-12-19 프로필 넘기기 — 목록이 맡긴 순서(없으면 한 명만).
        val pagerPages = if (route == "profile") ProfilePagerList.take(startUserId) else null
        val src = intent.getStringExtra(EXTRA_SRC)?.ifEmpty { null }
        val recruit = intent.getBooleanExtra(EXTRA_RECRUIT, false)
        val postingId = intent.getIntExtra(EXTRA_JOB_ID, 0)
        val applicationKind = ApplicantPostingKind.from(intent.getStringExtra(EXTRA_KIND))
        val applicationId = intent.getIntExtra(EXTRA_APPLICATION_ID, 0)
        val teacherName = intent.getStringExtra(EXTRA_TEACHER_NAME).orEmpty()
        val lessonType = intent.getStringExtra(EXTRA_LESSON_TYPE)?.ifEmpty { null }
        val seekProfileExtra = intent.getBooleanExtra(EXTRA_SEEK_PROFILE, false)
        val forQuote = intent.getBooleanExtra(EXTRA_FOR_QUOTE, false)
        val editRating = intent.getIntExtra(EXTRA_RATING, 0)
        val editContent = intent.getStringExtra(EXTRA_CONTENT).orEmpty()

        setEdgeContent {
            val nav = rememberNavController()
            com.muyeon.app.analytics.TrackNavigation("Resume", nav)
            val token = remember { TokenManager.getAccessToken(this) }
            val api = remember { ResumeApi(token) }
            val reviewApi = remember { ReviewApi(token) }
            val prefs = remember { getSharedPreferences("muyeon.resume", MODE_PRIVATE) }

            fun back() { if (!nav.popBackStack()) finish() }
            // 지금 보는 강사 — 넘기면 바뀐다(후기 · 레슨 문의가 이 강사를 따른다).
            var userId by remember { androidx.compose.runtime.mutableIntStateOf(startUserId) }

            NavHost(nav, startDestination = route, popEnterTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popEnter, popExitTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popExit) {
                composable("list") {
                    ResumeListScreen(
                        api = api, mode = mode, onClose = { finish() },
                        onEdit = { id -> nav.navigate("edit/${id ?: 0}") },
                        onVisibility = { nav.navigate("visibility") },
                        // 기본 이력서(없으면 첫 이력서, 그것도 없으면 신규)를 구직 프로필로 등록
                        onSeekProfile = { id -> nav.navigate("seek/${id ?: 0}") },
                    )
                }
                composable("edit") { e ->
                    // 공개 범위에서 돌아오면(RESUME) 폼은 그대로 두고 설정 값만 다시 읽는다.
                    var settingsReload by rememberSaveable { mutableIntStateOf(0) }
                    e.OnResultKeys { keys -> if (ResultKeys.RESUME in keys) settingsReload++ }
                    ResumeEditScreen(
                        api = api, resumeId = resumeIdExtra.takeIf { it > 0 }, mode = mode,
                        onClose = { back() },
                        onSaved = { if (forQuote) putResultFlag(RESULT_SAVED); back() },
                        isSeekProfile = seekProfileExtra,
                        forQuote = forQuote,
                        onVisibility = { nav.navigate("visibility") },
                        settingsReload = settingsReload,
                        aiDraftId = intent.getStringExtra(com.muyeon.app.ui.assistant.AssistantDraft.EXTRA),
                    )
                }
                composable("edit/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull()?.takeIf { it > 0 }
                    ResumeEditScreen(api = api, resumeId = id, mode = mode, onClose = { back() }, onSaved = { back() })
                }
                composable("seek/{id}") { e ->
                    val id = e.arguments?.getString("id")?.toIntOrNull()?.takeIf { it > 0 }
                    var settingsReload by rememberSaveable { mutableIntStateOf(0) }
                    e.OnResultKeys { keys -> if (ResultKeys.RESUME in keys) settingsReload++ }
                    ResumeEditScreen(
                        api = api, resumeId = id, mode = mode,
                        onClose = { back() }, onSaved = { back() },
                        isSeekProfile = true,
                        onVisibility = { nav.navigate("visibility") },
                        settingsReload = settingsReload,
                    )
                }
                composable("visibility") { e ->
                    nav.ReturnResultKeys(e, ResultKeys.RESUME)
                    FieldVisibilityScreen(
                        api = api, mode = mode, prefs = prefs,
                        onClose = { back() },
                        // 본인 프로필을 일반회원 시점으로(preview=1)
                        onPreview = { nav.navigate("preview") },
                    )
                }
                composable("preview") {
                    PublicProfileScreen(
                        api = api, reviewApi = reviewApi, userId = 0, preview = true,
                        onClose = { back() }, onOpenChat = {}, onRequestQuote = {}, onOpenReviews = {},
                    )
                }
                composable("profile") {
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    var chatLimit by remember { androidx.compose.runtime.mutableStateOf<RecruitChatLimitException?>(null) }
                    // ★ 2026-11-16 채용 채팅은 필요 유형표(RECRUIT_CHAT = 원장·공연기획·강사) + 공통 관문.
                    val gate = com.muyeon.app.ui.common.rememberTypeGate()
                    // ★ 2026-11-19 원장·공연팀 유형이면 넘겨받지 않아도 채용 모드(웹과 같은 규칙, RecruitMode).
                    val recruitNow = RecruitMode.of(recruit, com.muyeon.app.ui.common.rememberActiveType())
                    val page: @Composable (Int) -> Unit = { pageUid ->
                    PublicProfileScreen(
                        api = api, reviewApi = reviewApi, userId = pageUid, src = src,
                        recruitMode = recruitNow,
                        // 채팅방에서 연 프로필은 열람 전용 — 하단 CTA 숨김(iOS src:"chat", hideCta:true)
                        hideCta = src == "chat",
                        onClose = { back() },
                        onOpenChat = { arg ->
                            if (recruitNow) {
                                // 학원·공연팀 무료 [채팅하기] — arg 는 강사 userId. 다이렉트 방을 만들고 연다(iOS presentPublicProfile).
                                gate.require(com.muyeon.domain.model.member.TypeFeature.RECRUIT_CHAT) {
                                    scope.launch {
                                        api.directRoom(arg)
                                            .onSuccess { rid -> if (rid > 0) ChatActivity.startRoom(this@ResumeActivity, rid) }
                                            .onFailure {
                                                when (it) {
                                                    is RecruitChatLimitException -> chatLimit = it
                                                    // ★ 2026-11-26 원장 '레슨요청 먼저' → 이 강사 지정 레슨요청으로.
                                                    is LessonRequestRequiredException ->
                                                        com.muyeon.app.ui.quote.LessonInquiry.start(this@ResumeActivity, arg, "")
                                                }
                                            }
                                    }
                                }
                            } else {
                                ChatActivity.startRoom(this@ResumeActivity, arg)
                            }
                        },
                        // 지정 견적요청 — 이 강사에게만(iOS presentQuoteWizardDirect targetTeacherId)
                        // ★ 2026-11-08 이 강사와 이미 대화 중이면 위저드 대신 그 채팅방(서버도 409 QUOTE_CHAT_EXISTS 로 막지만 위저드가 떴다 닫히지 않게 미리).
                        //  확인에 실패하면 그대로 위저드 — 서버가 판정한다.
                        //  ★ 2026-11-16 흐름은 공용 함수(LessonInquiry) — 무용수 상세도 같이 쓴다.
                        onRequestQuote = { category ->
                            scope.launch { com.muyeon.app.ui.quote.LessonInquiry.start(this@ResumeActivity, pageUid, category) }
                        },
                        onOpenReviews = { nav.navigate("reviews") },
                        onEditMyReview = { nav.navigate("myReviewEdit") },
                        onDeletedMyReview = { addResultKeys(ResultKeys.REVIEWS) },
                        // 이미 요청·응답 존재 → 받은 견적 상세(iOS presentReceivedQuotes)
                        onOpenReceivedQuotes = { qid -> com.muyeon.app.ui.quote.LessonInquiry.openReceived(this@ResumeActivity, qid) },
                    )
                    }
                    if (pagerPages == null) page(startUserId)
                    else ProfilePager(pagerPages, startUserId, onCurrent = { userId = it; ProfilePagerList.lastViewed = it }, page = page)
                    com.muyeon.app.ui.common.TypeGateHost(gate)
                    chatLimit?.let { e ->
                        RecruitChatLimitDialog(
                            e,
                            onDismiss = { chatLimit = null },
                        )
                    }
                }
                composable("reviews") {
                    ReviewListScreen(
                        api = reviewApi, teacherId = userId,
                        onClose = { back() }, onWrite = { nav.navigate("write") },
                        onEditMine = { nav.navigate("myReviewEdit") },
                        onDeletedMine = { addResultKeys(ResultKeys.REVIEWS) },
                    )
                }
                composable("write") {
                    ReviewWriteScreen(
                        api = reviewApi, resumeApi = api, teacherId = userId,
                        teacherName = teacherName, teacherImage = null,
                        lessonDateLine = null, prefillLessonType = lessonType,
                        onClose = { back() },
                        // 웹 강사 리뷰 목록 재조회(iOS presentReviewWrite onSaved 와 동일) — 결과 키 REVIEWS.
                        onDone = { addResultKeys(ResultKeys.REVIEWS); back() },
                    )
                }
                composable("myReviewEdit") {
                    // 내 후기 수정 — 작성 화면을 수정 모드로. 저장·삭제 뒤 후기가 보이는 화면들이 다시 읽는다(REVIEWS).
                    ReviewEditSheet(
                        api = reviewApi, resumeApi = api, teacherId = userId, teacherName = teacherName,
                        onClose = { back() },
                        onDone = { addResultKeys(ResultKeys.REVIEWS); back() },
                    )
                }
                composable("reviewEdit") {
                    // 리뷰 수정은 네이티브가 UI 만 담당하고 저장은 웹이 __onReviewEdited 로 수행한다.
                    ReviewQuickEditSheet(
                        initialRating = editRating, initialContent = editContent,
                        onSave = { r, c ->
                            WebCallbacks.reviewEdited(this@ResumeActivity, r, c)
                            finish()
                        },
                        onClose = { back() },
                    )
                }
                composable("applicant") {
                    ApplicantResumeScreen(
                        api = api, reviewApi = reviewApi,
                        postingId = postingId, applicationId = applicationId, kind = applicationKind,
                        onClose = { back() },
                        onOpenChat = { roomId, name -> ChatActivity.startRoom(this@ResumeActivity, roomId, name) },
                        // 학원 인증(MainActivity.openPath → /my/memberType?verify=ACADEMY) — 이 창은 닫히고 받은 지원 목록이 복귀 때 다시 읽는다.
                        onVerify = { path -> com.muyeon.app.ui.main.MainActivity.openPath(this@ResumeActivity, path) },
                        // ★ 2026-12-21 대타 평가 — 앱 평가 화면(셸 위 화면).
                        onRate = { com.muyeon.app.ui.main.MainActivity.openPath(this@ResumeActivity, "/sub-rating/$applicationId") },
                    )
                }
            }
        }
    }

    /** 네이티브 미이식 화면으로 나갈 때(멤버십 등) — 웹 경로 폴백. */
    @Suppress("unused")
    private fun openWebAndFinish(path: String) = NativeWebRoute.openWebAndFinish(this, path)
}
