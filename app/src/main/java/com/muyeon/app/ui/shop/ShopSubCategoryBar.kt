package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-06 하위 카테고리 글자 탭 줄 — 전체 + 2단, 맨 끝 ▾(펼침 판). 판이 열려 있으면 ▴.
 *   줄은 늘 고정(스크롤해도 접히지 않음).
 */
@Composable
fun ShopSubCategoryBar(labels: List<String>, selected: Int, panelOpen: Boolean, onSelect: (Int) -> Unit, onTogglePanel: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(AppColors.Surface)) {
        ShopTextTabs(labels, selected, onSelect, endPadding = 52.dp, tagPrefix = "shop.sub")
        val label = stringResource(R.string.shop_sub_more)
        Box(
            Modifier.align(Alignment.TopEnd).heightIn(min = 40.dp)
                .background(Brush.horizontalGradient(0f to AppColors.Surface.copy(alpha = 0f), 0.3f to AppColors.Surface, 1f to AppColors.Surface))
                .padding(start = 16.dp)
                .clickable(onClick = onTogglePanel)
                .semantics { contentDescription = label; role = Role.Button; this.selected = panelOpen }
                .testTag("shop.sub.more")
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHead, modifier = Modifier.size(16.dp).rotate(if (panelOpen) 180f else 0f))
        }
    }
}

/**
 * ▾ 펼침 판 — 2열 목록(판 안 스크롤). 판과 어두운 바탕이 함께 바로 나타난다(영상 41~44초, 1프레임).
 *   고르거나 어두운 곳을 누르면 닫힌다. 고른 칸은 굵게 + ✓.
 */
@Composable
fun ShopSubCategoryPanel(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).background(AppColors.Surface).testTag("shop.sub.panel"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            itemsIndexed(labels) { i, text ->
                val on = i == selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onSelect(i) }
                        .semantics { this.selected = on; role = Role.Button }
                        .testTag("shop.sub.panel.$i")
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextEllipsis(text, AppTypography.Body14.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), if (on) AppColors.TextHead else AppColors.TextBody, modifier = Modifier.weight(1f, fill = false))
                    if (on) Icon(Icons.Rounded.Check, null, tint = AppColors.TextHead, modifier = Modifier.size(16.dp))
                }
            }
        }
        // 어두운 바탕 — 누르면 닫힌다.
        Box(
            Modifier.fillMaxWidth().weight(1f).fillMaxHeight().background(AppColors.Scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .testTag("shop.sub.scrim"),
        )
    }
}

