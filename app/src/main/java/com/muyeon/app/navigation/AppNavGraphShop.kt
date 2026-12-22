package com.muyeon.app.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.muyeon.app.ui.shop.ShopActions
import com.muyeon.app.ui.shop.ShopScrapChange

/**
 * ★ 2026-12-06 쇼핑 카테고리 · 브랜드 화면 — 카테고리|브랜드 · 상품 목록 · 브랜드 상세 · 상품 상세. AppNavHost 가 한 줄로 붙인다.
 *   상세에서 관심이 바뀌면 앞 화면의 SavedStateHandle([ShopScrapChange.KEY])에 남기고, 앞 화면은 그 줄만 고친다.
 */
internal fun NavGraphBuilder.shopGraph(
    navController: NavHostController,
    onLogin: (String) -> Unit,
    onOpenPath: (String) -> Unit,
) {
    fun actions(entry: NavBackStackEntry, loginPath: String) = ShopActions(
        back = { navController.popBackStack() },
        login = { onLogin(loginPath) },
        openProducts = { cat, sub, title -> navController.navigate(Screen.ShopProducts.build(cat, sub, title)) },
        openBrand = { id, from -> navController.navigate(Screen.ShopBrand.build(id, from)) },
        openProduct = { id, from -> navController.navigate(Screen.ShopProduct.build(id, from)) },
        openUrl = { url -> navController.navigate(Screen.InAppBrowser.build(url)) },
        openUrlWithNotice = { url, notice -> navController.navigate(Screen.InAppBrowser.build(url, notice = notice)) },
        openMall = { url, brand -> navController.navigate(Screen.InAppBrowser.build(url, brand = brand)) },
        openSavedBrands = { navController.openShopSavedBrands() },
        openSavedProducts = { navController.navigate(Screen.Likes.route) },
        openPath = onOpenPath,
        sendResult = { change -> navController.previousBackStackEntry?.savedStateHandle?.set(ShopScrapChange.KEY, change.encode()) },
        entry = entry,
        openManage = { brand -> navController.navigate(Screen.ShopManageList.build(brand)) },
    )

    composable(
        Screen.ShopBrowse.route,
        arguments = listOf(navArgument(Screen.ShopBrowse.ARG_TAB) { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        com.muyeon.app.ui.shop.ShopBrowseScreen(
            initialTab = e.arguments?.getString(Screen.ShopBrowse.ARG_TAB),
            actions = actions(e, "/style/shop"),
        )
    }
    composable(
        Screen.ShopProducts.route,
        arguments = listOf(
            navArgument(com.muyeon.app.ui.shop.ShopProductListViewModel.ARG_CATEGORY) { type = NavType.StringType },
            navArgument(com.muyeon.app.ui.shop.ShopProductListViewModel.ARG_SUB) { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument(com.muyeon.app.ui.shop.ShopProductListViewModel.ARG_TITLE) { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { e ->
        val cat = e.arguments?.getString(com.muyeon.app.ui.shop.ShopProductListViewModel.ARG_CATEGORY)
        com.muyeon.app.ui.shop.ShopProductListScreen(actions = actions(e, "/style/shop/category/$cat/products"))
    }
    composable(
        Screen.ShopBrand.route,
        arguments = listOf(
            navArgument("id") { type = NavType.StringType },
            navArgument("from") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { e ->
        val id = e.arguments?.getString("id")
        com.muyeon.app.ui.shop.ShopBrandDetailScreen(actions = actions(e, "/style/shop/brand/$id"))
    }
    composable(
        Screen.ShopProduct.route,
        arguments = listOf(
            navArgument("id") { type = NavType.StringType },
            navArgument("from") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { e ->
        val id = e.arguments?.getString("id")
        com.muyeon.app.ui.shop.ShopProductDetailScreen(actions = actions(e, "/style/shop/product/$id"))
    }

    // ★ 12-06 내 브랜드 상품 관리 — 수정 화면은 결과를 앞 화면(목록) SavedStateHandle 에 남긴다.
    fun manageActions(entry: NavBackStackEntry) = com.muyeon.app.ui.shop.manage.ShopManageActions(
        back = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
        openEdit = { brand, product -> navController.navigate(Screen.ShopManageEdit.build(brand, product)) },
        sendResult = { r -> navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.shop.manage.ShopManageResult.KEY, r.encode()) },
        entry = entry,
        openBrandProfile = { brand -> navController.navigate(Screen.ShopBrandProfile.build(brand)) },
        sendBrandProfileChanged = { brand -> navController.previousBackStackEntry?.savedStateHandle?.set(com.muyeon.app.ui.shop.manage.ShopBrandProfileResult.KEY, brand.toString()) },
    )
    composable(
        Screen.ShopManageList.route,
        arguments = listOf(navArgument(com.muyeon.app.ui.shop.manage.ShopManageListViewModel.ARG_BRAND) { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e -> com.muyeon.app.ui.shop.manage.ShopManageListScreen(actions = manageActions(e)) }
    composable(
        Screen.ShopManageEdit.route,
        arguments = listOf(
            navArgument(com.muyeon.app.ui.shop.manage.ShopManageEditViewModel.ARG_BRAND) { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument(com.muyeon.app.ui.shop.manage.ShopManageEditViewModel.ARG_PRODUCT) { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { e -> com.muyeon.app.ui.shop.manage.ShopManageEditScreen(actions = manageActions(e)) }
    // ★ 12-07 내 브랜드 정보 — 저장하면 앞 화면(관리 목록) SavedStateHandle 에 바뀐 브랜드 id 를 남긴다.
    composable(
        Screen.ShopBrandProfile.route,
        arguments = listOf(navArgument(com.muyeon.app.ui.shop.manage.ShopBrandProfileViewModel.ARG_BRAND) { type = NavType.StringType }),
    ) { e -> com.muyeon.app.ui.shop.manage.ShopBrandProfileScreen(actions = manageActions(e)) }
}

/**
 * 알림 [보러가기](관심 브랜드) — 카테고리|브랜드 화면이 기록에 있으면 그 화면으로 돌아가 관심 브랜드 칩을 켜고,
 *   없으면 브랜드 탭 관심 칩으로 새로 연다.
 */
internal fun NavHostController.openShopSavedBrands() {
    val browse = runCatching { getBackStackEntry(Screen.ShopBrowse.route) }.getOrNull()
    if (browse != null) {
        browse.savedStateHandle[com.muyeon.app.ui.shop.ShopBrowseKeys.OPEN_SAVED] = System.nanoTime()
        popBackStack(Screen.ShopBrowse.route, inclusive = false)
    } else {
        navigate(Screen.ShopBrowse.build(Screen.ShopBrowse.TAB_SAVED))
    }
}
