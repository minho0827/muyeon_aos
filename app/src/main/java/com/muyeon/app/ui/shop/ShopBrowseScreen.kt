package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.navigation.Screen
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopBrandTabKind
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-06 카테고리 | 브랜드 화면(스타일 탭 위 바 [카테고리] 아이콘으로 push).
 *   위 글자 탭 두 개와 아래 페이저 — 누르기·밀기 둘 다로 넘어간다.
 *   카테고리: 왼쪽 레일 + 오른쪽 페이지(끝에서 당겨 다음·이전). 브랜드: 원형 칩 · 검색 · 색인 · 브랜드 줄.
 */
@Composable
fun ShopBrowseScreen(
    initialTab: String?,
    actions: ShopActions,
    vm: ShopBrowseViewModel = koinViewModel(),
    brandVm: ShopBrandTabViewModel = koinViewModel(),
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val brand by brandVm.state.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    val scope = rememberCoroutineScope()
    val startBrand = initialTab == Screen.ShopBrowse.TAB_BRAND || initialTab == Screen.ShopBrowse.TAB_SAVED
    val pager = rememberPagerState(initialPage = if (startBrand) 1 else 0) { 2 }

    // 링크로 관심 브랜드 칩을 바로 열었을 때 — 처음 한 번만.
    var appliedInitial by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!appliedInitial && initialTab == Screen.ShopBrowse.TAB_SAVED) brandVm.selectTab(ShopBrandTabKind.SAVED)
        appliedInitial = true
    }
    // 알림 [보러가기](다른 화면에서) — 브랜드 탭 · 관심 브랜드 칩으로.
    actions.entry?.savedStateHandle?.let { handle ->
        LaunchedEffect(handle) {
            handle.getStateFlow<Long?>(ShopBrowseKeys.OPEN_SAVED, null).collect { v ->
                if (v != null) {
                    handle[ShopBrowseKeys.OPEN_SAVED] = null
                    pager.animateScrollToPage(1)
                    brandVm.selectTab(ShopBrandTabKind.SAVED)
                }
            }
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { if (it == 1) brandVm.start() }
    }
    ShopResultEffect(actions.entry) { c -> vm.applyChange(c); brandVm.applyChange(c) }

    val goSavedBrands: () -> Unit = {
        scope.launch { pager.animateScrollToPage(1) }
        brandVm.selectTab(ShopBrandTabKind.SAVED)
    }
    val catToast = shopToastData(ui.toast, goSavedBrands) { guard(actions.openSavedProducts) }
    val brandToast = shopToastData(brand.toast, goSavedBrands) { guard(actions.openSavedProducts) }
    // 두 탭의 알림 중 방금 온 것 하나만(번호가 겹치지 않게 홀짝으로 나눈다).
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    LaunchedEffect(catToast?.seq) { catToast?.let { toast = it.copy(seq = it.seq * 2) } }
    LaunchedEffect(brandToast?.seq) { brandToast?.let { toast = it.copy(seq = it.seq * 2 + 1) } }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            ShopTopBar(
                onBack = actions.back,
                center = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TopTab(stringResource(R.string.shop_tab_category), pager.currentPage == 0, "shop.top.category") { scope.launch { pager.animateScrollToPage(0) } }
                        TopTab(stringResource(R.string.shop_tab_brand), pager.currentPage == 1, "shop.top.brand") { scope.launch { pager.animateScrollToPage(1) } }
                    }
                },
                right = {
                    ShopIconButton(stringResource(R.string.shop_saved_entry), { if (vm.loggedIn) guard(actions.openSavedProducts) else actions.login() }, tag = "shop.top.saved") {
                        Icon(painterResource(R.drawable.ic_shop_bookmark), null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                    }
                },
            )
            HorizontalPager(pager, modifier = Modifier.weight(1f), key = { it }, beyondViewportPageCount = 1) { page ->
                if (page == 0) ShopCategoryTab(ui, vm, actions, guard)
                else ShopBrandTabHost(brand, brandVm, actions, guard)
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun TopTab(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        text,
        style = AppTypography.Section16.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
        color = if (on) AppColors.TextHead else AppColors.TextHint,
        maxLines = 1,
        modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).clickable(onClick = onClick)
            .semantics { selected = on; role = Role.Tab }.testTag(tag).padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** 카테고리 탭의 4상태 — 레일 목록을 받는 중 · 내용(레일 + 페이지) · 빈 화면 · 오류. */
@Composable
private fun ShopCategoryTab(ui: ShopBrowseUi, vm: ShopBrowseViewModel, actions: ShopActions, guard: (() -> Unit) -> Unit) {
    when (val s = ui.categories) {
        ShopUiState.Loading -> ShopCategoryTabSkeleton()
        is ShopUiState.Content -> ShopCategoryTabContent(ui, vm, actions, guard)
        ShopUiState.Empty -> ShopEmpty(stringResource(R.string.shop_empty_products))
        is ShopUiState.Error -> ShopError(s.message, onRetry = { vm.loadCategories() })
    }
}

@Composable
private fun ShopCategoryTabContent(ui: ShopBrowseUi, vm: ShopBrowseViewModel, actions: ShopActions, guard: (() -> Unit) -> Unit) {
    val pageActions = remember(vm, actions) {
        ShopCategoryPageActions(
            onSeeAll = { c -> guard { actions.openProducts(c.id, null, c.name) } },
            onChild = { p, c -> guard { actions.openProducts(p.id, c.id, p.name) } },
            onBrand = { b -> guard { actions.openBrand(b.id, "category") } },
            onProduct = { p -> guard { actions.openProductCard(p, "category") } },
            onScrap = { p -> if (!vm.toggleScrap(p)) actions.login() },
            onRetry = { c -> vm.loadHome(c.id, force = true) },
            onPrev = vm::prev,
            onNext = vm::next,
        )
    }
    Row(Modifier.fillMaxSize()) {
        ShopCategoryRail(ui.categoryList, ui.selected, onSelect = { vm.select(it) })
        ShopCategoryPages(ui, pageActions, Modifier.weight(1f))
    }
}

@Composable
private fun ShopCategoryTabSkeleton() {
    Row(Modifier.fillMaxSize().testTag("shop.category.loading")) {
        Column(
            Modifier.width(RailWidth).fillMaxHeight().background(AppColors.SurfaceMuted).padding(top = 16.dp, start = 14.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            repeat(10) { ShopBar(40.dp, 12.dp) }
        }
        ShopProductGridSkeleton(Modifier.weight(1f), columns = 3)
    }
}

/** 브랜드 탭 묶음 — 동작을 ViewModel 에 잇는다. */
@Composable
private fun ShopBrandTabHost(ui: ShopBrandTabUi, vm: ShopBrandTabViewModel, actions: ShopActions, guard: (() -> Unit) -> Unit) {
    val tabActions = remember(vm, actions) {
        ShopBrandTabActions(
            onTab = vm::selectTab,
            onInput = vm::onInput,
            onLetter = vm::jumpTo,
            onSwapLang = vm::swapLang,
            onRefresh = { vm.reload(pull = true) },
            onRetry = { vm.reload() },
            onVisible = vm::onVisible,
            onTopRow = vm::onTopRow,
            // 검색어가 있으면 '검색해서 눌렀다'
            onOpen = { b -> guard { actions.openBrand(b.id, if (vm.state.value.input.isBlank()) "brand_list" else "search") } },
            onScrap = { b -> if (!vm.toggleScrap(b)) actions.login() },
            onLogin = actions.login,
        )
    }
    ShopBrandTab(ui, tabActions)
}
