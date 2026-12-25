package com.muyeon.app.navigation

import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.muyeon.app.ui.main.MainScreen
import com.muyeon.app.ui.performance.PerformanceDetailScreen
import com.muyeon.app.ui.community.CommunityPostScreen
import com.muyeon.app.result.findActivity
import com.muyeon.app.ui.main.MainViewModel
import com.muyeon.app.ui.castingstage.StageRoutes
import com.muyeon.app.ui.castingstage.castingStageGraph
import com.muyeon.app.ui.postingdetail.DetailKind

/**
 * 앱 셸 바깥 NavHost — 탭 셸([Screen.Main]) + 탭 위 상세(탭바 없음). PaceERA AppNavHost 와 같은 자리.
 *   상세 화면은 각 탭 이식 때 여기 한 줄씩 붙는다(커뮤니티 글 상세 · 공연 상세).
 */
@Composable
fun AppNavHost(
    mainViewModel: MainViewModel,
    onMyLongPress: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onOpenPath: (String) -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // ★ 2026-12-14 알림에서 연 상세 — 그 아래 화면(id)으로 돌아오면 알림을 보던 자리 그대로 다시 연다.
    val notiReturn = androidx.compose.runtime.remember { arrayOfNulls<String>(1) }
    // 푸시·링크·웹 창에서 온 상세 열기 — 같은 화면(같은 인자)이 이미 맨 위면 다시 쌓지 않는다.
    androidx.compose.runtime.LaunchedEffect(navController) {
        mainViewModel.routes.collect { req ->
            val route = req.route
            val below = navController.currentBackStackEntry?.id
            val top = navController.currentBackStackEntry
            val topRoute = top?.destination?.route?.let { pattern ->
                top.arguments?.keySet()?.fold(pattern) { acc, k -> acc.replace("{$k}", top.arguments?.get(k)?.toString().orEmpty()) } ?: pattern
            }
            if (topRoute != route) navController.navigateRoute(route) // ★ 12-05 상대 스타일 페이지는 같은 사람이 쌓여 있으면 그 자리로
            notiReturn[0] = if (req.returnToNotifications && topRoute != route) below else null
        }
    }
    // ★ 12-09 주소로 탭을 열 때(이벤트 [스타일 올리기] 등) 탭 위 화면을 닫는다 — 공지 상세가 남아 스타일 탭·올리기 시트를 가리던 문제.
    androidx.compose.runtime.LaunchedEffect(navController) {
        mainViewModel.toTabs.collect { notiReturn[0] = null; navController.popBackStack(Screen.Main.route, inclusive = false) }
    }
    // 플로팅(채팅 버튼) 표시는 웹 주소 기준 — 탭 위 상세에 들어가면 상세 주소를 알려 숨기고, 탭으로 돌아오면 탭 주소.
    androidx.compose.runtime.LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            if (notiReturn[0] != null && entry.id == notiReturn[0]) {
                notiReturn[0] = null
                com.muyeon.app.ui.notification.NotificationActivity.reopen(context)
            }
            val route = entry.destination.route
            val fs = com.muyeon.app.ui.floating.FloatingState
            fs.shellDetailRoute = if (route == Screen.Main.route) null else "/" + (route ?: "detail")
            fs.syncShellRoute(com.muyeon.app.ui.main.MainTab.fromKey(mainViewModel.state.value.selectedKey)?.webPath)
        }
    }
    // 화면 전환 — PaceERA AppNavHost 와 같다(들어갈 때·나올 때 모두 페이드 + 가로 밀기 300ms).
    val t = com.muyeon.app.ui.common.nav.MuyeonNav
    NavHost(
        navController, startDestination = Screen.Main.route,
        enterTransition = t.enter, exitTransition = t.exit, popEnterTransition = t.shellPopEnter, popExitTransition = t.shellPopExit,
    ) {
        // 캐스팅·무대 상세·목록·등록(첫 화면은 탭 — 탭에 없는 유형이 링크로 열면 첫 화면도 여기).
        castingStageGraph(navController, StageRoutes.SHELL, includeHome = true, onExit = {},
            onCreated = { AppResults.publish(setOf(com.muyeon.app.result.ResultKeys.JOB_POSTINGS)) })
        composable(Screen.Main.route) {
            MainScreen(
                viewModel = mainViewModel,
                onOpenDetail = { route -> navController.navigateRoute(route) },
                onMyLongPress = onMyLongPress,
                onOpenWeb = onOpenWeb,
                onOpenPath = onOpenPath,
                onNativeAction = { action, data ->
                    context.findActivity()?.let { a ->
                        com.muyeon.app.webview.NativeActionRouter.open(a, action, org.json.JSONObject(data as Map<*, *>))
                    }
                },
            )
        }
        // 공고 상세 — 채용 · 대타. 비슷한 공고는 위에 쌓인다(뒤로 가면 앞 공고의 보던 자리).
        composable(Screen.JobDetail.route, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
            PostingDetailRoute(
                DetailKind.JOB, e.arguments?.getString("id")?.toIntOrNull() ?: 0,
                onBack = navController.backFrom(e),
                onOpenPosting = { navController.navigateOnce(Screen.JobDetail.build(it.toLong())) },
                onOpenPath = onOpenPath,
                // 작성자 [수정] — 내 공고 관리와 같은 채용 위저드.
                onEdit = { com.muyeon.app.ui.jobposting.JobPostingActivity.startForm(context, it) },
            )
        }
        composable(Screen.SubDetail.route, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
            PostingDetailRoute(
                DetailKind.SUB, e.arguments?.getString("id")?.toIntOrNull() ?: 0,
                onBack = navController.backFrom(e),
                onOpenPosting = { navController.navigateOnce(Screen.SubDetail.build(it.toLong())) },
                onOpenPath = onOpenPath,
                onEdit = { navController.navigate(Screen.SubEdit.build(it.toLong())) },
            )
        }
        // 대타공고 설문 등록 — 올리면 닫고 대타공고 목록을 다시 받는다.
        composable(Screen.SubWizard.route, arguments = listOf(navArgument(Screen.SubWizard.ARG_PREFILL) { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
            com.muyeon.app.ui.subwizard.SubWizardScreen(
                prefillId = e.arguments?.getString(Screen.SubWizard.ARG_PREFILL),
                onClose = { navController.popBackStack() },
                onCreated = {
                    AppResults.publish(setOf(com.muyeon.app.result.ResultKeys.JOB_POSTINGS))
                    navController.popBackStack()
                },
            )
        }
        // 커뮤니티 목록 — MY 섹션·웹 /community 에서 연다(탭이 아니다).
        composable(Screen.CommunityList.route) {
            val loggedIn = mainViewModel.state.collectAsState().value.isLoggedIn
            val write = { onOpenWeb(if (loggedIn) WebPaths.COMMUNITY_WRITE else WebPaths.login(WebPaths.COMMUNITY_WRITE)) }
            com.muyeon.app.ui.community.CommunityListScreen(
                onOpenPost = { id -> navController.navigate(Screen.CommunityPost.build(id)) },
                onWrite = write,
                header = {
                    com.muyeon.app.ui.components.MainTopBar(
                        title = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.tab_community),
                        onBack = { navController.popBackStack() },
                    ) {
                        com.muyeon.app.ui.components.TopBarIconButton(
                            com.muyeon.app.R.drawable.ic_web_edit, androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.community_write), onClick = write,
                        )
                    }
                },
            )
        }
        composable(
            Screen.CommunityPost.route,
            arguments = listOf(navArgument(Screen.CommunityPost.ARG_ID) { type = NavType.StringType }),
        ) {
            CommunityPostScreen(
                onBack = { navController.popBackStack() },
                onLogin = { id -> onOpenWeb(WebPaths.login("/community/post/$id")) },
                onEditPost = { id -> onOpenWeb("/community/post/$id/edit") },
                onOpenTeacher = { userId ->
                    context.findActivity()?.let { a ->
                        com.muyeon.app.webview.NativeActionRouter.open(a, "openPublicProfile", org.json.JSONObject().put("userId", userId.toString()))
                    }
                },
            )
        }
        // ★ 2026-11-08 고객센터 — 공지사항·FAQ(웹 /notice · /faq).
        composable(Screen.Notices.route) {
            com.muyeon.app.ui.support.NoticeListScreen(
                onBack = { navController.popBackStack() },
                onOpen = { id -> navController.navigate(Screen.NoticeDetail.build(id)) },
            )
        }
        composable(Screen.NoticeDetail.route, arguments = listOf(navArgument(Screen.NoticeDetail.ARG_ID) { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString(Screen.NoticeDetail.ARG_ID)?.toLongOrNull() ?: 0L
            com.muyeon.app.ui.support.NoticeDetailScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(id) }),
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
            )
        }
        composable(Screen.Faq.route) {
            com.muyeon.app.ui.support.FaqScreen(onBack = { navController.popBackStack() }, onInquiry = { navController.navigate(Screen.SupportCompose.build(Screen.SupportCompose.INQUIRY)) })
        }
        // ★ 2026-11-08 1:1 문의·의견(웹 /support/inquiries · /support/inquiry · /support/feedback).
        composable(Screen.SupportInquiries.route) {
            com.muyeon.app.ui.support.InquiryListScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(),
                onBack = { navController.popBackStack() },
                onOpen = { id -> navController.navigate(Screen.SupportInquiryDetail.build(id)) },
                onWrite = { navController.navigate(Screen.SupportCompose.build(Screen.SupportCompose.INQUIRY)) },
            )
        }
        composable(Screen.SupportInquiryDetail.route, arguments = listOf(navArgument(Screen.SupportInquiryDetail.ARG_ID) { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString(Screen.SupportInquiryDetail.ARG_ID)?.toLongOrNull() ?: 0L
            com.muyeon.app.ui.support.InquiryDetailScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(id) }),
                onBack = { navController.popBackStack() },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(Screen.SupportCompose.route, arguments = listOf(navArgument(Screen.SupportCompose.ARG_TYPE) { type = NavType.StringType })) { e ->
            val type = if (e.arguments?.getString(Screen.SupportCompose.ARG_TYPE) == Screen.SupportCompose.FEEDBACK)
                com.muyeon.domain.model.support.SupportComposeType.FEEDBACK else com.muyeon.domain.model.support.SupportComposeType.INQUIRY
            com.muyeon.app.ui.support.SupportComposeScreen(
                type = type,
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(type) }),
                onBack = { navController.popBackStack() },
                // 문의 접수 뒤 [문의내역 확인] — 아래가 문의내역이면 거기로 돌아가고(다시 읽는다), 아니면 이 화면 자리에 문의내역.
                onDoneInquiry = {
                    if (navController.previousBackStackEntry?.destination?.route == Screen.SupportInquiries.route) navController.popBackStack()
                    else navController.navigate(Screen.SupportInquiries.route) { popUpTo(Screen.SupportCompose.route) { inclusive = true } }
                },
            )
        }
        // ★ 2026-11-08 찜/관심(웹 /likes) — 누르면 그 상세(앱 화면이면 이 위에 쌓여 뒤로 가면 찜으로 돌아온다).
        composable(Screen.Likes.route) {
            com.muyeon.app.ui.likes.LikesScreen(
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                onOpenUrl = { navController.navigateOnce(Screen.InAppBrowser.build(it)) },
                onBrowse = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    onOpenPath("/home")
                },
            )
        }
        // ★ 2026-11-08 내가 예약한 내역(웹 /myReservations) — 예약 상세·후기는 기존 앱 화면, 돌려준 결과로 다시 읽는다.
        composable(Screen.MyReservations.route) {
            val native: (String, org.json.JSONObject) -> Unit = { action, data ->
                context.findActivity()?.let { a -> com.muyeon.app.webview.NativeActionRouter.open(a, action, data) }
            }
            com.muyeon.app.ui.reservation.MyReservationsScreen(
                onBack = { navController.popBackStack() },
                onOpenReservation = { id -> native("openLessonReservationDetail", org.json.JSONObject().put("reservationId", id.toString())) },
                onReview = { r ->
                    val tid = r.teacherId?.toString() ?: return@MyReservationsScreen
                    // 후기를 썼으면 내 후기(전체 후기 화면), 아니면 후기 쓰기(웹과 같다).
                    if (r.reviewed) native("openReviewList", org.json.JSONObject().put("teacherId", tid))
                    else native("openReviewWrite", org.json.JSONObject().put("teacherId", tid).put("teacherName", r.teacherName))
                },
                onBrowseLessons = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    com.muyeon.app.ui.home.HomeModeRequests.request(com.muyeon.app.ui.home.HomeMode.LESSONS)
                    onOpenPath("/home")
                },
            )
        }
        // ★ 2026-11-08 지원 내역 — 내가 지원한 공고(웹 /myApplications) · 받은 지원(웹 /receivedApplications).
        composable(Screen.MyApplications.route) {
            com.muyeon.app.ui.application.MyApplicationsScreen(
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                onBrowseJobs = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    onOpenPath("/jobs")
                },
            )
        }
        composable(
            Screen.ReceivedApplications.route,
            arguments = listOf(
                navArgument(Screen.ReceivedApplications.ARG_KIND) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.ReceivedApplications.ARG_POSTING) { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { e ->
            val kind = e.arguments?.getString(Screen.ReceivedApplications.ARG_KIND)?.takeIf { it.isNotBlank() }
            val postingId = e.arguments?.getString(Screen.ReceivedApplications.ARG_POSTING)?.toLongOrNull()
            com.muyeon.app.ui.application.ReceivedApplicationsScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(kind, postingId) }),
                onBack = { navController.popBackStack() },
                onOpenResume = { a ->
                    val pid = a.postingId ?: return@ReceivedApplicationsScreen
                    // 채용·대타·캐스팅 모두 앱 지원자 이력서(캐스팅은 열람·채팅만).
                    context.findActivity()?.let { act ->
                        com.muyeon.app.webview.NativeActionRouter.open(
                            act, "openApplicantResume",
                            org.json.JSONObject().put("applicationKind", a.kind)
                                .put(when (a.kind) { "SUB" -> "subId"; "CASTING" -> "callId"; else -> "jobId" }, pid.toString())
                                .put("applicationId", a.id.toString()),
                        )
                    }
                },
                onManagePostings = { onOpenWeb("/myPostings") },
                // ★ 2026-11-10 잠긴 지원자 — 학원 인증(견적 완료·요청 응답과 같은 길: MainActivity.openPath → /my/memberType?verify=ACADEMY).
                //  돌아오면 이 화면이 다시 읽는다(복귀 시 refresh · PROFILE 결과 키).
                onVerify = { path -> context.findActivity()?.let { act -> com.muyeon.app.ui.main.MainActivity.openPath(act, path) } },
                onOpenChat = { rid -> com.muyeon.app.ui.chat.ChatActivity.startRoom(context, rid) },
            )
        }
        // ★ 2026-11-08 설정(웹 /setting) — 로그아웃은 MY 와 같은 길(LogoutUseCase → 셸 onLoggedOut), 차단한 사용자는 앱 화면.
        composable(Screen.Settings.route) {
            com.muyeon.app.ui.settings.SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                onNotificationSettings = {
                    context.findActivity()?.let { a -> com.muyeon.app.webview.NativeActionRouter.open(a, "openNotificationSettings", org.json.JSONObject()) }
                },
                onBlockedUsers = { navController.navigate(Screen.BlockedUsers.route) },
                onLoggedOut = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    mainViewModel.onLoggedOut()
                },
            )
        }
        composable(Screen.BlockedUsers.route) {
            com.muyeon.app.ui.settings.BlockedUsersScreen(onBack = { navController.popBackStack() })
        }
        // ★ 2026-11-08 무용수 프로필 열람(웹 /dancers · /dancers/:id).
        composable(Screen.Dancers.route) {
            com.muyeon.app.ui.dancer.DancerListScreen(
                onBack = { navController.popBackStack() },
                onOpen = { id -> navController.navigate(Screen.DancerDetail.build(id)) },
                onLogin = { onOpenWeb(WebPaths.login("/dancers")) },
            )
        }
        composable(Screen.DancerDetail.route, arguments = listOf(navArgument(Screen.DancerDetail.ARG_ID) { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString(Screen.DancerDetail.ARG_ID)?.toLongOrNull() ?: 0L
            val native: (String, org.json.JSONObject) -> Unit = { action, data ->
                context.findActivity()?.let { a -> com.muyeon.app.webview.NativeActionRouter.open(a, action, data) }
            }
            com.muyeon.app.ui.dancer.DancerDetailScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(id) }),
                onBack = { navController.popBackStack() },
                onLogin = { onOpenWeb(WebPaths.login("/dancers/$id")) },
                onOpenImage = { urls, i -> native("openImageViewer", org.json.JSONObject().put("urls", org.json.JSONArray(urls).toString()).put("index", i.toString())) },
                onOpenUrl = { url -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } },
                onReviews = { native("openReviewList", org.json.JSONObject().put("teacherId", id.toString())) },
                onOpenChat = { roomId, title -> native("openChatRoom", org.json.JSONObject().put("roomId", roomId.toString()).put("title", title)) },
            )
        }
        // ★ 2026-11-08 개인정보 수정(웹 /profileEdit) — 회원유형은 셸의 유형 화면(MY 머리와 같은 길).
        composable(Screen.ProfileEdit.route) { entry ->
            // ★ 2026-12-08 포인트 화면에서 돌아오면 잔액을 다시 받는다(포인트 화면이 남긴 결과 키).
            val pointsReturned by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.points.PointsResult.KEY_REFRESH, false).collectAsState()
            com.muyeon.app.ui.account.ProfileEditScreen(
                onClose = {
                    // ★ 12-14 정산 계좌 화면에서 왔으면 '돌아옴' 결과 키를 남긴다(계좌 화면이 본인인증 여부를 다시 받는다).
                    navController.previousBackStackEntry?.takeIf { it.destination.route == Screen.PayoutAccount.route }
                        ?.savedStateHandle?.set(com.muyeon.app.ui.deposit.payout.PayoutAccountResult.KEY_IDENTITY_RETURN, true)
                    navController.popBackStack()
                },
                onOpenPath = onOpenPath,
                onMemberType = { mainViewModel.onTypePicked(com.muyeon.app.ui.main.MainViewModel.TYPE_MANAGE) },
                // 화면이 맨 위(RESUMED)일 때만 — 두 번 눌러 두 번 쌓이지 않게.
                onPoints = {
                    if (entry.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.RESUMED) navController.navigate(Screen.Points.route)
                },
                pointsReturned = pointsReturned,
                onPointsReturnHandled = { entry.savedStateHandle[com.muyeon.app.ui.points.PointsResult.KEY_REFRESH] = false },
            )
        }
        composable(Screen.Points.route) { entry ->
            // ★ 2026-12-08 혜택 화면에서 돌아오면 잔액을 다시 받는다(혜택 화면이 남긴 결과 키).
            val benefitsReturned by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.benefits.BenefitsResult.KEY_REFRESH, false).collectAsState()
            com.muyeon.app.ui.points.PointsScreen(
                onBack = {
                    // 이 화면이 맨 위일 때만 닫는다(두 번 눌러 앞 화면까지 닫히지 않게).
                    if (navController.currentBackStackEntry == entry) {
                        navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.points.PointsResult.KEY_REFRESH, true)
                        navController.popBackStack()
                    }
                },
                // ★ 2026-12-08 '포인트 더 모으기' → 혜택. 혜택에서 왔으면 쌓지 않고 그 화면으로 돌아간다.
                onBenefits = {
                    if (navController.currentBackStackEntry == entry) {
                        if (navController.previousBackStackEntry?.destination?.route == Screen.Benefits.route) {
                            navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.points.PointsResult.KEY_REFRESH, true)
                            navController.popBackStack()
                        } else navController.navigate(Screen.Benefits.route)
                    }
                },
                returned = benefitsReturned,
                onReturnHandled = { entry.savedStateHandle[com.muyeon.app.ui.benefits.BenefitsResult.KEY_REFRESH] = false },
            )
        }
        // ★ 2026-12-08 혜택(웹 /benefits) — 내 포인트 줄 → 포인트 화면 · 보러가기 → 스타일 탭 · 쓰는 곳 → 레슨 목록.
        composable(Screen.Benefits.route) { entry ->
            val pointsReturned by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.points.PointsResult.KEY_REFRESH, false).collectAsState()
            val lessonTitle = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.lesson_list_title)
            val context = androidx.compose.ui.platform.LocalContext.current
            val top = { navController.currentBackStackEntry == entry }
            com.muyeon.app.ui.benefits.BenefitsScreen(
                onBack = {
                    if (top()) {
                        navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.benefits.BenefitsResult.KEY_REFRESH, true)
                        navController.popBackStack()
                    }
                },
                // 포인트 화면에서 왔으면 쌓지 않고 그 화면으로 돌아간다.
                onMyPoints = {
                    if (top()) {
                        if (navController.previousBackStackEntry?.destination?.route == Screen.Points.route) {
                            navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.benefits.BenefitsResult.KEY_REFRESH, true)
                            navController.popBackStack()
                        } else navController.navigate(Screen.Points.route)
                    }
                },
                onStyle = {
                    if (top()) {
                        navController.popBackStack(Screen.Main.route, inclusive = false)
                        onOpenPath(com.muyeon.app.ui.main.MainTab.STYLE.webPath)
                    }
                },
                onLessons = { if (top()) navController.navigate(Screen.LessonList.build(lessonTitle, null)) },
                // ★ 2026-12-16 미션 [참여] — 앱 경로 규칙(앱 화면은 이 화면 위에 쌓여 뒤로 오면 보던 자리 그대로).
                onOpenPath = { p -> if (top()) onOpenPath(p) },
                onOpenExternal = { url -> if (top()) runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } },
                returned = pointsReturned,
                onReturnHandled = { entry.savedStateHandle[com.muyeon.app.ui.points.PointsResult.KEY_REFRESH] = false },
                onBeetStore = { if (top()) navController.navigate(Screen.BeetStore.route) },
            )
        }
        // ★ 2026-12-25 비트 스토어 — 돌아가면 혜택이 다시 받는다(간식 개수).
        composable(Screen.BeetStore.route) { entry ->
            val context = androidx.compose.ui.platform.LocalContext.current
            val top = { navController.currentBackStackEntry == entry }
            com.muyeon.app.ui.earnloop.beet.grow.store.BeetStoreScreen(
                onBack = { if (top()) navController.popBackStack() },
                onOpenPath = { p -> if (top()) onOpenPath(p) },
                onOpenExternal = { url -> if (top()) runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } },
                onInvite = { if (top()) navController.navigate(Screen.SnackInvite.route) },
            )
        }
        composable(Screen.SnackInvite.route) { entry ->
            com.muyeon.app.ui.earnloop.beet.invite.SnackInviteScreen(onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() })
        }
        // ★ 2026-12-17 포인트 계속 모으기 A안 — 무용 질문 묶음(안쪽 이동은 DanceQnaHost) · 내 레슨 홍보. 돌아가면 혜택이 다시 받는다.
        composable(Screen.DanceQna.route) { entry ->
            val top = { navController.currentBackStackEntry == entry }
            com.muyeon.app.ui.earnloop.qna.DanceQnaHost(
                onBack = { if (top()) navController.popBackStack() },
                onOpenPath = { p -> if (top()) onOpenPath(p) },
            )
        }
        composable(Screen.LessonPromo.route) { entry ->
            val top = { navController.currentBackStackEntry == entry }
            com.muyeon.app.ui.earnloop.promo.LessonPromoScreen(
                onBack = { if (top()) navController.popBackStack() },
                onCreateLesson = { if (top()) onOpenPath("/lessons/create") },
            )
        }
        // ★ 2026-12-14 강사 MY › 예약금 정산 — 계좌 화면이 저장하고 닫히면 남긴 결과 키로 계좌 줄만 다시 받는다(스크롤 그대로).
        composable(Screen.DepositSettlements.route) { entry ->
            val saved by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.deposit.settlement.DepositSettlementsResult.KEY_ACCOUNT_SAVED, false).collectAsState()
            com.muyeon.app.ui.deposit.settlement.DepositSettlementsScreen(
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onOpenAccount = { if (navController.currentBackStackEntry == entry) navController.navigate(Screen.PayoutAccount.route) },
                accountSaved = saved,
                onAccountReturnHandled = { entry.savedStateHandle[com.muyeon.app.ui.deposit.settlement.DepositSettlementsResult.KEY_ACCOUNT_SAVED] = false },
            )
        }
        // ★ 2026-12-14 정산 계좌(글쓰기 규칙 — 나가기 팝업은 화면 안에서). 저장하면 앞 화면에 결과 키를 남기고 닫는다.
        composable(Screen.PayoutAccount.route) { entry ->
            val identityReturned by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.deposit.payout.PayoutAccountResult.KEY_IDENTITY_RETURN, false).collectAsState()
            com.muyeon.app.ui.deposit.payout.PayoutAccountScreen(
                // ★ 12-14 본인인증 — 앱의 개인정보 수정 화면(본인인증 칸이 있다). 닫히면 결과 키로 다시 받는다.
                onIdentity = { if (navController.currentBackStackEntry == entry) navController.navigate(Screen.ProfileEdit.route) },
                identityReturned = identityReturned,
                onIdentityReturnHandled = { entry.savedStateHandle[com.muyeon.app.ui.deposit.payout.PayoutAccountResult.KEY_IDENTITY_RETURN] = false },
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onSaved = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.deposit.settlement.DepositSettlementsResult.KEY_ACCOUNT_SAVED, true)
                        navController.popBackStack()
                    }
                },
            )
        }
        // ★ 2026-11-08 경력·자격 확인(웹 /my/credentials) — 본인인증 전이면 개인정보 수정(앱 화면)으로.
        composable(Screen.Credentials.route) {
            com.muyeon.app.ui.credential.CredentialsScreen(
                onBack = { navController.popBackStack() },
                onProfileEdit = { navController.navigate(Screen.ProfileEdit.route) },
            )
        }
        // ★ 2026-11-08 비밀번호 변경 · 대타 신뢰도(웹 /changePassword · /subTrust).
        composable(Screen.ChangePassword.route) { com.muyeon.app.ui.account.ChangePasswordScreen(onClose = { navController.popBackStack() }) }
        // ★ 2026-11-08 회원탈퇴(웹 /withdraw) — 완료 뒤 로그아웃은 설정과 같은 길(셸 onLoggedOut).
        composable(Screen.Withdraw.route) {
            com.muyeon.app.ui.account.WithdrawScreen(
                onClose = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                onLoggedOut = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    mainViewModel.onLoggedOut()
                },
            )
        }
        composable(Screen.LessonGenres.route) { com.muyeon.app.ui.account.LessonGenresScreen(onClose = { navController.popBackStack() }) }
        composable(Screen.SubTrust.route) { com.muyeon.app.ui.settings.SubTrustScreen(onBack = { navController.popBackStack() }) }
        // ★ 2026-12-21 대타 매너 온도 — 평가 화면이 저장하면 남긴 결과 키로 '남길 평가' 목록만 다시 받는다(스크롤 그대로).
        composable(Screen.SubManner.route) { entry ->
            val rated by entry.savedStateHandle.getStateFlow(com.muyeon.app.ui.submanner.SubMannerResult.KEY_RATED, false).collectAsState()
            com.muyeon.app.ui.submanner.SubMannerScreen(
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onRate = { id -> if (navController.currentBackStackEntry == entry) navController.navigate(Screen.SubRating.build(id)) },
                rated = rated,
                onRatedHandled = { entry.savedStateHandle[com.muyeon.app.ui.submanner.SubMannerResult.KEY_RATED] = false },
            )
        }
        // ★ 2026-12-21 대타 평가 — 푸시·알림·MY·지원자 화면에서 온다. 저장되면 앞 화면에 결과 키(앞 화면이 MY 매너 온도일 때만 읽는다).
        composable(Screen.SubRating.route, arguments = listOf(navArgument(Screen.SubRating.ARG_ID) { type = NavType.LongType })) { entry ->
            com.muyeon.app.ui.submanner.SubRatingScreen(
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onRated = { navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.submanner.SubMannerResult.KEY_RATED, true) },
            )
        }
        // ★ 2026-11-08 상담 채팅(웹 /support/chat) — 방은 운영자 답장 푸시의 착지점.
        composable(Screen.SupportChatList.route) {
            com.muyeon.app.ui.support.SupportChatListScreen(
                onBack = { navController.popBackStack() },
                onOpenRoom = { id -> navController.navigate(Screen.SupportChatRoom.build(id)) },
                onOpenPath = onOpenPath,
            )
        }
        composable(Screen.SupportChatRoom.route, arguments = listOf(navArgument(Screen.SupportChatRoom.ARG_ROOM) { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString(Screen.SupportChatRoom.ARG_ROOM)?.toLongOrNull() ?: 0L
            com.muyeon.app.ui.support.SupportChatRoomScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(id) }),
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                onMy = { navController.popBackStack(Screen.Main.route, inclusive = false); onOpenPath("/mypage") },
            )
        }
        // ★ 2026-11-08 홈 '전체보기' 레슨 목록(웹 /lessonList).
        composable(
            Screen.LessonList.route,
            arguments = listOf(
                navArgument(Screen.LessonList.ARG_TITLE) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.LessonList.ARG_TYPE) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.LessonList.ARG_GENRE) { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { e ->
            val title = e.arguments?.getString(Screen.LessonList.ARG_TITLE).orEmpty()
            val type = e.arguments?.getString(Screen.LessonList.ARG_TYPE)?.takeIf { it.isNotBlank() }
            val genre = e.arguments?.getString(Screen.LessonList.ARG_GENRE)?.takeIf { it.isNotBlank() }
            com.muyeon.app.ui.lessonlist.LessonListScreen(
                title = title,
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(type, genre) }),
                onBack = { navController.popBackStack() },
                onOpenLesson = { id ->
                    context.findActivity()?.let { a ->
                        com.muyeon.app.webview.NativeActionRouter.open(a, "openLessonDetail", org.json.JSONObject().put("lessonId", id.toString()))
                    }
                },
                onLogin = { onOpenWeb(WebPaths.login(Screen.LessonList.build(title, type, genre).let { "/$it" })) },
            )
        }
        // ★ 2026-11-08 홈 [레슨] '레슨을 찾는 회원들' 전체보기 — 누르면 견적 응답(/availableQuotes/:id) · 내 요청은 받은 견적.
        composable(
            Screen.QuoteFeed.route,
            arguments = listOf(
                navArgument(Screen.QuoteFeed.ARG_CATEGORY) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.QuoteFeed.ARG_OPEN) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.QuoteFeed.ARG_FROM) { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { e ->
            val category = e.arguments?.getString(Screen.QuoteFeed.ARG_CATEGORY)?.takeIf { it.isNotBlank() }
            val openId = e.arguments?.getString(Screen.QuoteFeed.ARG_OPEN)?.toLongOrNull()
            // ★ 2026-12-18 강사 · 학원(레슨 제공 중)은 새 목록(필터 · 숨기기 · 상세 시트 · 견적 작성 전체 화면).
            val feedRule: com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase = org.koin.compose.koinInject()
            if (feedRule.canBrowseAll) {
                com.muyeon.app.ui.reqlist.ReqListScreen(
                    viewModel = org.koin.androidx.compose.koinViewModel(),
                    onBack = { navController.popBackStack() },
                    openId = openId,
                    fromLink = e.arguments?.getString(Screen.QuoteFeed.ARG_FROM) == Screen.QuoteFeed.FROM_LINK,
                )
            } else com.muyeon.app.ui.quotefeed.QuoteFeedScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(parameters = { org.koin.core.parameter.parametersOf(category) }),
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
                openId = openId,
            )
        }
        // ★ 2026-11-08 (b4) 약관 — 버전을 오가면 같은 화면을 새로 쌓는다(웹 Link).
        composable(
            Screen.Policy.route,
            arguments = listOf(
                navArgument(Screen.Policy.ARG_DOC) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(Screen.Policy.ARG_VERSION) { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { e ->
            val doc = e.arguments?.getString(Screen.Policy.ARG_DOC)?.takeIf { it.isNotBlank() } ?: Screen.Policy.DEFAULT_DOC
            val version = e.arguments?.getString(Screen.Policy.ARG_VERSION)?.takeIf { it.isNotBlank() }
            com.muyeon.app.ui.policy.PolicyScreen(
                version = version,
                onBack = { navController.popBackStack() },
                onOpenVersion = { v -> navController.navigate(Screen.Policy.build(doc, v)) },
                viewModel = org.koin.androidx.compose.koinViewModel(key = "policy:$doc:$version", parameters = { org.koin.core.parameter.parametersOf(doc, version) }),
            )
        }
        // ★ 2026-11-08 (b4) 서비스 소개 — '둘러보기'는 홈 탭(쌓인 화면을 내린다).
        composable(Screen.About.route) {
            com.muyeon.app.ui.about.AboutScreen(
                onBack = { navController.popBackStack() },
                onHome = { navController.popBackStack(Screen.Main.route, inclusive = false); onOpenPath("/home") },
                onOpenPath = onOpenPath,
            )
        }
        // ★ 2026-11-08 (b4) 관심 지역 — [확인]은 MY(웹 navigate('/mypage')), 지역 추가는 고르면 목록으로 돌아온다.
        composable(Screen.MyRegions.route) {
            com.muyeon.app.ui.region.MyRegionsScreen(
                onBack = { navController.popBackStack() },
                onAdd = { navController.navigate(Screen.AddRegion.route) },
                onDone = { navController.popBackStack(Screen.Main.route, inclusive = false); onOpenPath("/mypage") },
            )
        }
        composable(Screen.AddRegion.route) {
            com.muyeon.app.ui.region.AddRegionScreen(
                onBack = { navController.popBackStack() },
                onAdded = { if (!navController.popBackStack(Screen.MyRegions.route, inclusive = false)) { navController.popBackStack(); navController.navigate(Screen.MyRegions.route) } },
            )
        }
        // ★ 2026-11-08 (b4) 관심 조건 알림 — 저장 팝업을 닫으면 MY(웹 navigate('/mypage')).
        composable(Screen.Alerts.route) {
            com.muyeon.app.ui.alerts.AlertSettingsScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack(Screen.Main.route, inclusive = false); onOpenPath("/mypage") },
            )
        }
        // ★ 2026-11-09 공연·캐스팅 검색 — 탭 위 화면(탭바 없음). 홈 아이콘은 홈 탭으로.
        composable(
            Screen.Search.route,
            arguments = listOf(navArgument(Screen.Search.ARG_DOMAIN) { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { e ->
            com.muyeon.app.ui.search.SearchScreen(
                domains = com.muyeon.app.ui.search.rememberSearchDomains(),
                initialKey = e.arguments?.getString(Screen.Search.ARG_DOMAIN) ?: com.muyeon.app.ui.search.SearchDomainKeys.PERFORMANCE,
                onBack = { navController.popBackStack() },
                onHome = {
                    navController.popBackStack(Screen.Main.route, inclusive = false)
                    mainViewModel.selectTab(com.muyeon.app.ui.main.MainTab.HOME)
                },
                onOpen = { route -> navController.navigate(route) },
            )
        }
        composable(
            Screen.PerformanceDetail.route,
            arguments = listOf(navArgument(Screen.PerformanceDetail.ARG_ID) { type = NavType.StringType }),
        ) {
            PerformanceDetailScreen(
                onBack = { navController.popBackStack() },
                onLogin = { onOpenWeb(WebPaths.login("/performance")) },
            )
        }
        // ★ 2026-11-08 묶음 2 — 학원 정보 관리(저장 뒤 웹처럼 MY) · 캐스팅·공연 자료 업로드(등록된 글은 앱 경로표로).
        composable(
            Screen.AcademyEdit.route,
            arguments = listOf(navArgument(Screen.AcademyEdit.ARG_AI_DRAFT) { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { e ->
            com.muyeon.app.ui.academyedit.AcademyEditScreen(
                aiDraftId = e.arguments?.getString(Screen.AcademyEdit.ARG_AI_DRAFT)?.takeIf { it.isNotBlank() },
                onBack = { navController.popBackStack() },
                onMy = { navController.popBackStack(Screen.Main.route, inclusive = false); onOpenPath("/mypage") },
            )
        }
        composable(Screen.CastingMaterials.route, arguments = listOf(navArgument(Screen.CastingMaterials.ARG_KIND) { type = NavType.StringType })) { e ->
            val kind = com.muyeon.domain.model.castingmaterial.CastingMaterialKind.of(e.arguments?.getString(Screen.CastingMaterials.ARG_KIND))
            com.muyeon.app.ui.castingmaterial.CastingMaterialsScreen(
                viewModel = org.koin.androidx.compose.koinViewModel(key = kind.code, parameters = { org.koin.core.parameter.parametersOf(kind) }),
                onBack = { navController.popBackStack() },
                onOpenPath = onOpenPath,
            )
        }
        // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정(AppNavGraphB3).
        b3Graph(navController)
        // ★ 2026-12-05 스타일 상세·글쓰기·통계·내 스타일·앱 안 브라우저.
        styleGraph(navController, isLoggedIn = { mainViewModel.state.value.isLoggedIn }, onLogin = { path -> onOpenWeb(WebPaths.login(path)) })
        // ★ 2026-12-06 쇼핑 카테고리 · 브랜드(스타일 탭 위 바 [카테고리]).
        shopGraph(navController, onLogin = { path -> onOpenWeb(WebPaths.login(path)) }, onOpenPath = onOpenPath)
    }
}

/** 공고 상세 — 종류마다 자기 화면. 채팅 창(ChatActivity)의 대타 카드도 같은 자리를 쓴다. */
@Composable
internal fun PostingDetailRoute(
    kind: DetailKind, id: Int, onBack: () -> Unit, onOpenPosting: (Int) -> Unit, onOpenPath: (String) -> Unit, onEdit: (Int) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val nav = com.muyeon.app.ui.postingdetail.PostingDetailNav(
        onBack = onBack, onOpenPosting = onOpenPosting, onOpenPath = onOpenPath,
        // 로그인하고 돌아오면 이 공고 그대로.
        onLogin = { com.muyeon.app.ui.auth.LoginActivity.start(context, "/${kind.path}/$id") },
        onEdit = { onEdit(id) },
        onWriteResume = {
            val mode = com.muyeon.app.ui.resume.ResumeMode.forActiveType(com.muyeon.app.webview.ActiveRole.current(context))
            val dancer = kind == DetailKind.CASTING || mode.isDancer
            com.muyeon.app.ui.resume.ResumeActivity.startEdit(context, null, com.muyeon.app.ui.resume.ResumeMode.DANCER.raw.takeIf { dancer })
        },
    )
    when (kind) {
        DetailKind.JOB -> com.muyeon.app.ui.postingdetail.JobDetailScreen(id, nav)
        DetailKind.SUB -> com.muyeon.app.ui.postingdetail.SubDetailScreen(id, nav)
        DetailKind.CASTING -> com.muyeon.app.ui.postingdetail.CastingDetailScreen(id, nav)
    }
}
