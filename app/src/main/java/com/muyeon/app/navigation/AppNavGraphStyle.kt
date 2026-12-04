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
    composable(Screen.StylePost.route, arguments = listOf(navArgument(Screen.StylePost.ARG_ID) { type = NavType.StringType })) {
        com.muyeon.app.ui.style.StylePostScreen(
            onBack = { navController.popBackStack() },
            onLogin = { id -> onLogin("/style/post/$id") },
            onEdit = { id -> navController.navigate(Screen.StyleWrite.build(id)) },
            onInsights = { id -> navController.navigate(Screen.StyleInsights.build(id)) },
            onOpenUrl = { url -> navController.navigate(Screen.InAppBrowser.build(url)) },
            onOpenPost = { id -> navController.navigate(Screen.StylePost.build(id)) },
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
    composable(Screen.InAppBrowser.route, arguments = listOf(navArgument(Screen.InAppBrowser.ARG_URL) { type = NavType.StringType })) { e ->
        val url = e.arguments?.getString(Screen.InAppBrowser.ARG_URL).orEmpty()
        com.muyeon.app.ui.browser.InAppBrowserScreen(url = url, onClose = { navController.popBackStack() })
    }
}
