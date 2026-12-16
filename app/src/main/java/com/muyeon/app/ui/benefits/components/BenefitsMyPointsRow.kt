package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.muyeon.app.ui.benefits.motion.BALANCE_ANCHOR
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.RollingNumber
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-08 혜택 맨 위 줄 — [P 동전] 내 포인트 ······ 1,240P > → 포인트 화면.
 * ★ 2026-12-16 잔액은 굴러 올라가는 숫자(동전이 도착하면 오른다) · 동전 도착 자리([BALANCE_ANCHOR]).
 */
@Composable
fun BenefitsMyPointsRow(balance: Long, onClick: () -> Unit, anchors: RewardAnchors? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("benefits.myPoints"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        PointCoin(size = Dimensions.iconL)
        Text(stringResource(R.string.benefits_my_points), style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            RollingNumber(
                stringResource(R.string.points_amount, PointsFormat.number(balance)),
                style = AppTypography.Section16, color = AppColors.TextHead,
                modifier = Modifier.testTag("benefits.balance").let { m -> if (anchors != null) m.rewardAnchor(anchors, BALANCE_ANCHOR) else m },
            )
        }
        Icon(
            painterResource(R.drawable.ic_web_arrow), contentDescription = null, tint = AppColors.TextSub,
            modifier = Modifier.size(Dimensions.iconS).rotate(-90f),
        )
    }
}
