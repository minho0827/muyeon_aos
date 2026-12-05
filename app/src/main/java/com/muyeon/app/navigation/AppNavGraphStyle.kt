package com.muyeon.app.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

/**
 * ★ 2026-12-05 스타일 탭 위 화면 — 상세 · 글쓰기/고치기 · 통계 · 내 스타일 · 앱 안 브라우저. AppNavHost 가 한 줄로 붙인다.
 *   로그인이 필요한데 비회원이면 [onLogin](돌아올 웹 주소) — 셸이 앱 로그인 화면을 열고, 마치면 그 주소(NativeRoutesStyle)로 다시 온다.
 */
internal fun NavGraphBuilder.styleGraph(
    navController: NavHostController,
    isLoggedIn: () -> Boolean,
    onLogin: (String) -> Unit,
) {
    composable(
        Screen.StylePost.route,
        arguments = listOf(
            navArgument(Screen.StylePost.ARG_ID) { type = NavType.StringType },
            // ★ 12-05 알림 댓글 — 댓글 시트를 열고 그 댓글로.
            navArgument(Screen.StylePost.ARG_COMMENT) { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) {
        com.muyeon.app.ui.style.StylePostScreen(
            onBack = { navController.popBackStack() },
            onLogin = { id -> onLogin("/style/post/$id") },
            onEdit = { id -> navController.navigate(Screen.StyleWrite.build(id)) },
            onInsights = { id -> navController.navigate(Screen.StyleInsights.build(id)) },
            onOpenUrl = { url, postId, tagId -> navController.navigate(Screen.InAppBrowser.build(url, postId, tagId)) },
            onOpenPost = { id -> navController.navigate(Screen.StylePost.build(id)) },
            onOpenUser = { uid -> navController.openStyleUser(uid) },
        )
    }
    // ★ 12-05 상대 스타일 페이지 — 작성자 줄·카드 작성자·댓글 작성자·공유 링크 /style/u/:id.
    composable(Screen.StyleUser.route, arguments = listOf(navArgument(Screen.StyleUser.ARG_ID) { type = NavType.StringType })) {
        com.muyeon.app.ui.style.StyleUserScreen(
            onBack = { navController.popBackStack() },
            onLogin = { uid -> onLogin("/style/u/$uid") },
            onOpenPost = { id -> navController.navigate(Screen.StylePost.build(id)) },
            onOpenUrl = { url, postId, tagId -> navController.navigate(Screen.InAppBrowser.build(url, postId, tagId)) },
        )
    }
    composable(
        Screen.StyleWrite.route,
        arguments = listOf(navArgument(Screen.StyleWrite.ARG_EDIT) { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        val editId = e.arguments?.getString(Screen.StyleWrite.ARG_EDIT)?.toLongOrNull()
        com.muyeon.app.ui.style.StyleWriteScreen(
            editId = editId,
            onBack = { navController.popBackStack() },
            onDone = { id ->
                // 고치기 — 상세로 돌아간다(결과 키로 다시 읽는다). 새 글 — 글쓰기를 기록에서 빼고 새 글 상세로.
                if (editId != null) navController.popBackStack()
                else navController.navigate(Screen.StylePost.build(id)) { popUpTo(Screen.StyleWrite.route) { inclusive = true } }
            },
        )
    }
    composable(
        Screen.StyleInsights.route,
        arguments = listOf(navArgument(Screen.StyleInsights.ARG_ID) { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        val id = e.arguments?.getString(Screen.StyleInsights.ARG_ID)?.toLongOrNull()
        com.muyeon.app.ui.style.StyleInsightsScreen(
            postId = id,
            onBack = { navController.popBackStack() },
            onOpenPost = { pid -> navController.navigate(Screen.StyleInsights.build(pid)) },
        )
    }
    composable(Screen.MyStyle.route) {
        com.muyeon.app.ui.style.MyStyleScreen(
            onBack = { navController.popBackStack() },
            onOpenPost = { id -> navController.navigate(Screen.StylePost.build(id)) },
            onAllInsights = { navController.navigate(Screen.StyleInsights.build(null)) },
            onWrite = { if (isLoggedIn()) navController.navigate(Screen.StyleWrite.build()) else onLogin(WebPaths.STYLE_WRITE) },
        )
    }
    composable(Screen.InAppBrowser.route, arguments = inAppBrowserArgs()) { e ->
        val url = e.arguments?.getString(Screen.InAppBrowser.ARG_URL).orEmpty()
        val postId = e.arguments?.getString(Screen.InAppBrowser.ARG_POST_ID)?.toLongOrNull()
        val tagId = e.arguments?.getString(Screen.InAppBrowser.ARG_TAG_ID)?.toLongOrNull()
        com.muyeon.app.ui.browser.InAppBrowserScreen(
            url = url, onClose = { navController.popBackStack() },
            postId = postId, tagId = tagId,
            onLogin = { postId?.let { onLogin("/style/post/$it") } },
        )
    }
}

/**
 * ★ 12-05 상대 스타일 페이지 열기 — PACERA iOS 이동 규칙:
 *   같은 사람 페이지가 이미 쌓여 있으면 새로 쌓지 않고 그 자리까지 뒤로 간다(A 페이지 → 상세 → A 이름 → 처음 A).
 *   빠르게 두 번 눌러도 첫 번째에서 이미 맨 위가 그 페이지라 두 번째는 아무 일도 하지 않는다.
 */
internal fun NavHostController.openStyleUser(userId: Long) {
    val route = Screen.StyleUser.build(userId)
    // getBackStackEntry·popBackStack(채워진 경로)은 navigation 2.7 부터 인자까지 맞춰 찾는다 — 같은 경로의 다른 사람은 건너뛴다.
    val stacked = runCatching { getBackStackEntry(route) }.isSuccess
    if (!stacked) { navigate(route); return }
    if (currentBackStackEntry?.arguments?.getString(Screen.StyleUser.ARG_ID) == userId.toString() &&
        currentBackStackEntry?.destination?.route == Screen.StyleUser.route) return // 이미 맨 위(연타)
    popBackStack(route, inclusive = false)
}

/** 앱 안 이동 공용 — 상대 스타일 페이지 경로면 [openStyleUser], 아니면 그대로 navigate. */
internal fun NavHostController.navigateRoute(route: String) {
    Screen.StyleUser.parse(route)?.let { openStyleUser(it); return }
    navigate(route)
}

/** ★ 12-05 앱 안 브라우저 경로 인자 — url 은 꼭, postId·tagId 는 선택(ChatActivity 링크 카드도 같은 경로). */
internal fun inAppBrowserArgs() = listOf(
    navArgument(Screen.InAppBrowser.ARG_URL) { type = NavType.StringType },
    navArgument(Screen.InAppBrowser.ARG_POST_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
    navArgument(Screen.InAppBrowser.ARG_TAG_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
)
