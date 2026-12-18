package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.muyeon.app.ui.main.MainTab
import com.muyeon.app.ui.main.TabReselectEffect
import com.muyeon.app.ui.recruit.HireUiState
import com.muyeon.app.ui.recruit.HireViewModel
import com.muyeon.app.ui.recruit.JobListView

/** 카테고리 한 장 — 네 가지 모습(불러오는 중·목록·비어 있음·실패)을 저마다 다른 컴포넌트로. 자리(스크롤)는 장마다 따로 기억한다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobListPage(s: HireUiState, code: String?, isCurrent: Boolean, vm: HireViewModel, onOpen: (Long) -> Unit) {
    val page = s.page(code)
    val grid = rememberSaveable(s.epoch, saver = LazyGridState.Saver) { LazyGridState() }
    LaunchedEffect(code, s.epoch) { vm.ensureLoaded(code) }
    if (isCurrent) TabReselectEffect(MainTab.JOBS) { grid.animateScrollToItem(0) }

    // ★ 12-18 첫 화면 — 목록과 파워 줄을 같이 받은 뒤 한 번에 그린다(줄 때문에 목록이 밀리지 않게). 파워가 1초 넘게 늦으면 목록 먼저.
    var waited by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(POWER_WAIT_MS); waited = true }
    val holdForPower = !s.powerReady && !waited
    PullToRefreshBox(page.refreshing, onRefresh = { vm.refresh(code) }, modifier = Modifier.fillMaxSize()) {
        when (val view = page.view) {
            JobListView.Loading -> JobListLoading()
            JobListView.Empty -> JobListEmpty(s.hasCondition(code), onReset = vm::resetConditions)
            is JobListView.Error -> JobListError(view.message, onRetry = { vm.retry(code) })
            JobListView.Content -> if (holdForPower) JobListLoading() else JobListContent(s, page, grid, onOpen, vm::toggleLike, onLoadMore = { vm.loadMore(code) })
        }
    }
}

private const val POWER_WAIT_MS = 1_000L
