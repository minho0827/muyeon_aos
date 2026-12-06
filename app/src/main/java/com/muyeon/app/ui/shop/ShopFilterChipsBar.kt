package com.muyeon.app.ui.shop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopQuery

/** 필터 칩 이름(문자열 파일). */
@Composable
internal fun filterTabName(tab: ShopRules.FilterTab): String = stringResource(
    when (tab) {
        ShopRules.FilterTab.GENDER -> R.string.shop_filter_gender
        ShopRules.FilterTab.COLOR -> R.string.shop_filter_color
        ShopRules.FilterTab.BRAND -> R.string.shop_filter_brand
        ShopRules.FilterTab.SIZE -> R.string.shop_filter_size
        ShopRules.FilterTab.PRICE -> R.string.shop_filter_price
    },
)

/**
 * ★ 2026-12-06 필터 칩 줄 — [↻](고른 필터가 있을 때만 맨 앞) 성별▾ 색상▾ 브랜드▾ 사이즈▾ 가격대▾.
 *   고른 칩은 검정으로 채우고 "사이즈 5" 꼴로 개수를 붙인다(영상 70~74초). 누르면 그 탭으로 필터 시트가 열린다.
 */
@Composable
fun ShopFilterChipsBar(
    query: ShopQuery,
    onOpen: (ShopRules.FilterTab) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<ShopRules.FilterTab> = ShopRules.FilterTab.entries,
) {
    LazyRow(
        modifier.fillMaxWidth().background(AppColors.Surface).testTag("shop.filterChips"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (query.hasSheetFilters) item(key = "reset") {
            val label = stringResource(R.string.shop_filter_reset_a11y)
            Box(
                Modifier.size(34.dp).clip(CircleShape).border(1.dp, AppColors.ChipBorder, CircleShape).clickable(onClick = onReset)
                    .semantics { contentDescription = label; role = Role.Button }.testTag("shop.filter.reset"),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_chat_retry), null, tint = AppColors.TextHead, modifier = Modifier.size(16.dp)) }
        }
        items(tabs, key = { it.name }) { tab ->
            val count = ShopRules.selectedCount(tab, query)
            ShopDropChip(ShopRules.tabLabel(filterTabName(tab), count), on = count > 0, tag = "shop.filter.${tab.name}") { onOpen(tab) }
        }
    }
}

/** 알약 칩 + ▾. 고르면 검정 채움 · 흰 글자. */
@Composable
internal fun ShopDropChip(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp))
            .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
            .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, RoundedCornerShape(17.dp))
            .clickable(onClick = onClick)
            .semantics { selected = on; role = Role.Button }
            .testTag(tag)
            .padding(start = 12.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val c = if (on) AppColors.Surface else AppColors.TextBody
        Text(text, style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium), color = c, maxLines = 1)
        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = c, modifier = Modifier.size(12.dp))
    }
}

/** 체크 줄 — ○정가 이하 ○품절 제외 · 오른쪽 "추천순 ⇅". */
@Composable
fun ShopCheckRow(
    onSale: Boolean,
    inStock: Boolean,
    sortLabel: String,
    onToggleSale: () -> Unit,
    onToggleStock: () -> Unit,
    onSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().background(AppColors.Surface).padding(start = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        ShopCheck(stringResource(R.string.shop_check_on_sale), onSale, "shop.check.onSale", onToggleSale)
        ShopCheck(stringResource(R.string.shop_check_in_stock), inStock, "shop.check.inStock", onToggleStock)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSort).padding(horizontal = 8.dp, vertical = 10.dp).testTag("shop.sort"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(sortLabel, style = AppTypography.Sub13, color = AppColors.TextBody, maxLines = 1)
            Icon(Icons.Rounded.SwapVert, null, tint = AppColors.TextBody, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ShopCheck(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick)
            .semantics { selected = on; role = Role.Checkbox }.testTag(tag)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ShopCheckCircle(on, 18.dp)
        Text(text, style = AppTypography.Sub13, color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 1)
    }
}

/** 둥근 체크 — 꺼짐은 회색 테두리, 켜짐은 검정 채움 + 흰 체크. */
@Composable
internal fun ShopCheckCircle(on: Boolean, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (on) AppColors.TextHead else AppColors.Surface)
            .border(1.dp, if (on) AppColors.TextHead else AppColors.ChipBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) ShopCheckMark(AppColors.Surface, size * 0.7f) }
}

/** 네모 체크(브랜드 목록) — 켜짐은 검정 채움 + 흰 체크. */
@Composable
internal fun ShopCheckBox(on: Boolean, size: Dp = 20.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(4.dp))
            .background(if (on) AppColors.TextHead else AppColors.Surface)
            .border(1.dp, if (on) AppColors.TextHead else AppColors.ChipBorder, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) { if (on) ShopCheckMark(AppColors.Surface, size * 0.75f) }
}

/** 체크 표시 선(24 기준 M5 12.5 l4.5 4.5 L19 7.5, 굵기 1.6 · 둥근 끝) — 아이콘 묶음과 같은 선 규칙. */
@Composable
internal fun ShopCheckMark(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        val p = Path().apply {
            moveTo(5f * s, 12.5f * s)
            lineTo(9.5f * s, 17f * s)
            lineTo(19f * s, 7.5f * s)
        }
        drawPath(p, color, style = Stroke(width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

