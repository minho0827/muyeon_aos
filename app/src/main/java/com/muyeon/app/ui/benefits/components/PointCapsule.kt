package com.muyeon.app.ui.benefits.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-08 회색 알약 [P 동전 + 글자](PACERA BenefitsComponents 캡슐 배치) — 혜택 받기 칸 · 스타일 탭 위 바 칩.
 *   [enabled] = false 면 누르지 않고 흐리게(받는 중).
 */
@Composable
fun PointCapsule(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        modifier
            .heightIn(min = CAPSULE_MIN_H)
            .clip(CircleShape)
            .background(AppColors.SurfaceMuted)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .fadeAlpha(if (enabled) 1f else 0.5f)
            .padding(start = Dimensions.spacingS, end = Dimensions.spacingM, top = Dimensions.spacingXS, bottom = Dimensions.spacingXS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        PointCoin(size = Dimensions.iconS)
        Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val CAPSULE_MIN_H = 32.dp
