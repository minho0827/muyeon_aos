package com.muyeon.app.ui.points.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsLabels
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointEntry

/**
 * ★ 2026-12-08 내역 한 줄 — [사유 · 날짜(KST M.d HH:mm)] [금액(+초록/−빨강) · 잔액]. 줄 아래 1px 선.
 *   큰 글자에서는 사유가 여러 줄로 내려간다(금액 칸은 줄지 않는다).
 */
@Composable
fun PointsHistoryRow(entry: PointEntry, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(stringResource(PointsLabels.reason(entry.reason)), style = AppTypography.Body15Medium, color = AppColors.TextHead)
                Text(PointsFormat.rowDate(entry.createdAtIso), style = AppTypography.Caption12, color = AppColors.TextHint)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(
                    stringResource(R.string.points_amount, PointsFormat.signed(entry.amount)),
                    style = AppTypography.Section16,
                    color = when {
                        entry.amount > 0 -> AppColors.Positive
                        entry.amount < 0 -> AppColors.Danger
                        else -> AppColors.TextSub
                    },
                    textAlign = TextAlign.End,
                )
                Text(
                    stringResource(R.string.points_balance_after, PointsFormat.number(entry.balanceAfter)),
                    style = AppTypography.Caption12, color = AppColors.TextHint, textAlign = TextAlign.End,
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = Dimensions.gutter), thickness = 1.dp, color = AppColors.Divider)
    }
}
