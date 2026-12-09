package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.app.ui.style.feed.displayLabel

/**
 * ★ 12-05 스타일 탭 칩 줄 — PACERA StyleHubScreen CategoryTabs 모양 그대로.
 *   글자 폭 칸 · 사이 22 · 좌우 = 화면 기본 여백 · 글자 16(고른 것 굵게 검정, 아니면 보통 회색) ·
 *   고른 것 아래 28×2 밑줄(가운데) · 줄 높이 44 고정 + 아래 1 구분선 · 옆으로 밀기 · 고른 칩이 화면 밖이면 보이게 민다.
 * ★ 12-08 [trailing](포인트 칩)이 있으면 줄 오른쪽 끝에 고정 — 칩은 남은 폭(weight)에서만 밀리고 겹치지 않는다(iOS 와 같게).
 *   구분선은 오른쪽 끝 칩 아래까지 이어진다. 칩 폭은 줄의 절반을 넘지 않는다(큰 숫자·큰 글자는 …).
 */
@Composable
fun StyleChipRow(
    chips: List<StyleChip>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Modifier) -> Unit)? = null,
    /** ★ 2026-12-09 빨간 점 칸(새 글·새 이벤트) — 고른 칸에는 안 그린다. */
    dots: Set<String> = emptySet(),
) {
    val rowState = rememberLazyListState()
    LaunchedEffect(selected, chips) {
        val idx = chips.indexOfFirst { it.key == selected }
        if (idx < 0) return@LaunchedEffect
        val info = rowState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == idx }
        // 다 보이면 그대로, 일부라도 밖이면 그 칩이 보이게(PACERA 는 늘 밀었지만 지시는 "화면 밖이면")
        val fullyVisible = item != null && item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset
        if (!fullyVisible) rowState.animateScrollToItem(idx)
    }
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
            val trailingMax = maxWidth * TRAILING_MAX_FRACTION
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(
                    state = rowState,
                    contentPadding = PaddingValues(start = Dimensions.gutter, end = if (trailing != null) Dimensions.spacingS else Dimensions.gutter),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    itemsIndexed(chips, key = { _, c -> c.key }) { _, c ->
                        val on = c.key == selected
                        Column(
                            Modifier.fillMaxHeight().clickable { onSelect(c.key) }.testTag("style.chip.${c.key}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box {
                                Text(
                                    c.displayLabel(),
                                    style = AppTypography.Body15.copy(fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                                    color = if (on) AppColors.TextHead else AppColors.TextSub,
                                    maxLines = 1, overflow = TextOverflow.Clip,
                                )
                                if (!on && c.key in dots) {
                                    val a11y = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.style_chip_new_a11y)
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-1).dp).size(5.dp)
                                            .background(AppColors.Badge, androidx.compose.foundation.shape.CircleShape)
                                            .semantics { contentDescription = a11y }.testTag("style.chip.dot.${c.key}"),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.width(28.dp).height(2.dp).background(if (on) AppColors.TextHead else Color.Transparent))
                        }
                    }
                }
                trailing?.invoke(Modifier.padding(end = Dimensions.gutter).widthIn(max = trailingMax))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

private const val TRAILING_MAX_FRACTION = 0.5f
