package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

    PullToRefreshBox(page.refreshing, onRefresh = { vm.refresh(code) }, modifier = Modifier.fillMaxSize()) {
        when (val view = page.view) {
            JobListView.Loading -> JobListLoading()
            JobListView.Empty -> JobListEmpty(s.hasCondition(code), onReset = vm::resetConditions)
            is JobListView.Error -> JobListError(view.message, onRetry = { vm.retry(code) })
            JobListView.Content -> JobListContent(s, page, grid, onOpen, vm::toggleLike, onLoadMore = { vm.loadMore(code) })
        }
    }
}
