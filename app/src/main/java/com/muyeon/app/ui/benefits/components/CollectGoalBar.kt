package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.CollectGoal
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-16 포인트 부족에서 왔을 때 맨 위 띠 — '200P 모으면 이어서 진행 · 지금 50P' + 진행 막대. */
@Composable
fun CollectGoalBar(goal: CollectGoal, balance: Long, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS)
            .background(AppColors.PrimaryTint, RoundedCornerShape(Dimensions.buttonRadius))
            .padding(Dimensions.spacingM).testTag("benefits.goal"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Text(
            stringResource(R.string.benefits_goal_bar, PointsFormat.number(goal.required), PointsFormat.number(balance)),
            style = AppTypography.Sub13SemiBold, color = AppColors.PrimaryDeep,
        )
        BenefitProgressBar((balance.toFloat() / goal.required.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
    }
}
