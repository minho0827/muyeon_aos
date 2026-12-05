package com.muyeon.app.ui.shop

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopCategory

/** 레일 폭(영상 약 72pt — 한국어 4글자 + 여백이 들어가게 76). */
internal val RailWidth = 76.dp

/**
 * ★ 2026-12-06 왼쪽 레일 — 회색 바탕, 고른 칸은 흰 바탕 · 굵은 글 · 왼쪽 검정 막대(3dp).
 *   막대는 애니메이션 없이 바로 옮겨 간다(영상 9.0초 프레임). 고른 칸이 안 보이면 그쪽으로 스크롤.
 */
@Composable
fun ShopCategoryRail(
    categories: List<ShopCategory>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selected }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset) list.animateScrollToItem((selected - 3).coerceAtLeast(0))
    }
    LazyColumn(state = list, contentPadding = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues(), modifier = modifier.width(RailWidth).fillMaxHeight().background(AppColors.SurfaceMuted).testTag("shop.rail")) {
        itemsIndexed(categories, key = { _, c -> c.id }) { i, c ->
            val on = i == selected
            Box(
                Modifier.fillMaxWidth().heightIn(min = 46.dp)
                    .background(if (on) AppColors.Surface else AppColors.SurfaceMuted)
                    .clickable { onSelect(i) }
                    .semantics { this.selected = on; role = Role.Tab }
                    .testTag("shop.rail.$i"),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (on) Box(Modifier.matchParentSize()) { Box(Modifier.width(3.dp).fillMaxHeight().background(AppColors.TextHead)) }
                Text(
                    c.name,
                    style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                    color = if (on) AppColors.TextHead else AppColors.TextSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                )
            }
        }
    }
}
