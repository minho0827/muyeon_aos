package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleSort

/**
 * ★ 2026-12-08 스타일 탭 정렬 줄 — 칩 줄 바로 아래 · 목록 위 · 오른쪽 맞춤 `추천순 | 인기순 | 최신순`.
 *   고른 것 굵게 검정, 아니면 보통 회색. 사이 구분선은 1×10 선(글자 "|" 아님). 줄 높이 40(큰 글자면 늘어난다),
 *   칸은 줄 높이(40) 그대로 두고, 누르는 자리는 Compose 가 작은 누름 칸을 48dp 로 넓혀 잡는다(minimumTouchTargetSize) —
 *   줄이 커 보이지 않는다. 고른 상태는 화면 읽기가 "선택됨"으로 읽는다(Role.Tab).
 *   같은 것을 다시 누르면 아무 일도 없다(부르는 쪽이 한 번 더 막는다).
 */
@Composable
fun StyleSortRow(selected: StyleSort, onSelect: (StyleSort) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(end = SIDE).selectableGroup(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SORTS.forEachIndexed { i, sort ->
            if (i > 0) Box(Modifier.width(1.dp).height(10.dp).background(AppColors.DividerStrong))
            val on = sort == selected
            Box(
                Modifier
                    .heightIn(min = ROW_HEIGHT)
                    .selectable(selected = on, role = Role.Tab, onClick = { if (!on) onSelect(sort) })
                    .padding(horizontal = ITEM_PAD_H)
                    .testTag("style.sort.${sort.value}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(sort.labelRes()),
                    style = if (on) AppTypography.Chip14Selected else AppTypography.Body14,
                    color = if (on) AppColors.TextHead else AppColors.TextSub,
                )
            }
        }
    }
}

private fun StyleSort.labelRes(): Int = when (this) {
    StyleSort.RECOMMEND -> R.string.style_sort_recommend
    StyleSort.POPULAR -> R.string.style_sort_popular_order
    StyleSort.LATEST -> R.string.style_sort_latest
}

private val SORTS = listOf(StyleSort.RECOMMEND, StyleSort.POPULAR, StyleSort.LATEST)
private val ROW_HEIGHT = 40.dp
private val ITEM_PAD_H = 8.dp
/** 목록 좌우 여백(StyleChipPageParts GridSide 12) 에서 글자 칸 안쪽 여백(8)을 뺀 값 — 마지막 글자 끝이 목록 끝과 맞는다. */
private val SIDE = 4.dp
