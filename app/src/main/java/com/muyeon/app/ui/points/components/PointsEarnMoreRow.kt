package com.muyeon.app.ui.points.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.PointCoin
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-08 잔액 머리 아래 '[P 동전] 포인트 더 모으기 >' 줄 → 혜택. 화살표는 목록 줄과 같은 ic_web_arrow. */
@Composable
fun PointsEarnMoreRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).testTag("points.earnMore"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        PointCoin(size = Dimensions.iconM)
        Text(stringResource(R.string.points_earn_more), style = AppTypography.Body15Medium, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_web_arrow), contentDescription = null, tint = AppColors.TextSub,
            modifier = Modifier.size(Dimensions.iconS).rotate(-90f),
        )
    }
}
