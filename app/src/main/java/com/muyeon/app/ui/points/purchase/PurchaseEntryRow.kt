package com.muyeon.app.ui.points.purchase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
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

/** ★ 12-18 3안 띠 숫자 — 서버 상품 목록에서 고른 최대 보너스 % · 최저 가격(못 받았으면 null). */
@Composable
fun rememberPurchaseOffer(): PurchaseOffer? {
    val sync: PointPurchaseSync = koinInject()
    val offer by sync.offer.collectAsState()
    return offer
}

/**
 * ★ 2026-12-18 3안 — '내 포인트' 바로 아래 연한 주황 띠(포인트 화면 · 혜택 홈 같은 모양).
 *   왼쪽 '포인트 충전' + '최대 20% 더 · 1,000원부터', 오른쪽 주황 [구매](64×30 고정). 띠 전체를 눌러도 구매 화면.
 */
@Composable
fun PurchaseEntryRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val offer = rememberPurchaseOffer()
    val sub = offer?.let { PurchaseOffer.bandSub(it, stringResource(R.string.purchase_band_sub), stringResource(R.string.purchase_band_sub_price)) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, bottom = Dimensions.spacingM)
            .clip(shape).background(MuyeonTone.OR100).clickable(onClick = onClick)
            .padding(Dimensions.spacingM).testTag("points.buy"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(
                stringResource(R.string.purchase_band_title), style = AppTypography.Chip14Selected,
                color = MuyeonTone.OR900, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("points.buyTitle"),
            )
            sub?.let {
                Text(
                    it, style = AppTypography.Caption12, color = MuyeonTone.OR800, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("points.buySub"),
                )
            }
        }
        Box(
            Modifier.width(64.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(MuyeonTone.OR500),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.purchase_band_buy), style = AppTypography.Sub13SemiBold.copy(fontWeight = FontWeight.Bold), color = AppColors.TextOnPrimary, maxLines = 1)
        }
    }
}
