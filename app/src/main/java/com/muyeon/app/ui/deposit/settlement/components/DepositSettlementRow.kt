package com.muyeon.app.ui.deposit.settlement.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import com.muyeon.app.ui.common.MuyeonSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.SettlementStatus

/** ★ 2026-12-14 정산 한 줄 — 날짜 · 학생 · 상태 / 예약금 · 수수료 · 지급액. */
@Composable
fun DepositSettlementRow(item: DepositSettlement, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("deposit.settlement.${item.id}")) {
        Row(
            // 크기 규칙: 목록 행 높이 최소 64 · 좌우 여백 20.
            Modifier.fillMaxWidth().heightIn(min = MuyeonSize.listRowMinHeight).padding(horizontal = MuyeonSize.listRowPadH, vertical = Dimensions.spacingM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dateOf(item), style = AppTypography.Sub13, color = AppColors.TextSub)
                    Text(
                        item.studentName.ifBlank { stringResource(R.string.deposit_settle_student_unknown) },
                        style = AppTypography.Body15Medium, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    stringResource(R.string.deposit_settle_row_gross, HomeLabels.won(item.grossAmount)) + " · " +
                        stringResource(R.string.deposit_settle_row_fee, HomeLabels.won(item.platformFee)),
                    style = AppTypography.Caption12, color = AppColors.TextSub,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Text(stringResource(R.string.deposit_settle_row_net, HomeLabels.won(item.netAmount)), style = AppTypography.Section16, color = AppColors.TextHead)
                SettlementStatusPill(item.status)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = AppColors.Divider, modifier = Modifier.padding(horizontal = MuyeonSize.listRowPadH))
    }
}

@Composable
private fun SettlementStatusPill(status: SettlementStatus) {
    // 색 규칙: 보류·취소 = WARM100+WARM700 / 지급 예정 = OR100+OR800 / 지급 완료 = OR700+흰.
    val (label, bg, fg) = when (status) {
        SettlementStatus.HOLD -> Triple(R.string.deposit_settle_status_hold, com.muyeon.app.ui.common.MuyeonTone.WARM100, com.muyeon.app.ui.common.MuyeonTone.WARM700)
        SettlementStatus.READY -> Triple(R.string.deposit_settle_status_ready, com.muyeon.app.ui.common.MuyeonTone.OR100, com.muyeon.app.ui.common.MuyeonTone.OR800)
        SettlementStatus.PAID -> Triple(R.string.deposit_settle_status_paid, com.muyeon.app.ui.common.MuyeonTone.OR700, androidx.compose.ui.graphics.Color.White)
        SettlementStatus.CANCELED -> Triple(R.string.deposit_settle_status_canceled, com.muyeon.app.ui.common.MuyeonTone.WARM100, com.muyeon.app.ui.common.MuyeonTone.WARM700)
        SettlementStatus.UNKNOWN -> return
    }
    // 크기 규칙: 상태 배지 높이 24 · 좌우 여백 8 · 글자 12 SemiBold · 모서리 12(채팅 카드 배지와 같다).
    androidx.compose.foundation.layout.Box(
        Modifier.height(MuyeonSize.badgeHeight).clip(RoundedCornerShape(MuyeonSize.badgeRadius)).background(bg)
            .padding(horizontal = MuyeonSize.badgePadH),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(label), style = AppTypography.Pill11.copy(fontSize = MuyeonSize.badgeText, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

/** 레슨 날(있으면) 아니면 결제(행 생성) 날 — "12/14". */
private fun dateOf(item: DepositSettlement): String {
    val t = QuoteUi.parseDate(item.lessonStartAt ?: item.createdAt) ?: return ""
    return java.text.SimpleDateFormat("M/d", java.util.Locale.KOREA).format(java.util.Date(t))
}
