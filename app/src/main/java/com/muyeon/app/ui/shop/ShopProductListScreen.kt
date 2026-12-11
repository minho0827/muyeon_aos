package com.muyeon.app.ui.shop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** 필터 두 줄이 접히고 펴지는 시간(영상 75~77초). */
internal const val FILTER_COLLAPSE_MS = 200

/**
 * ★ 2026-12-06 상품 목록(영상 36~81초) — 위 바 [←] 카테고리명 ▾ · 하위 카테고리 탭(늘 고정, 끝 ▾ 펼침 판) ·
 *   필터 칩 줄 + 체크 줄(아래로 스크롤하면 0.2초에 접히고 위로 스크롤하면 펴짐) · 2열 상품.
 *   하위 탭은 누르기·밀기 둘 다로 넘어가고, 칸마다 목록·스크롤 자리를 따로 쥔다.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ShopProductListScreen(actions: ShopActions, vm: ShopProductListViewModel = koinViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val pages by vm.lists.pages.collectAsStateWithLifecycle()
    val sheet by vm.filter.sheet.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    val scope = rememberCoroutineScope()
    ShopResultEffect(actions.entry) { vm.applyChange(it) }

    val keys = ui.subKeys
    val labels = listOf(stringResource(R.string.shop_sub_all)) + ui.subs.map { it.name }
    val selectedIndex = keys.indexOf(ui.sub).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = selectedIndex) { keys.size }
    // 탭을 누르거나 판에서 고르면 그 칸으로, 밀어서 넘기면 고른 칸을 바꾼다.
    //   하위 목록을 받기 전(칸 1개)에는 밀기를 고른 칸으로 보지 않는다 — 링크로 연 2단(sub)이 '전체'로 덮이지 않게.
    var synced by remember { mutableStateOf(false) }
    LaunchedEffect(selectedIndex, keys.size) {
        if (keys.size <= 1) return@LaunchedEffect
        if (pager.currentPage != selectedIndex && selectedIndex < keys.size) pager.scrollToPage(selectedIndex)
        synced = true
    }
    LaunchedEffect(pager, keys) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { p -> if (synced) keys.getOrNull(p)?.let { vm.selectSub(it) } }
    }

    var collapsed by rememberSaveable { mutableStateOf(false) }
    val collapse = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < -4f) collapsed = true else if (available.y > 4f) collapsed = false
                }
                return Offset.Zero
            }
        }
    }
    val toast = shopToastData(ui.toast, onGoBrands = { guard(actions.openSavedBrands) }, onGoProducts = { guard(actions.openSavedProducts) })

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            ShopTopBar(
                onBack = actions.back,
                center = {
                    Row(
                        Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.setSubPanel(!ui.subPanelOpen) }.padding(horizontal = 8.dp, vertical = 6.dp).testTag("shop.list.title"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextEllipsis(ui.title, AppTypography.Section16, AppColors.TextHead, modifier = Modifier.weight(1f, fill = false))
                        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHead, modifier = Modifier.size(14.dp).rotate(if (ui.subPanelOpen) 180f else 0f))
                    }
                },
                right = {
                    ShopIconButton(stringResource(R.string.shop_saved_entry), { if (vm.loggedIn) guard(actions.openSavedProducts) else actions.login() }) {
                        Icon(painterResource(R.drawable.ic_shop_bookmark), null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                    }
                },
            )
            ShopSubCategoryBar(labels, selectedIndex, ui.subPanelOpen, onSelect = { i -> keys.getOrNull(i)?.let(vm::selectSub); scope.launch { pager.animateScrollToPage(i) } }, onTogglePanel = { vm.setSubPanel(!ui.subPanelOpen) })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().nestedScroll(collapse)) {
                    AnimatedVisibility(
                        visible = !collapsed,
                        enter = expandVertically(tween(FILTER_COLLAPSE_MS)),
                        exit = shrinkVertically(tween(FILTER_COLLAPSE_MS)),
                    ) {
                        Column {
                            ShopFilterChipsBar(ui.query, onOpen = vm::openSheet, onReset = vm::resetFilters)
                            ShopCheckRow(ui.query.onSale, ui.query.inStock, sortName(ui.query.sort), vm::toggleOnSale, vm::toggleInStock, onSort = { vm.setSortOpen(true) })
                        }
                    }
                    HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth(), key = { keys.getOrNull(it) ?: it }) { p ->
                        val key = keys.getOrNull(p) ?: ShopProductListUi.ALL
                        LaunchedEffect(key) { vm.ensure(key) }
                        // 칸마다 스크롤 자리를 따로(상세에서 돌아와도 그대로).
                        val grid = rememberLazyGridState()
                        ScrollTopOnChange(ui.query, grid)
                        val page = pages[key] ?: ShopProductPage()
                        val filtered = ui.query.hasSheetFilters || ui.query.onSale || ui.query.inStock
                        ShopProductGridPage(
                            page = page,
                            state = grid,
                            onRefresh = { vm.refresh(key) },
                            onRetry = { vm.retry(key) },
                            onLoadMore = { vm.loadMore(key) },
                            onOpen = { c -> guard { actions.openProductCard(c, "category") } },
                            onScrap = { c -> if (!vm.toggleScrap(c)) actions.login() },
                            emptyTitle = stringResource(if (filtered) R.string.shop_empty_filtered else R.string.shop_empty_products),
                            emptyButton = if (ui.query.hasSheetFilters) stringResource(R.string.shop_empty_filtered_reset) else null,
                            onEmptyButton = if (ui.query.hasSheetFilters) vm::resetFilters else null,
                            bottomPadding = 96.dp,
                        )
                    }
                }
                if (ui.subPanelOpen) {
                    ShopSubCategoryPanel(labels, selectedIndex, onSelect = { i -> keys.getOrNull(i)?.let(vm::selectSub) }, onDismiss = { vm.setSubPanel(false) })
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    sheet?.let { sh ->
        ShopFilterSheet(
            draft = sh.draft,
            tab = sh.tab,
            options = ui.options,
            count = sh.count,
            actions = remember(vm) {
                ShopFilterSheetActions(
                    onTab = vm::selectSheetTab,
                    onEdit = vm::editDraft,
                    onReset = vm::resetDraft,
                    onApply = vm::applyDraft,
                    onDismiss = vm::closeSheet,
                )
            },
        )
    }
    if (ui.sortOpen) ShopSortSheet(ui.query.sort, onSelect = vm::selectSort, onDismiss = { vm.setSortOpen(false) })
}

