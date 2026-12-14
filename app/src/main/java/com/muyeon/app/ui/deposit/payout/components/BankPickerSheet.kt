package com.muyeon.app.ui.deposit.payout.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.DepositRules

/** ★ 2026-12-14 은행 고르기(아래 시트) — 고른 은행은 주황 굵게. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankPickerSheet(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = AppColors.Surface) {
        Text(
            stringResource(R.string.payout_bank_pick), style = AppTypography.Section16, color = AppColors.TextHead,
            modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingS),
        )
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.6f).navigationBarsPadding().testTag("payout.bankSheet")) {
            items(DepositRules.BANKS, key = { it.code }) { b ->
                val on = b.code == selected
                Text(
                    b.name,
                    style = if (on) AppTypography.Body14SemiBold.copy(fontSize = AppTypography.Body15.fontSize) else AppTypography.Body15,
                    color = if (on) com.muyeon.app.ui.common.MuyeonTone.OR700 else AppColors.TextHead,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(b.code) }
                        .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("payout.bank.${b.code}"),
                )
            }
        }
    }
}
