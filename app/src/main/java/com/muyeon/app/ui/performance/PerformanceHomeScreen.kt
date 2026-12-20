package com.muyeon.app.ui.performance


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.BrandSearchBar
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.performance.components.PerfCastingHeader
import com.muyeon.app.ui.performance.components.PerfCastingItem
import com.muyeon.app.ui.performance.components.PerfCastingMode
import com.muyeon.app.ui.performance.components.PerformanceDetailChips
import com.muyeon.app.ui.performance.components.PerformanceListEffects
import com.muyeon.app.ui.performance.components.performanceRows
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-11-09 공연·캐스팅 통합 탭 — 공연 칸.
 *   검색창 위 바 · [공연][캐스팅] | 장르 줄 · 세부 칩 · 목록. ★ 11-10 [전체]도 다른 장르처럼 목록만('지금 공연 중' 줄 뺌, 사용자 결정).
 *
 * @param onSearch 위 검색창 — 검색 화면(공연 탭으로)
 * @param onMode [캐스팅] 알약
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceHomeScreen(
    onSearch: () -> Unit,
    onMode: (PerfCastingMode) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onLogin: () -> Unit,
    viewModel: PerformanceListViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val allLabel = stringResource(R.string.common_all)
    com.muyeon.app.ui.main.TabSelectedEffect(com.muyeon.app.ui.main.MainTab.PERFORMANCE) { viewModel.onTabSelected() }
    PerformanceListEffects(viewModel, listState, canLoadMore = state.cursor.canAutoLoad && !state.isLoadingMore, onLogin = onLogin)
    // 장르·세부 칩을 바꾸면 새 목록 맨 위부터(11-10). 다른 화면에서 돌아올 때는 보던 자리 그대로.
    com.muyeon.app.ui.common.OnValueChanged(listOf(state.genre, state.detail.key, state.range)) { listState.scrollToItem(0) }
    var dateSheet by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var regionSheet by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        BrandSearchBar(onClick = onSearch)
        PerfCastingHeader(
            mode = PerfCastingMode.PERFORMANCE,
            onMode = onMode,
            items = viewModel.genreOptions.map { PerfCastingItem(it, if (it == PerformanceListViewModel.ALL) allLabel else it) },
            selected = state.genre,
            onSelect = viewModel::selectGenre,
        )
        // ★ 2026-12-19 날짜 · 지역 거르기 줄 + "공연 n개".
        com.muyeon.app.ui.performance.components.PerformanceRangeRow(
            range = state.range,
            onChange = viewModel::setRange,
            onQuick = viewModel::toggleQuick,
            onOpenDate = { dateSheet = true },
            onOpenRegion = { viewModel.loadRegions(); regionSheet = true },
        )
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = tabBarBottomPadding())) {
                // ★ 12-20 "공연 n개" — 거르기를 켰을 때만 목록 맨 위 한 줄(빈 자리 미리 잡지 않음 · 목록과 함께 바뀜).
                if (!state.range.isEmpty && !state.isInitialLoading) {
                    item(key = "range.count") {
                        val count = state.total ?: state.items.size.takeIf { !state.cursor.hasMore }
                        androidx.compose.material3.Text(
                            if (count != null) "공연 ${count}개" else "공연 ${state.items.size}개 이상",
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = com.muyeon.app.theme.customFontFamily, fontSize = 12.5.sp, color = androidx.compose.ui.graphics.Color(0xFF9C8E84),
                            ),
                            modifier = Modifier.padding(start = 20.dp, bottom = 4.dp).testTag("perf.range.count"),
                        )
                    }
                }
                // 장르는 위 줄 — 세부 분류·태그(전막 발레·축제 등)만 칩 한 줄로.
                if (state.detailOptions.size > 1) {
                    item(key = "chips.detail") { PerformanceDetailChips(state.detailOptions, state.detail, viewModel::selectDetail) }
                }
                performanceRows(state, viewModel, onOpenDetail)
            }
        }
    }
    if (dateSheet) com.muyeon.app.ui.performance.components.PerformanceDateSheet(
        range = state.range,
        onApply = { f, t -> dateSheet = false; viewModel.setRange(state.range.copy(quick = null, from = f, to = t)) },
        onDismiss = { dateSheet = false },
    )
    if (regionSheet) com.muyeon.app.ui.performance.components.PerformanceRegionSheet(
        regions = state.regions, regionsLoaded = state.regionsLoaded, range = state.range,
        onApply = { r, g -> regionSheet = false; viewModel.setRange(state.range.copy(sido = r?.sido, sidoName = r?.name, gu = g)) },
        onDismiss = { regionSheet = false },
    )
}
