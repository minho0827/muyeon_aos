package com.muyeon.app.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavController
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
    ) { e ->
        com.muyeon.app.ui.style.StylePostScreen(
            onBack = navController.backFrom(e),
            onLogin = { id -> onLogin("/style/post/$id") },
            onEdit = { id -> navController.navigateOnce(Screen.StyleWrite.build(id)) },
            onInsights = { id -> navController.navigateOnce(Screen.StyleInsights.build(id)) },
            onOpenUrl = { url, postId, tagId -> navController.navigateOnce(Screen.InAppBrowser.build(url, postId, tagId)) },
            onOpenPost = { id -> navController.navigateOnce(Screen.StylePost.build(id)) },
            onOpenUser = { uid -> navController.openStyleUser(uid) },
        )
    }
    // ★ 12-05 상대 스타일 페이지 — 작성자 줄·카드 작성자·댓글 작성자·공유 링크 /style/u/:id.
    composable(Screen.StyleUser.route, arguments = listOf(navArgument(Screen.StyleUser.ARG_ID) { type = NavType.StringType })) { e ->
        com.muyeon.app.ui.style.StyleUserScreen(
            onBack = navController.backFrom(e),
            onLogin = { uid -> onLogin("/style/u/$uid") },
            onOpenPost = { id -> navController.navigateOnce(Screen.StylePost.build(id)) },
            onOpenUrl = { url, postId, tagId -> navController.navigateOnce(Screen.InAppBrowser.build(url, postId, tagId)) },
        )
    }
    // ★ 12-06 올리기 흐름 — 아래에서 올라오고(0.3초) 닫히면 아래로 내려간다(0.4초, 참고 영상 96초).
    composable(
        Screen.StyleWrite.route,
        arguments = listOf(
            navArgument(Screen.StyleWrite.ARG_EDIT) { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument(Screen.StyleWrite.ARG_RESUME) { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument(Screen.StyleWrite.ARG_SECTION) { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
        enterTransition = { androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(300)) { it } },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) },
        popExitTransition = { androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(400)) { it } },
    ) { e ->
        val editId = e.arguments?.getString(Screen.StyleWrite.ARG_EDIT)?.toLongOrNull()
        val resume = e.arguments?.getString(Screen.StyleWrite.ARG_RESUME) == "true"
        val back = navController.backFrom(e)
        com.muyeon.app.ui.style.StyleWriteScreen(
            editId = editId,
            resume = resume,
            section = e.arguments?.getString(Screen.StyleWrite.ARG_SECTION),
            onBack = back,
            // 고치기 — 상세로 돌아간다(결과 키로 다시 읽는다).
            onDone = { back() },
            // 새 글 [등록] — 흐름을 닫고 스타일 탭(맨 위 띠가 올린다).
            onPosted = back,
        )
    }
    composable(
        Screen.StyleInsights.route,
        arguments = listOf(navArgument(Screen.StyleInsights.ARG_ID) { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        val id = e.arguments?.getString(Screen.StyleInsights.ARG_ID)?.toLongOrNull()
        com.muyeon.app.ui.style.StyleInsightsScreen(
            postId = id,
            onBack = navController.backFrom(e),
            onOpenPost = { pid -> navController.navigateOnce(Screen.StyleInsights.build(pid)) },
        )
    }
    composable(Screen.MyStyle.route) { e ->
        com.muyeon.app.ui.style.MyStyleScreen(
            onBack = navController.backFrom(e),
            onOpenPost = { id -> navController.navigateOnce(Screen.StylePost.build(id)) },
            onAllInsights = { navController.navigateOnce(Screen.StyleInsights.build(null)) },
            onWrite = { if (isLoggedIn()) navController.navigateOnce(Screen.StyleWrite.build()) else onLogin(WebPaths.STYLE_WRITE) },
        )
    }
    composable(Screen.InAppBrowser.route, arguments = inAppBrowserArgs()) { e ->
        val url = e.arguments?.getString(Screen.InAppBrowser.ARG_URL).orEmpty()
        val postId = e.arguments?.getString(Screen.InAppBrowser.ARG_POST_ID)?.toLongOrNull()
        val tagId = e.arguments?.getString(Screen.InAppBrowser.ARG_TAG_ID)?.toLongOrNull()
        com.muyeon.app.ui.browser.InAppBrowserScreen(
            url = url, onClose = navController.backFrom(e),
            postId = postId, tagId = tagId, brand = e.arguments?.getString(Screen.InAppBrowser.ARG_BRAND),
            notice = e.arguments?.getString(Screen.InAppBrowser.ARG_NOTICE),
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
    navigateOnce(route)
}

/** 같은 화면(같은 인자 — 물음표 뒤 값까지)이 이미 맨 위면 다시 쌓지 않는다 — 빠르게 두 번 눌러도 하나만. */
internal fun NavController.navigateOnce(route: String) {
    val top = currentBackStackEntry
    fun arg(name: String) = top?.arguments?.get(name)?.toString()
    val pattern = top?.destination?.route.orEmpty()
    val path = pattern.substringBefore('?').split('/').joinToString("/") { if (it.startsWith("{")) arg(it.trim('{', '}')).orEmpty() else it }
    fun query(q: String) = q.substringAfter('?', "").split('&').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
    val asked = query(route).mapValues { android.net.Uri.decode(it.value) }
    val sameQuery = query(pattern).keys.all { k -> arg(k).let { it == asked[k] || asked[k] == null && it.isNullOrEmpty() } }
    if (path != route.substringBefore('?') || !sameQuery) navigate(route)
}

/** 뒤로 — 이 화면이 맨 위일 때만. 닫히는 동안 한 번 더 누르면 아래 화면까지 빠져 빈 화면이 되던 것을 막는다. */
internal fun NavController.backFrom(entry: androidx.navigation.NavBackStackEntry, onEmpty: () -> Unit = {}): () -> Unit = {
    if (currentBackStackEntry == entry && !popBackStack()) onEmpty()
}

/** ★ 12-05 앱 안 브라우저 경로 인자 — url 은 꼭, postId·tagId 는 선택(ChatActivity 링크 카드도 같은 경로). */
internal fun inAppBrowserArgs() = listOf(
    navArgument(Screen.InAppBrowser.ARG_URL) { type = NavType.StringType },
    navArgument(Screen.InAppBrowser.ARG_POST_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
    navArgument(Screen.InAppBrowser.ARG_TAG_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
    navArgument(Screen.InAppBrowser.ARG_BRAND) { type = NavType.StringType; nullable = true; defaultValue = null },
    navArgument(Screen.InAppBrowser.ARG_NOTICE) { type = NavType.StringType; nullable = true; defaultValue = null },
)
