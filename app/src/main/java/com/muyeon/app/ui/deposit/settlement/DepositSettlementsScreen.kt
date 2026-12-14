package com.muyeon.app.ui.deposit.settlement

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.deposit.settlement.components.DepositSettlementRow
import com.muyeon.app.ui.deposit.settlement.components.DepositSettlementsEmpty
import com.muyeon.app.ui.deposit.settlement.components.DepositSettlementsError
import com.muyeon.app.ui.deposit.settlement.components.DepositSettlementsLoading
import com.muyeon.app.ui.deposit.settlement.components.DepositSummaryHeader
import com.muyeon.app.ui.deposit.settlement.components.PayoutAccountRow
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.PayoutAccount
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-14 강사 MY › 예약금 정산 — 합계(정산 예정·다음 지급) · 정산 계좌 줄 · 내역(날짜·학생·예약금·수수료·지급액·상태).
 *   목록 4상태는 상태마다 따로 그리고, 모두 당겨서 새로 고침 안에 둔다(1쪽부터 다시). 끝에 가까워지면 다음 쪽.
 *   스크롤 자리는 이 화면(NavBackStackEntry)에 저장 — 계좌 화면에서 돌아와도 그대로.
 */
@Composable
fun DepositSettlementsScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    /** 정산 계좌 화면이 저장하고 돌아옴 — true 면 계좌 줄만 다시 받고 [onAccountReturnHandled]. */
    accountSaved: Boolean = false,
    onAccountReturnHandled: () -> Unit = {},
    viewModel: DepositSettlementsViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    LaunchedEffect(accountSaved) {
        if (accountSaved) {
            viewModel.onAccountSaved()
            onAccountReturnHandled()
        }
    }
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("deposit.settlements")) {
        MainTopBar(title = stringResource(R.string.deposit_settle_title), primary = false, onBack = onBack)
        SettlementsBody(s, listState, onOpenAccount, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettlementsBody(
    s: DepositSettlementsScreenUi,
    listState: LazyListState,
    onOpenAccount: () -> Unit,
    vm: DepositSettlementsViewModel,
) {
    PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
        when (val ui = s.list) {
            DepositSettlementsUiState.Loading -> DepositSettlementsLoading()
            is DepositSettlementsUiState.Content -> SettlementsContent(ui, s.account, listState, onOpenAccount, vm::loadMore)
            is DepositSettlementsUiState.Empty -> DepositSettlementsEmpty(ui.summary, s.account, onOpenAccount)
            is DepositSettlementsUiState.Error -> DepositSettlementsError(ui.message, vm::load)
        }
    }
}

@Composable
private fun SettlementsContent(
    c: DepositSettlementsUiState.Content,
    account: PayoutAccount?,
    state: LazyListState,
    onOpenAccount: () -> Unit,
    onLoadMore: () -> Unit,
) {
    CursorLoadMoreEffect(state, canLoad = c.cursor.canAutoLoad && !c.loadingMore, onLoadMore = onLoadMore)
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().testTag("deposit.settlements.list"), contentPadding = PaddingValues(bottom = Dimensions.spacingXXL)) {
        item(key = "summary") { DepositSummaryHeader(c.summary) }
        item(key = "account") { PayoutAccountRow(account, onOpenAccount) }
        items(c.items, key = { "s${it.id}" }) { DepositSettlementRow(it) }
        item(key = "footer") {
            CursorListFooter(
                loading = c.loadingMore,
                error = c.moreError,
                hasMore = c.cursor.needsTap || c.moreError != null,
                onLoadMore = onLoadMore,
                modifier = Modifier.padding(top = Dimensions.spacingS),
            )
        }
    }
}
