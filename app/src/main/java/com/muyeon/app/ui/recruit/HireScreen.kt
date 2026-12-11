package com.muyeon.app.ui.recruit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.lifecycle.ForegroundEffect
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.TopBarIconButton
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.main.TabSelectedEffect
import com.muyeon.app.ui.quote.RegionPickerSheet
import com.muyeon.app.ui.recruit.components.HireFilterSheet
import com.muyeon.app.ui.recruit.components.JobListPage
import com.muyeon.app.ui.recruit.components.RecruitCategoryRail
import com.muyeon.app.ui.recruit.components.RecruitConditionBar
import com.muyeon.app.ui.shop.rememberShopGuard
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.recruit.RecruitRegion
import org.koin.androidx.compose.koinViewModel

/** ★ 12-11 채용 탭 — 위 바 · 조건 줄 · (왼쪽 카테고리 메뉴) · 카테고리별 공고 장. 메뉴를 열면 목록이 오른쪽으로 밀린다. */
@Composable
fun HireScreen(actions: RecruitActions, vm: HireViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    RecruitEventsEffect(vm.events, actions)
    LifecycleResumeEffect(Unit) { vm.onReturn(); onPauseOrDispose { } }
    TabSelectedEffect(MainTab.JOBS) { vm.onTabSelected() }
    ForegroundEffect { vm.onResume() }
    val guard = rememberShopGuard()
    var filterSheet by rememberSaveable { mutableStateOf(false) }
    var regionSheet by rememberSaveable { mutableStateOf(false) }
    val pager = rememberCategoryPager(s, vm::select)
    val shown = s.codes.getOrNull(pager.targetPage)

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        MainTopBar(stringResource(R.string.tab_recruit), chat = true) {
            TopBarIconButton(R.drawable.ic_web_filter, stringResource(R.string.recruit_filter), onClick = { filterSheet = true })
        }
        RecruitConditionBar(
            category = s.categories.firstOrNull { it.code == shown }?.name,
            region = s.region?.name, railOpen = s.railOpen, grid = s.grid,
            onRail = { vm.setRail(!s.railOpen) }, onRegion = { regionSheet = true }, onGrid = vm::setGrid,
        )
        if (s.filter.isActive) FilterOnLabel()
        Row(Modifier.weight(1f)) {
            AnimatedVisibility(s.railOpen, enter = expandHorizontally(), exit = shrinkHorizontally()) {
                RecruitCategoryRail(
                    names = listOf(stringResource(R.string.common_all)) + s.categories.map { it.name },
                    selected = pager.targetPage, onSelect = { i -> vm.select(s.codes.getOrNull(i)) },
                )
            }
            HorizontalPager(pager, Modifier.weight(1f), key = { i -> s.codes.getOrNull(i) ?: ALL_KEY }) { i ->
                val code = s.codes.getOrNull(i)
                JobListPage(
                    s, code, isCurrent = i == pager.currentPage, vm = vm,
                    onOpen = { id -> guard { actions.openPath("/jobs/$id") } },
                )
            }
        }
    }
    if (filterSheet) HireFilterSheet(s.filter, onApply = { filterSheet = false; vm.applyFilter(it) }, onDismiss = { filterSheet = false })
    if (regionSheet) RegionPickerSheet(
        token = vm.token, title = stringResource(R.string.recruit_region_pick), allowSidoAll = true,
        onPick = { name, code -> vm.setRegion(code?.let { RecruitRegion(it, name) }) },
        allLabel = stringResource(R.string.recruit_region_all), onPickAll = { vm.setRegion(null) },
        onDismiss = { regionSheet = false },
    )
}

/** 고른 카테고리 ↔ 장 위치를 늘 같게 — 메뉴에서 고르면 그 장으로, 밀면 메뉴가 따라온다. */
@Composable
private fun rememberCategoryPager(s: HireUiState, onSettled: (String?) -> Unit): PagerState {
    val codes = s.codes
    val pager = rememberPagerState(initialPage = codes.indexOf(s.selected).coerceAtLeast(0)) { codes.size }
    val latest by rememberUpdatedState(codes)
    val settled by rememberUpdatedState(onSettled)
    LaunchedEffect(s.selected, codes) {
        val i = codes.indexOf(s.selected)
        if (i >= 0 && i != pager.targetPage) pager.animateScrollToPage(i)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { i -> if (i in latest.indices && !pager.isScrollInProgress) settled(latest[i]) }
    }
    return pager
}

@Composable
private fun FilterOnLabel() = Text(
    stringResource(R.string.recruit_filter_on), style = AppTypography.Caption12, color = AppColors.Primary,
    modifier = Modifier.padding(start = Dimensions.spacingL, bottom = Dimensions.spacingS),
)

private const val ALL_KEY = "ALL"
