package com.muyeon.app.ui.deposit.settlement.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.DepositSettlementSummary

/** ★ 2026-12-14 정산 합계 — [정산 예정 | 다음 지급] 두 칸 + 지급 완료 누계 · 돌려받을 금액(있을 때). */
@Composable
fun DepositSummaryHeader(summary: DepositSettlementSummary, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("deposit.settlements.summary")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            SumTile(stringResource(R.string.deposit_settle_pending), summary.pendingTotal, null, Modifier.weight(1f))
            SumTile(
                stringResource(R.string.deposit_settle_round), summary.roundAmount,
                summary.roundCutoff?.let { stringResource(R.string.deposit_settle_round_date, shortDate(it)) }, Modifier.weight(1f),
            )
        }
        Text(
            stringResource(R.string.deposit_settle_paid_total, HomeLabels.won(summary.paidTotal)),
            style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingS),
        )
        if (summary.clawbackTotal > 0) {
            Text(
                stringResource(R.string.deposit_settle_clawback, HomeLabels.won(summary.clawbackTotal)),
                style = AppTypography.Sub13SemiBold, color = com.muyeon.app.ui.common.MuyeonTone.OR800, modifier = Modifier.padding(top = Dimensions.spacingXS),
            )
        }
    }
}

@Composable
private fun SumTile(label: String, amount: Int, note: String?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(Dimensions.spacingM)).background(com.muyeon.app.ui.common.MuyeonTone.OR50).padding(Dimensions.spacingL)) {
        Text(label, style = AppTypography.Sub13, color = AppColors.TextSub)
        Text(stringResource(R.string.deposit_settle_row_net, HomeLabels.won(amount)), style = AppTypography.Title18, color = com.muyeon.app.ui.common.MuyeonTone.OR700, modifier = Modifier.padding(top = Dimensions.spacingXS))
        note?.let { Text(it, style = AppTypography.Caption12, color = com.muyeon.app.ui.common.MuyeonTone.OR800, modifier = Modifier.padding(top = Dimensions.spacingXXS)) }
    }
}

/** 'YYYY-MM-DD' → 'M월 D일'(모양이 다르면 그대로). */
internal fun shortDate(ymd: String): String {
    val p = ymd.split('-')
    val m = p.getOrNull(1)?.toIntOrNull() ?: return ymd
    val d = p.getOrNull(2)?.toIntOrNull() ?: return ymd
    return "${m}월 ${d}일"
}
