package com.muyeon.app.ui.points.purchase

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import org.koin.compose.koinInject

/** ★ 2026-12-17 구매 버튼을 보일지 — 서버 스위치(GET /points/purchase/products enabled). 화면이 열릴 때 한 번 다시 묻는다. */
@Composable
fun rememberPurchaseVisible(): Boolean {
    val sync: PointPurchaseSync = koinInject()
    val on by sync.visible.collectAsState()
    LaunchedEffect(Unit) { sync.refreshVisible() }
    return on
}

/** '포인트 구매 >' 한 줄 — 포인트 화면 · 혜택 홈 내 포인트 아래(PointsEarnMoreRow 와 같은 모양). */
@Composable
fun PurchaseEntryRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).testTag("points.buy"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        PointCoin(size = Dimensions.iconM)
        Text(stringResource(R.string.purchase_entry), style = AppTypography.Body15Medium, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_web_arrow), contentDescription = null, tint = AppColors.TextSub,
            modifier = Modifier.size(Dimensions.iconS).rotate(-90f),
        )
    }
}
