package com.muyeon.app.ui.points.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.points.PointsMonthGroup
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-08 내역 달 머리 "2026년 12월" — 목록 위에 붙어 있다(stickyHeader). 시각을 못 읽은 묶음은 빈 머리. */
@Composable
fun PointsMonthHeader(group: PointsMonthGroup, modifier: Modifier = Modifier) {
    Text(
        if (group.year > 0) stringResource(R.string.points_month, group.year, group.month) else "",
        style = AppTypography.Sub13SemiBold,
        color = AppColors.TextSub,
        modifier = modifier.fillMaxWidth().background(AppColors.Surface)
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
    )
}
