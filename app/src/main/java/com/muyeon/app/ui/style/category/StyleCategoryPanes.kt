package com.muyeon.app.ui.style.category

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleCategoryGroup
import com.muyeon.domain.model.style.StyleCategoryTree

/** 줄 하나 — 코드 + 보이는 이름. */
private data class CategoryRow(val code: String, val name: String)

/** 왼쪽 대분류 · 오른쪽 소분류 — 두 목록이 따로 스크롤된다. 이미 고른 것이 있으면 그 자리로 열린다. */
@Composable
fun StyleCategoryPanes(tree: StyleCategoryTree, picked: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val names = rememberStyleCategoryNames()
    val majors = remember(tree, names) { tree.groups.mapNotNull { g -> names.name(g.code, g.label)?.let { CategoryRow(g.code, it) } } }
    val pickedMajor = tree.groupOf(picked)?.code
    var open by rememberSaveable(tree.source) { mutableStateOf(pickedMajor?.takeIf { p -> majors.any { it.code == p } } ?: majors.firstOrNull()?.code) }
    val group = tree.groups.firstOrNull { it.code == open } ?: return
    Row(modifier.fillMaxWidth()) {
        MajorPane(majors, group.code, { open = it }, Modifier.weight(0.42f))
        key(group.code) { SubPane(group, picked, onPick, Modifier.weight(0.58f)) }
    }
}

@Composable
private fun MajorPane(rows: List<CategoryRow>, open: String, onOpen: (String) -> Unit, modifier: Modifier) {
    PaneList(rows, open, modifier.background(AppColors.SurfaceMuted).testTag("style.categoryPicker.majors")) { row ->
        val on = row.code == open
        Box(
            Modifier.fillMaxWidth().background(if (on) AppColors.Surface else AppColors.SurfaceMuted).clickable { onOpen(row.code) }
                .semantics { selected = on }.testTag("style.categoryPicker.major.${row.code}"),
        ) { RowText(row.name, on, AppColors.TextHead) }
    }
}

/** 맨 위 '전체' = 대분류만 고름. */
@Composable
private fun SubPane(group: StyleCategoryGroup, picked: String?, onPick: (String) -> Unit, modifier: Modifier) {
    val names = rememberStyleCategoryNames()
    val all = stringResource(R.string.common_all)
    val rows = remember(group, names, all) {
        listOf(CategoryRow(group.code, all)) + group.children.mapNotNull { c -> names.name(c.code, c.label)?.let { CategoryRow(c.code, it) } }
    }
    PaneList(rows, picked, modifier.testTag("style.categoryPicker.subs")) { row ->
        val on = row.code == picked
        Box(
            Modifier.fillMaxWidth().clickable { onPick(row.code) }.semantics { selected = on }.testTag("style.categoryPicker.sub.${row.code}"),
        ) { RowText(row.name, on, AppColors.Primary) }
    }
}

/** 세로 목록 — [focus] 줄이 밖에 있으면 처음 한 번 보이게 민다. */
@Composable
private fun PaneList(rows: List<CategoryRow>, focus: String?, modifier: Modifier, row: @Composable (CategoryRow) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(Unit) {
        val idx = rows.indexOfFirst { it.code == focus }
        if (idx < 0) return@LaunchedEffect
        withFrameNanos { }
        val info = state.layoutInfo
        val shown = info.visibleItemsInfo.any { it.index == idx && it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset }
        if (!shown) state.scrollToItem(idx)
    }
    LazyColumn(modifier.fillMaxHeight(), state) { itemsIndexed(rows, key = { _, r -> r.code }) { _, r -> row(r) } }
}

/** 큰 글자에서는 줄이 늘어난다(자르지 않는다). */
@Composable
private fun RowText(text: String, on: Boolean, onColor: androidx.compose.ui.graphics.Color) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Dimensions.spacingL, vertical = Dimensions.spacingM), contentAlignment = Alignment.CenterStart) {
        Text(
            text, style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
            color = if (on) onColor else AppColors.TextBody,
        )
    }
}
