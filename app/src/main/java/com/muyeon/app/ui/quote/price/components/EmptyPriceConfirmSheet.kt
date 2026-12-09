package com.muyeon.app.ui.quote.price.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.quote.price.QuotePriceHint
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-09 금액을 비우고 [제안 보내기] → "금액 없이 보낼까요?".
 *  [금액 넣기] = 닫고 금액 칸으로 · [그대로 보내기] = 원래 발송 확인으로. 보내기 자체는 부르는 쪽(한 번만).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmptyPriceConfirmSheet(
    hint: QuotePriceHint?,
    onFillAmount: () -> Unit,
    onSendAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS).testTag("quotePrice.emptySheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Text(stringResource(R.string.quote_empty_price_title), style = AppTypography.Title22, color = AppColors.TextHead)
            Text(stringResource(R.string.quote_empty_price_sub), style = AppTypography.Sub13, color = AppColors.TextSub)
            hint?.let { EmptyPriceHintCard(it) }
            SheetButton(
                SheetAction(stringResource(R.string.quote_empty_price_fill), true, onFillAmount),
                Modifier.fillMaxWidth().padding(top = Dimensions.spacingS).testTag("quotePrice.fillAmount"),
            )
            TextButton(onClick = onSendAnyway, modifier = Modifier.fillMaxWidth().height(Dimensions.buttonMdHeight).testTag("quotePrice.sendAnyway")) {
                Text(stringResource(R.string.quote_empty_price_send), style = AppTypography.Body15Medium, color = AppColors.TextSub)
            }
        }
    }
}

/** 회색 카드 — "같은 장르 평균 / 회당 4~5만 원". */
@Composable
private fun EmptyPriceHintCard(hint: QuotePriceHint) {
    Column(
        Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(Dimensions.imageRadius)).padding(Dimensions.spacingL),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        Text(stringResource(R.string.quote_price_hint_card_title), style = AppTypography.Caption12, color = AppColors.TextSub)
        Text(stringResource(R.string.quote_price_hint_card_value, hint.rangeLabel()), style = AppTypography.Section16, color = AppColors.TextHead)
    }
}
