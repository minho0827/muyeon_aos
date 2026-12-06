package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-06 쇼핑 글자 탭 줄 — 고른 탭은 굵은 검정 + 아래 2dp 막대, 나머지는 회색(영상 하위 카테고리·필터 탭·브랜드 상세 탭).
 *   고른 탭이 화면 밖이면 그쪽으로 저절로 옮긴다. 페이저와 함께 쓴다(누르기 = [onSelect], 밀기 = 페이저가 [selected] 를 바꾼다).
 */
@Composable
fun ShopTextTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    endPadding: Dp = 8.dp,
    divider: Boolean = true,
    tagPrefix: String = "shop.tab",
) {
    val list = rememberLazyListState()
    LaunchedEffect(selected, labels.size) {
        if (selected !in labels.indices) return@LaunchedEffect
        val visible = list.layoutInfo.visibleItemsInfo
        val item = visible.firstOrNull { it.index == selected }
        val vpEnd = list.layoutInfo.viewportEndOffset
        if (item == null || item.offset < 0 || item.offset + item.size > vpEnd) list.animateScrollToItem((selected - 1).coerceAtLeast(0))
    }
    Column(modifier.fillMaxWidth().background(AppColors.Surface)) {
        LazyRow(state = list, modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 8.dp, end = endPadding)) {
            itemsIndexed(labels) { i, label ->
                val on = i == selected
                Column(
                    Modifier.width(IntrinsicSize.Max)
                        .clickable { onSelect(i) }
                        .semantics { this.selected = on; role = Role.Tab }
                        .testTag("$tagPrefix.$i")
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        style = AppTypography.Body14.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                        color = if (on) AppColors.TextHead else AppColors.TextSub,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                    )
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) AppColors.TextHead else AppColors.Surface))
                }
            }
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

/** 가로 한 줄 구분선. */
@Composable
internal fun ShopDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
}

