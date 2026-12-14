package com.muyeon.app.ui.deposit.payout.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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

/* ★ 2026-12-14 정산 계좌 4상태 중 불러오는 중 · 오류(다시 시도). 내용·빈 상태는 PayoutAccountForm. */

@Composable
fun PayoutAccountLoading() {
    Box(Modifier.fillMaxSize().testTag("payout.loading"), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(color = com.muyeon.app.ui.common.MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.padding(top = Dimensions.emptyTop).size(28.dp))
    }
}

@Composable
fun PayoutAccountError(message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("payout.error")) {
        EmptyView(title = stringResource(R.string.payout_error), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
