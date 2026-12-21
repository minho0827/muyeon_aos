package com.muyeon.app.ui.submanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.submanner.components.MannerEmptyLine
import com.muyeon.app.ui.submanner.components.MannerHero
import com.muyeon.app.ui.submanner.components.MannerRules
import com.muyeon.app.ui.submanner.components.MannerSectionTitle
import com.muyeon.app.ui.submanner.components.PendingRatingRow
import com.muyeon.app.ui.submanner.components.ReceivedEmptyLine
import com.muyeon.app.ui.submanner.components.ReceivedRatingRow
import com.muyeon.app.ui.submanner.components.SubMannerEmpty
import com.muyeon.app.ui.submanner.components.SubMannerError
import com.muyeon.app.ui.submanner.components.SubMannerLoading
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-21 MY 대타 매너 온도(웹 /subManner) — 내 온도 · 남길 평가([평가하기] → 평가 화면) · 받은 평가 · 온도 기준.
 *   4상태는 상태마다 따로 그리고, 모두 당겨서 새로 고침 안에 둔다. 스크롤 자리는 이 화면(NavBackStackEntry)에 남는다.
 */
@Composable
fun SubMannerScreen(
    onBack: () -> Unit,
    onRate: (Long) -> Unit,
    /** 평가 화면이 저장하고 돌아옴 — true 면 남길 평가 목록만 다시 받고 [onRatedHandled]. */
    rated: Boolean = false,
    onRatedHandled: () -> Unit = {},
    viewModel: SubMannerViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    LaunchedEffect(rated) {
        if (rated) {
            viewModel.onRatingReturned()
            onRatedHandled()
        }
    }
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("manner.screen")) {
        MainTopBar(title = stringResource(R.string.settings_sub_manner), primary = false, onBack = onBack)
        SubMannerBody(s, listState, onRate, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubMannerBody(s: SubMannerScreenUi, listState: LazyListState, onRate: (Long) -> Unit, vm: SubMannerViewModel) {
    PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
        when (val ui = s.ui) {
            SubMannerUiState.Loading -> SubMannerLoading()
            is SubMannerUiState.Content -> SubMannerContent(ui, listState, onRate)
            is SubMannerUiState.Empty -> SubMannerEmpty(ui.data)
            is SubMannerUiState.Error -> SubMannerError(ui.message, vm::load)
        }
    }
}

@Composable
private fun SubMannerContent(c: SubMannerUiState.Content, state: LazyListState, onRate: (Long) -> Unit) {
    val d = c.data
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().testTag("manner.list")) {
        item(key = "hero") { MannerHero(d) }
        item(key = "pendingTitle") { MannerSectionTitle(R.string.manner_sec_pending) }
        if (d.pending.isEmpty()) item(key = "pendingEmpty") { MannerEmptyLine(stringResource(R.string.manner_pending_empty), "manner.pending.empty") }
        items(d.pending, key = { "p${it.applicationId}" }) { PendingRatingRow(it, onRate) }
        item(key = "receivedTitle") { MannerSectionTitle(R.string.manner_sec_received) }
        if (d.received.isEmpty()) item(key = "receivedEmpty") { ReceivedEmptyLine(d.waitingCount) }
        items(d.received, key = { "r${it.applicationId}-${it.createdAt}" }) { ReceivedRatingRow(it) }
        item(key = "rulesTitle") { MannerSectionTitle(R.string.manner_sec_rules) }
        item(key = "rules") { MannerRules() }
    }
}
