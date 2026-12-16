package com.muyeon.app.ui.points.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointsSummary

/**
 * ★ 2026-12-08 잔액 머리(PACERA PointsView balanceHeader 배치) — 왼쪽 정렬.
 *   현재 포인트 · 큰 잔액 · 받은·쓴·소멸 · (갚을 포인트, 진한 주황) · 7일 이내 소멸 예정 띠(★ 12-17 A안).
 *   긴 숫자·큰 글자는 줄을 바꿔 보인다(잘리지 않게 maxLines 없음).
 */
@Composable
fun PointsBalanceHeader(summary: PointsSummary, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL)) {
        Text(stringResource(R.string.points_balance_label), style = AppTypography.Sub13, color = AppColors.TextSub)
        Spacer(Modifier.height(Dimensions.spacingXS))
        Text(
            stringResource(R.string.points_amount, PointsFormat.number(summary.balance)),
            style = BalanceStyle, color = AppColors.TextHead, modifier = Modifier.testTag("points.balance"),
        )
        Spacer(Modifier.height(Dimensions.spacingXS))
        Text(
            stringResource(
                R.string.points_totals,
                PointsFormat.number(summary.totalEarned), PointsFormat.number(summary.totalSpent), PointsFormat.number(summary.totalExpired),
            ),
            style = AppTypography.Caption12, color = AppColors.TextSub,
        )
        if (summary.debt > 0) {
            Spacer(Modifier.height(Dimensions.spacingXS))
            Text(
                stringResource(R.string.points_debt, PointsFormat.number(summary.debt)),
                style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR800, modifier = Modifier.testTag("points.debt"),
            )
        }
        // ★ 12-17 A안(S9 · C32) — "7일 이내 소멸 예정 nP" 회색 띠(없으면 0P).
        Spacer(Modifier.height(Dimensions.spacingM))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimensions.spacingM)).background(AppColors.SurfaceMuted)
                .padding(horizontal = Dimensions.spacingL, vertical = Dimensions.spacingM).testTag("points.expiring"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.points_expiring_week), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.points_amount, PointsFormat.number(PointsFormat.expiringWithinWeek(summary.expiringSoon))),
                style = AppTypography.Sub13SemiBold, color = AppColors.TextHead,
            )
        }
    }
}

/** 큰 잔액 — 이 부품만 쓰는 크기(PACERA 34 Black). */
private val BalanceStyle = AppTypography.Title22.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black)
