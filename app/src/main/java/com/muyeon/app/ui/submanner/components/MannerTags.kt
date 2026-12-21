package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.submanner.MannerTone
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** ★ 2026-12-21 많이 받은 좋은 점(읽기) — 웹 .manner-tags(높이 28 · 바탕 #FDEEE3 · 12.5 굵게). 넘치면 다음 줄로. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MannerTagRow(labels: List<String>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth().testTag("manner.tags"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEach { l ->
            Box(
                Modifier.height(28.dp).background(MannerTone.TagBg, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(l, style = AppTypography.Caption12.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold), color = AppColors.TextHead, maxLines = 1, softWrap = false)
            }
        }
    }
}
