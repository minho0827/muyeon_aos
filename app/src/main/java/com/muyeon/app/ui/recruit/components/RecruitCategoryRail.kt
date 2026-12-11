package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import com.muyeon.app.ui.main.tabBarBottomPadding
import com.muyeon.app.ui.shop.RailWidth
import com.muyeon.app.ui.shop.rememberRailLabelStyle
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** 채용 왼쪽 메뉴 — 쇼핑 레일과 같은 모양(회색 바탕 · 고른 칸 흰 바탕 굵은 글). */
@Composable
fun RecruitCategoryRail(names: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selected }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset) list.animateScrollToItem((selected - 3).coerceAtLeast(0))
    }
    LazyColumn(
        modifier.width(RailWidth).fillMaxHeight().background(AppColors.SurfaceMuted).testTag("recruit.rail"),
        state = list, contentPadding = PaddingValues(bottom = tabBarBottomPadding()),
    ) {
        itemsIndexed(names) { i, name -> RailCell(name, i == selected, Modifier.testTag("recruit.rail.$i")) { onSelect(i) } }
    }
}

@Composable
private fun RailCell(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).background(if (on) AppColors.Surface else AppColors.SurfaceMuted)
            .clickable(onClick = onClick).semantics { selected = on; role = Role.Tab },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            name, style = rememberRailLabelStyle(name, AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)),
            color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        )
    }
}
