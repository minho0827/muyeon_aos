package com.muyeon.app.ui.deposit.settlement.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.model.deposit.PayoutAccount

/*
 * ★ 2026-12-14 정산 목록 4상태 중 셋 — 불러오는 중 · 빈 화면 · 오류(다시 시도). 내용은 DepositSettlementsScreen.
 *   빈 화면·오류는 스크롤되는 칸 안에 둔다 — 그 위에서도 당겨서 새로 고침이 된다.
 */

@Composable
fun DepositSettlementsLoading() {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("deposit.settlements.loading"), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(color = com.muyeon.app.ui.common.MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.padding(top = Dimensions.emptyTop).size(28.dp))
    }
}

/** 빈 화면 — 합계(0)와 계좌 줄은 그대로 보이고 아래에 '아직 정산 내역이 없어요'. */
@Composable
fun DepositSettlementsEmpty(summary: DepositSettlementSummary, account: PayoutAccount?, onOpenAccount: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("deposit.settlements.empty")) {
        DepositSummaryHeader(summary)
        PayoutAccountRow(account, onOpenAccount)
        EmptyView(title = stringResource(R.string.deposit_settle_empty), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun DepositSettlementsError(message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("deposit.settlements.error")) {
        EmptyView(title = stringResource(R.string.deposit_settle_error), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
