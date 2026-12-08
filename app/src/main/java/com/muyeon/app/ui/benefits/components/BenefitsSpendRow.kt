package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-08 '포인트 쓰는 곳 · 레슨 예약금' 줄 — 보러가기 > → 레슨 목록. */
@Composable
fun BenefitsSpendRow(onGo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("benefits.spend"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(stringResource(R.string.benefits_spend_title), style = AppTypography.CardTitle16, color = AppColors.TextHead)
            Text(stringResource(R.string.benefits_spend_sub), style = AppTypography.Sub13, color = AppColors.TextSub)
        }
        BenefitsTextAction(stringResource(R.string.benefits_go), onGo)
    }
}
