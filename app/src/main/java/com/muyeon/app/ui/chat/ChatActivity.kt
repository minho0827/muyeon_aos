package com.muyeon.app.ui.chat

import com.muyeon.app.navigation.backFrom
import com.muyeon.app.navigation.navigateOnce
import com.muyeon.app.ui.common.setEdgeContent

import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.muyeon.app.ui.chat.community.communitySubScreens
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.muyeon.app.chat.socket.ChatSocketLifecycleObserver
import com.muyeon.app.chat.socket.ChatSocketManager
import com.muyeon.app.result.OnResultKeys
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.ReturnResultKeys
import com.muyeon.app.result.launchScreen
import com.muyeon.app.utils.TokenManager

/**
 * 채팅 컨테이너 — 웹 `openChatList` / `openChatRoom` 브릿지 진입점.
 *  iOS 는 ChatListView(NavigationView) 안에서 ChatRoomView 를 push 한다. 동일 스택을 NavHost 로.
 *
 *  소켓은 앱 전역 단일([ChatSocketManager]) — 화면이 아니라 프로세스 수명에 맞춘다.
 *  진입 시 connect, 백그라운드 전환은 [ChatSocketLifecycleObserver] 가 pause/resume.
 *
 *  결과: 닫히면 CHAT_ROOMS·CHAT_ROOM(목록 배지·방 상태가 바뀌었을 수 있다).
 *  NavHost 안: 방·차단목록 → 목록 복귀 시 CHAT_ROOMS 로 목록 재조회.
 */
class ChatActivity : ResultActivity() {


    override val defaultResultKeys = setOf(ResultKeys.CHAT_ROOMS, ResultKeys.CHAT_ROOM)

    companion object {
        private const val EXTRA_ROOM_ID = "roomId"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_FILTER = "filter"
        private const val EXTRA_DISPATCH_ID = "dispatchId"   // 설문 응답 푸시 — 대상 설문 카드
        private const val EXTRA_PROPOSAL_ID = "proposalId"   // 약속 제안 푸시·웹 — 대상 제안 카드
        private const val EXTRA_COMMUNITY_ID = "communityRoomId" // ★ 12-05 커뮤니티 방 링크 — 소개(입장) 시트 또는 방

        /** 목록부터. filter 는 웹 openChatList 의 세그먼트 문자열(requested|responded|inquiry). */
        fun listIntent(context: Context, filter: String? = null): Intent =
            Intent(context, ChatActivity::class.java).putExtra(EXTRA_FILTER, filter ?: "")

        /**
         * 특정 방 직행(견적 채택·푸시 딥링크). 뒤로가면 목록.
         *  [dispatchId]·[proposalId] 가 있으면 방에 들어간 뒤 그 설문/약속 제안 카드로 스크롤해 강조한다
         *  (iOS ChatRoomView initialSurveyDispatchId·initialProposalId).
         */
        fun roomIntent(
            context: Context,
            roomId: Int,
            title: String? = null,
            dispatchId: Int? = null,
            proposalId: Int? = null,
        ): Intent =
            Intent(context, ChatActivity::class.java)
                .putExtra(EXTRA_ROOM_ID, roomId)
                .putExtra(EXTRA_TITLE, title ?: "")
                .apply {
                    dispatchId?.takeIf { it > 0 }?.let { putExtra(EXTRA_DISPATCH_ID, it) }
                    proposalId?.takeIf { it > 0 }?.let { putExtra(EXTRA_PROPOSAL_ID, it) }
                }

        /**
         * ★ 2026-12-05 커뮤니티 방 링크(https://muyeon.co.kr/chat/community/{id}) — 커뮤니티 칩 목록 위에
         *  참여 중이면 그 방, 아니면 소개(입장) 시트. 떠 있는 채팅 화면이 있으면 그 화면이 onNewIntent 로 받는다.
         */
        fun startCommunity(context: Context, roomId: Int) = context.launchScreen(
            listIntent(context, "community").putExtra(EXTRA_COMMUNITY_ID, roomId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )

        fun startList(context: Context, filter: String? = null) =
            context.launchScreen(listIntent(context, filter))

        fun startRoom(
            context: Context,
            roomId: Int,
            title: String? = null,
            dispatchId: Int? = null,
            proposalId: Int? = null,
        ) = context.launchScreen(
            // ★ 2026-10-30 채팅방은 한 번에 하나(카톡 방식, PACERA 048da603) — 채팅 → 레슨 상세 → '채팅으로 이동'처럼
            //  같은 방을 또 열면 액티비티가 끝없이 쌓였다. 떠 있는 채팅 화면이 있으면 그 위 화면을 닫고(CLEAR_TOP)
            //  그 화면이 onNewIntent 로 받아, 같은 방이면 그대로 두고 다른 방이면 보던 방을 닫고 연다.
            roomIntent(context, roomId, title, dispatchId, proposalId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    // 직행 대상(방·설문 카드·약속 제안 카드) — onNewIntent 로 바뀔 수 있어 상태로 둔다.
    private var deepRoomId by mutableIntStateOf(0)
    private var deepDispatchId by mutableStateOf<Int?>(null)
    private var deepProposalId by mutableStateOf<Int?>(null)
    private var navController: NavHostController? = null
    /** ★ 12-05 링크로 연 커뮤니티 방(소개 시트·방 열기 후 비운다). */
    private var deepCommunityId by mutableStateOf<Int?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getIntExtra(EXTRA_COMMUNITY_ID, 0).takeIf { it > 0 }?.let { cid ->
            // 커뮤니티 방 링크 — 목록(커뮤니티 칩)으로 돌아가 그 위에 소개 시트·방을 연다.
            deepCommunityId = cid
            navController?.let { nav ->
                val hasList = runCatching { nav.getBackStackEntry("list") }.isSuccess
                if (hasList) nav.popBackStack("list", inclusive = false)
                else nav.navigate("list") { popUpTo(nav.graph.id) { inclusive = true } }
            }
            return
        }
        val rid = intent.getIntExtra(EXTRA_ROOM_ID, 0)
        if (rid <= 0) return
        deepRoomId = rid
        deepDispatchId = intent.getIntExtra(EXTRA_DISPATCH_ID, 0).takeIf { it > 0 }
        deepProposalId = intent.getIntExtra(EXTRA_PROPOSAL_ID, 0).takeIf { it > 0 }
        val nav = navController ?: return
        // 보고 있는 방이면 그대로(위 화면은 CLEAR_TOP 이 이미 닫았다).
        if (nav.currentBackStackEntry?.arguments?.getString("roomId")?.toIntOrNull() == rid) return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        // 설문·약속 카드 직행은 직행용 경로(room/{id})로 — 그쪽만 대상 카드로 스크롤한다.
        val route = if (deepDispatchId != null || deepProposalId != null) "room/$rid" else "room/$rid?title=$title"
        nav.navigate(route) {
            // 보던 방은 닫는다 — 목록이 있으면 목록 위로, 방으로 시작했으면 그 방까지 지운다.
            val hasList = runCatching { nav.getBackStackEntry("list") }.isSuccess
            if (hasList) popUpTo("list") else popUpTo(nav.graph.id) { inclusive = true }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepRoomId = intent.getIntExtra(EXTRA_ROOM_ID, 0)
        val startRoomId = deepRoomId
        deepCommunityId = intent.getIntExtra(EXTRA_COMMUNITY_ID, 0).takeIf { it > 0 }
        val deepTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        deepDispatchId = intent.getIntExtra(EXTRA_DISPATCH_ID, 0).takeIf { it > 0 }
        deepProposalId = intent.getIntExtra(EXTRA_PROPOSAL_ID, 0).takeIf { it > 0 }
        val filter = ChatRoomFilter.from(intent.getStringExtra(EXTRA_FILTER)?.ifEmpty { null })

        // 소켓 연결 + 백그라운드 pause/resume 옵저버 등록(둘 다 idempotent).
        ChatSocketManager.connect(this)
        ChatSocketLifecycleObserver.ensureAttached(this)

        setEdgeContent {
            val nav = rememberNavController()
            navController = nav
            com.muyeon.app.analytics.TrackNavigation("Chat", nav)
            val token = remember { TokenManager.getAccessToken(this) }
            val api = remember { ChatApi(token) }

            // ★ 목록 상태는 NavHost **바깥**에 둔다 — 방에 들어가면 목록 composable 이
            //   composition 에서 빠지므로, 안에 두면 목록·필터가 매번 날아간다.
            val listState = remember { ChatListState(api) }
            // ★ 2026-11-07 '상담' 칩(무용연 고객센터) — 보일 때만(eligibility.showChip).
            val supportState = remember { SupportChatState(api, token) }
            LaunchedEffect(Unit) { supportState.refreshAccess() }
            val scope = rememberCoroutineScope()
            // ★ 2026-12-04 고른 칩(커뮤니티 등)은 프로세스가 죽어도 남긴다 — 되살아나면 그 칩으로.
            var savedFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
            val initialFilter = remember { savedFilter?.let { n -> ChatRoomFilter.entries.firstOrNull { it.name == n } } ?: filter }
            LaunchedEffect(Unit) {
                listState.setFilterFrom(initialFilter)
                listState.start(scope)
                listState.load()
            }
            LaunchedEffect(listState.filter) { savedFilter = listState.filter.name }
            // 커뮤니티 방 링크로 들어오면 커뮤니티 칩으로.
            LaunchedEffect(deepCommunityId) { if (deepCommunityId != null) listState.filter = ChatRoomFilter.COMMUNITY }

            // ★ 2026-12-04 '커뮤니티' 칩 — [내 방]·[둘러보기] 상태는 NavHost 바깥(이 액티비티 수명, Koin).
            //  칩 배지(안 읽은 수)는 칩을 열기 전에도 보이고, 방을 다녀와도 목록·스크롤이 그대로다.
            //  방 → 목록 결과는 콜백으로만(CommunityRoomEvents) — 바뀐 줄만 고친다.
            val communityMine: com.muyeon.app.ui.chat.community.CommunityMineViewModel = org.koin.androidx.compose.koinViewModel()
            val communityBrowse: com.muyeon.app.ui.chat.community.CommunityBrowseViewModel = org.koin.androidx.compose.koinViewModel()
            LaunchedEffect(Unit) { communityMine.start() }
            val communityGuard = remember { com.muyeon.app.ui.chat.community.CommunityTapGuard() }
            // 연타·중복 이동 막기 — 목록에서만, 0.6초 안의 두 번째 이동은 버린다.
            val openCommunityRoom: (Int, String, Boolean) -> Unit = { rid, title, muted ->
                if (nav.currentDestination?.route == "list" && communityGuard.pass()) {
                    nav.navigate("community/$rid?title=${android.net.Uri.encode(title)}&muted=$muted")
                }
            }
            val communityEvents = remember(communityMine, communityBrowse) {
                com.muyeon.app.ui.chat.community.CommunityRoomEvents(
                    onRead = { communityMine.markRead(it) },
                    onLeft = { communityMine.remove(it); communityBrowse.markLeft(it) },
                    onRemoved = { communityMine.remove(it); communityBrowse.remove(it) },
                    onInfo = { communityMine.update(it); communityBrowse.update(it) },
                    onMuted = { rid, m -> communityMine.setMuted(rid, m) },
                )
            }

            // 화면이 다시 보일 때마다 조용히 재조회.
            //  ⚠️ 이게 없으면 백그라운드에 다녀온 사이 온 메시지가 목록에 안 뜬다 —
            //    소켓은 ON_STOP 에서 끊기고 이벤트는 replay=0 이라 통째로 유실되기 때문이다.
            //    (최초 진입의 ON_RESUME 은 위 load() 와 겹치지만 요청이 합쳐져 1회로 끝난다.)
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) listState.requestReload(immediate = true)
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // ★ 2026-12-07 방 직행은 선언한 경로 그대로 시작하고 방 번호는 인자 기본값으로(ChatRoomStart 참고).
            //  예전 "room/$startRoomId" 는 방 번호가 화면에 안 넘어가 링크·푸시 탭이 빈 방을 열었다.
            val start = ChatRoomStart.startDestination(startRoomId)

            // ★ 2026-11-04 빠져나올 때만 iOS 내비게이션처럼(오른쪽으로 밀려 나감) — ui/common/nav/MuyeonNav.
            NavHost(
                nav, startDestination = start,
                popEnterTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popEnter,
                popExitTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popExit,
            ) {
                composable("list") { entry ->
                    // 방·차단목록에서 돌아오면 목록을 다시 읽는다(ON_RESUME 은 액티비티 복귀만 잡는다).
                    entry.OnResultKeys { keys ->
                        if (ResultKeys.CHAT_ROOMS in keys) listState.requestReload()
                    }
                    ChatListScreen(
                        state = listState,
                        onClose = { finish() },
                        onOpenRoom = { rid, title -> nav.navigate("room/$rid?title=$title") },
                        onOpenBlocked = { nav.navigate("blocked") },
                        support = supportState,
                        onOpenWebPath = { path -> com.muyeon.app.webview.NativeWebRoute.openWebAndFinish(this@ChatActivity, path) },
                        onOpenRequests = { if (nav.currentDestination?.route == "list") nav.navigate("requests") },
                        communityUnread = communityMine.unreadTotal,
                        communityContent = {
                            com.muyeon.app.ui.chat.community.CommunityChatSection(
                                mine = communityMine,
                                browse = communityBrowse,
                                onOpenRoom = openCommunityRoom,
                                onCreate = { if (nav.currentDestination?.route == "list") nav.navigate("communityCreate") },
                                linkRoomId = deepCommunityId,
                                onLinkConsumed = { deepCommunityId = null },
                            )
                        },
                    )
                }
                // ★ 2026-12-04 커뮤니티 방 — 1:1 ChatRoomScreen 과 따로(보낸 사람 모양·서랍·공지가 다르다).
                composable(
                    "community/{roomId}?title={title}&muted={muted}",
                    arguments = listOf(
                        androidx.navigation.navArgument("title") { defaultValue = "" },
                        androidx.navigation.navArgument("muted") { defaultValue = "false" },
                    ),
                ) { entry ->
                    val rid = entry.arguments?.getString("roomId")?.toIntOrNull() ?: 0
                    val t = entry.arguments?.getString("title").orEmpty()
                    val muted = entry.arguments?.getString("muted") == "true"
                    // 화면(NavBackStackEntry)에 붙는다 — 방을 떠나면 onCleared → 소켓 방 나가기.
                    val vm: com.muyeon.app.ui.chat.community.CommunityRoomViewModel =
                        org.koin.androidx.compose.koinViewModel(key = "community-$rid") { org.koin.core.parameter.parametersOf(rid, t, muted) }
                    // 보고 있는 방 — 목록 안 읽은 수를 늘리지 않는다.
                    DisposableEffect(rid) {
                        communityMine.activeRoomId = rid
                        onDispose { if (communityMine.activeRoomId == rid) communityMine.activeRoomId = null }
                    }
                    // ★ 12-05 투표 상세에서 돌아온 내 표 → 카드 ✓.
                    com.muyeon.app.ui.chat.community.CommunityPollResultEffect(entry) { pid, mine -> vm.applyMyVotes(pid, mine) }
                    val roomNav = remember(rid) { com.muyeon.app.ui.chat.community.communityRoomNav(nav, rid, com.muyeon.app.ui.chat.community.CommunityTapGuard()) }
                    com.muyeon.app.ui.chat.community.CommunityRoomScreen(
                        vm = vm, events = communityEvents, onBack = { if (!nav.popBackStack()) finish() }, nav = roomNav,
                    )
                }
                // ★ 12-05 커뮤니티 방 하위 화면(사진·링크·참여자·투표).
                communitySubScreens(nav, onClose = { finish() })
                // ★ 2026-12-04 커뮤니티 방 만들기 — 만들면 내 방 맨 위에 넣고 그 방으로(만들기 화면은 뒤로 쌓지 않는다).
                composable("communityCreate") {
                    val vm: com.muyeon.app.ui.chat.community.CommunityCreateViewModel = org.koin.androidx.compose.koinViewModel()
                    com.muyeon.app.ui.chat.community.CommunityCreateScreen(
                        vm = vm,
                        onClose = { if (!nav.popBackStack()) finish() },
                        onDone = { s ->
                            communityMine.upsert(s)
                            nav.navigate("community/${s.roomId}?title=${android.net.Uri.encode(s.name)}&muted=false") {
                                popUpTo("communityCreate") { inclusive = true }
                            }
                        },
                    )
                }
                composable("blocked") { entry ->
                    nav.ReturnResultKeys(entry, ResultKeys.CHAT_ROOMS)
                    BlockedUsersScreen(api = api, onBack = { nav.popBackStack() })
                }
                composable(
                    ChatRoomStart.ROOM,
                    arguments = listOf(
                        androidx.navigation.navArgument(ChatRoomStart.NAV_ARG) { defaultValue = ChatRoomStart.defaultArg(startRoomId) },
                    ),
                ) { entry ->
                    nav.ReturnResultKeys(entry, ResultKeys.CHAT_ROOMS)
                    val rid = ChatRoomStart.roomIdOf(entry.arguments?.getString(ChatRoomStart.NAV_ARG))
                    // ★ 2026-10-30 remember{} 로 만들면 ViewModel.onCleared 가 영영 안 불려 방 입장(join-room)이 풀리지 않았다
                    //  → 나간 방도 서버는 '보는 중'으로 알아 푸시·안읽음이 빠지고, 남은 VM 이 새 메시지를 읽음 처리했다.
                    //  viewModel(key) 는 이 화면(NavBackStackEntry)에 붙어 방을 떠날 때 onCleared → leaveRoom 이 불린다.
                    val vm: ChatRoomViewModel = viewModel(key = "room-$rid") { ChatRoomViewModel(rid, deepTitle, api, token) }
                    ActiveRoomEffect(listState, rid)
                    // 딥링크 대상 카드는 직행한 방에만 적용한다(목록에서 다시 연 방에는 적용하지 않음).
                    val isDeepRoom = rid == deepRoomId
                    ChatRoomScreen(
                        vm = vm,
                        onBack = { if (!nav.popBackStack()) finish() },
                        initialSurveyDispatchId = deepDispatchId.takeIf { isDeepRoom },
                        initialProposalId = deepProposalId.takeIf { isDeepRoom },
                        onOpenSubPosting = { pid -> nav.navigate("subPosting/$pid") },
                        // ★ 2026-11-26 ⋯ 메뉴 나가기 성공 → 목록에서 이 방을 빼고(명시적 결과) 방을 닫는다.
                        onLeft = { listState.onRoomLeft(rid); if (!nav.popBackStack()) finish() },
                        // ★ 2026-12-05 상품 링크 카드 → 채팅 창 안 앱 안 브라우저(글쓴이 줄과 함께) · [글 보기] → 스타일 글.
                        onOpenStyleLink = { url, postId, tagId -> nav.navigate(com.muyeon.app.navigation.Screen.InAppBrowser.build(url, postId, tagId)) },
                        onOpenStylePost = { pid -> com.muyeon.app.ui.main.MainActivity.openPath(this@ChatActivity, "/style/post/$pid") },
                    )
                }
                // ★ 2026-12-05 메시지 요청함 — 방을 열었다 돌아오면 다시 읽고(수락·삭제 반영), 목록도 다시 읽는다.
                composable("requests") { entry ->
                    nav.ReturnResultKeys(entry, ResultKeys.CHAT_ROOMS)
                    val reqScope = rememberCoroutineScope()
                    val model = remember { ChatRequestsModel({ c -> api.getRequests(c) }, reqScope) }
                    LaunchedEffect(Unit) { model.load() }
                    entry.OnResultKeys { keys -> if (ResultKeys.CHAT_ROOMS in keys) model.load() }
                    ChatRequestsScreen(
                        model = model,
                        onBack = { if (!nav.popBackStack()) finish() },
                        onOpenRoom = { rid, title -> nav.navigate("room/$rid?title=$title") },
                    )
                }
                // ★ 2026-12-05 앱 안 브라우저(상품 링크 카드) — 메인 화면과 같은 화면·같은 경로.
                composable(com.muyeon.app.navigation.Screen.InAppBrowser.route, arguments = com.muyeon.app.navigation.inAppBrowserArgs()) { e ->
                    val args = e.arguments
                    com.muyeon.app.ui.browser.InAppBrowserScreen(
                        url = args?.getString(com.muyeon.app.navigation.Screen.InAppBrowser.ARG_URL).orEmpty(),
                        onClose = { if (!nav.popBackStack()) finish() },
                        postId = args?.getString(com.muyeon.app.navigation.Screen.InAppBrowser.ARG_POST_ID)?.toLongOrNull(),
                        tagId = args?.getString(com.muyeon.app.navigation.Screen.InAppBrowser.ARG_TAG_ID)?.toLongOrNull(),
                    )
                }
                // ★ 2026-11-16 대타 카드 [공고 보기] — 채팅 창을 닫지 않고 같은 공고 화면(SubDetailScreen)을 연다. 뒤로 가면 방으로.
                composable("subPosting/{id}") { entry ->
                    val pid = entry.arguments?.getString("id")?.toIntOrNull() ?: 0
                    com.muyeon.app.navigation.PostingDetailRoute(
                        com.muyeon.app.ui.postingdetail.DetailKind.SUB, pid,
                        onBack = nav.backFrom(entry) { finish() },
                        onOpenPosting = { other -> nav.navigateOnce("subPosting/$other") },
                        onOpenPath = { path -> com.muyeon.app.ui.main.MainActivity.openPath(this@ChatActivity, path) },
                        onEdit = { com.muyeon.app.ui.main.MainActivity.openPath(this@ChatActivity, "/subs/$it/edit") },
                    )
                }
                composable("room/{roomId}?title={title}") { entry ->
                    nav.ReturnResultKeys(entry, ResultKeys.CHAT_ROOMS)
                    val rid = entry.arguments?.getString("roomId")?.toIntOrNull() ?: 0
                    val t = entry.arguments?.getString("title").orEmpty()
                    val vm: ChatRoomViewModel = viewModel(key = "room-$rid") { ChatRoomViewModel(rid, t, api, token) }
                    ActiveRoomEffect(listState, rid)
                    ChatRoomScreen(
                        vm = vm, onBack = { if (!nav.popBackStack()) finish() },
                        onOpenSubPosting = { pid -> nav.navigate("subPosting/$pid") },
                        // ★ 2026-11-26 ⋯ 메뉴 나가기 성공 → 목록에서 이 방을 빼고(명시적 결과) 방을 닫는다.
                        onLeft = { listState.onRoomLeft(rid); if (!nav.popBackStack()) finish() },
                        // ★ 2026-12-05 상품 링크 카드 → 채팅 창 안 앱 안 브라우저(글쓴이 줄과 함께) · [글 보기] → 스타일 글.
                        onOpenStyleLink = { url, postId, tagId -> nav.navigate(com.muyeon.app.navigation.Screen.InAppBrowser.build(url, postId, tagId)) },
                        onOpenStylePost = { pid -> com.muyeon.app.ui.main.MainActivity.openPath(this@ChatActivity, "/style/post/$pid") },
                    )
                }
            }
            // ★ 2026-12-05 앱 전체 위 배너(MainActivity 와 상태 하나) — 앞에 있는 화면만 그린다.
            com.muyeon.app.ui.common.banner.TopBannerHost()
        }
    }
}

/**
 * 방 화면이 떠 있는 동안 목록 상태에 "지금 보고 있는 방" 을 알린다 — 그 방의 안읽음은 0 으로 표시된다.
 *  방이 겹쳐 열리는 경우(딥링크 → 다른 방) 나중에 열린 방이 우선이며, 내 방이 아닐 때는 지우지 않는다.
 */
@androidx.compose.runtime.Composable
private fun ActiveRoomEffect(listState: ChatListState, roomId: Int) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    DisposableEffect(roomId) {
        listState.activeRoomId = roomId
        // ★ 2026-12-05 보고 있는 방 — 그 방 푸시는 띄우지 않고, 쌓인 알림은 지운다.
        com.muyeon.app.ui.common.banner.TopBannerCenter.viewingRoomId = roomId
        com.muyeon.app.service.ChatNotifier.cancelRoom(ctx, roomId)
        onDispose {
            if (listState.activeRoomId == roomId) listState.activeRoomId = null
            if (com.muyeon.app.ui.common.banner.TopBannerCenter.viewingRoomId == roomId) com.muyeon.app.ui.common.banner.TopBannerCenter.viewingRoomId = null
        }
    }
}
