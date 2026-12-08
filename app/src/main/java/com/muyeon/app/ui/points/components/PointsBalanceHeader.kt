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
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointsSummary

/**
 * ★ 2026-12-08 잔액 머리(PACERA PointsView balanceHeader 배치) — 왼쪽 정렬.
 *   보유 포인트 · 큰 잔액 · 받은·쓴·소멸 · (갚을 포인트, 빨강) · (소멸 예정 알약).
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
                style = AppTypography.Sub13SemiBold, color = AppColors.Danger, modifier = Modifier.testTag("points.debt"),
            )
        }
        summary.expiringSoon?.let { soon ->
            val t = PointsFormat.kst(soon.dateIso) ?: return@let
            Spacer(Modifier.height(Dimensions.spacingS))
            Text(
                stringResource(R.string.points_expiring, t.month, t.day, PointsFormat.number(soon.amount)),
                style = AppTypography.Caption12.copy(fontWeight = FontWeight.SemiBold), color = AppColors.Primary,
                modifier = Modifier.clip(CircleShape).background(AppColors.PrimarySoft)
                    .padding(horizontal = Dimensions.spacingM, vertical = CAPSULE_V).testTag("points.expiring"),
            )
        }
    }
}

/** 큰 잔액 — 이 부품만 쓰는 크기(PACERA 34 Black). */
private val BalanceStyle = AppTypography.Title22.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black)
private val CAPSULE_V = 6.dp
