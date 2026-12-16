package com.muyeon.app.ui.points

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.UnderlineTabs
import com.muyeon.app.ui.points.components.PointsBalanceHeader
import com.muyeon.app.ui.points.components.PointsEarnMoreRow
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsGuideTab
import com.muyeon.app.ui.points.components.PointsHistoryTab
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.domain.model.points.PointsSummary
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-08 포인트 화면(PACERA PointsView 배치) — 위 바 · 잔액 머리 · [내역 | 이용 안내] 탭(누르기·가로 밀기 같이 움직임).
 *   잔액 상태로 화면 전체를 고른다: 불러오는 중 / 내용 / 빈 화면(포인트 서비스 준비 중) / 오류+다시 시도.
 *   뒤로(위 바·시스템)는 [onBack] 한 길 — 앞 화면에 '잔액 다시 받기' 결과를 남긴다(AppNavHost).
 */
@Composable
fun PointsScreen(
    onBack: () -> Unit,
    /** ★ 2026-12-08 '포인트 더 모으기' → 혜택(적립이 켜져 있을 때만 줄이 보인다). */
    onBenefits: () -> Unit = {},
    /** 혜택 화면에서 돌아옴 — true 면 다시 받고 [onReturnHandled]. */
    returned: Boolean = false,
    onReturnHandled: () -> Unit = {},
    viewModel: PointsViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    // ★ 2026-12-17 [포인트 구매] — 충전하고 돌아오면 다시 받는다.
    val buy = androidx.activity.compose.rememberLauncherForActivityResult(com.muyeon.app.ui.points.purchase.OpenPurchaseContract()) { charged ->
        if (charged) viewModel.refresh()
    }
    val canBuy = com.muyeon.app.ui.points.purchase.rememberPurchaseVisible()
    LaunchedEffect(returned) {
        if (returned) {
            viewModel.refresh()
            onReturnHandled()
        }
    }
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        MainTopBar(title = stringResource(R.string.points_title), primary = false, onBack = onBack)
        when (val summary = s.summary) {
            PointsUiState.Loading -> PointsLoading()
            is PointsUiState.Content -> PointsContent(s, summary.data, viewModel, onBenefits, onBuy = if (canBuy) ({ buy.launch(Unit) }) else null)
            PointsUiState.Empty -> PointsDisabled(s.refreshing, viewModel::refresh)
            is PointsUiState.Error -> PointsError(stringResource(R.string.points_error), summary.message, viewModel::loadAll)
        }
    }
}

/** 서버 스위치 꺼짐 — '포인트 서비스 준비 중'(당겨서 다시 확인). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PointsDisabled(refreshing: Boolean, onRefresh: () -> Unit) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        PointsEmpty(stringResource(R.string.points_disabled))
    }
}

/** 내용 — 머리는 화면 높이의 40% 안(가로 화면·큰 글자에서 넘치면 머리 안에서 스크롤), 아래는 탭 + 페이지. */
@Composable
private fun PointsContent(s: PointsScreenUi, summary: PointsSummary, vm: PointsViewModel, onBenefits: () -> Unit, onBuy: (() -> Unit)? = null) {
    val tabs = PointsTab.entries
    val pager = rememberPagerState(initialPage = s.tab.ordinal) { tabs.size }
    val onTab by rememberUpdatedState(vm::selectTab)
    // 탭 누름 → 페이지 이동 / 가로 밀기 → 탭 바꿈.
    LaunchedEffect(s.tab) { if (pager.currentPage != s.tab.ordinal) pager.animateScrollToPage(s.tab.ordinal) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onTab(tabs[it]) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val headerMax = maxHeight * HEADER_MAX_RATIO
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.heightIn(max = headerMax).verticalScroll(rememberScrollState())) {
                PointsBalanceHeader(summary)
                // ★ 2026-12-08 적립이 켜져 있을 때만 '포인트 더 모으기 >' → 혜택.
                if (summary.earn) PointsEarnMoreRow(onBenefits)
                onBuy?.let { com.muyeon.app.ui.points.purchase.PurchaseEntryRow(it) }
            }
            UnderlineTabs(
                options = tabs.map { ChipOption(it.name, stringResource(PointsLabels.tab(it))) },
                selected = s.tab.name,
                onSelect = { vm.selectTab(PointsTab.fromName(it)) },
            )
            HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f), key = { tabs[it].name }) { page ->
                when (tabs[page]) {
                    PointsTab.HISTORY -> PointsHistoryTab(
                        filter = s.filter, lists = s.lists, refreshing = s.refreshing,
                        onFilter = vm::selectFilter, onRefresh = vm::refresh, onRetry = vm::retryList, onLoadMore = vm::loadMore,
                    )
                    PointsTab.GUIDE -> PointsGuideTab(rules = s.rules, refreshing = s.refreshing, onRefresh = vm::refresh, onRetry = vm::retryRules)
                }
            }
        }
    }
}

private const val HEADER_MAX_RATIO = 0.4f
