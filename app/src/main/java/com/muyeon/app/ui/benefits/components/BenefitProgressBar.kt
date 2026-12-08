package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors

/** ★ 2026-12-08 얇은 진행 막대(PACERA 걸음 미션 카드 모양) — 오늘 받은 포인트 / 하루 한도. [ratio] 0~1. */
@Composable
fun BenefitProgressBar(ratio: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(BAR_H).clip(CircleShape).background(AppColors.Placeholder)) {
        if (ratio > 0f) Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(AppColors.Primary))
    }
}

private val BAR_H = 4.dp
