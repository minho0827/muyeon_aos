package com.muyeon.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.CategoryColors

/**
 * 카드 아래 복숭아색 태그 — 웹 components/muyeon/CardTags.js(#fdeee9 / #d97a5a · 11 semibold · 최대 [max]개).
 *   ★ 2026-11-08 한 줄로만 · 태그가 없어도 한 줄 자리를 남긴다 — 카드 높이를 맞추려고(사용자 요청).
 *   ★ 2026-12-18 iOS CardTags(FittingRow)와 같게 — 칸 폭에 다 들어가는 칩까지만 놓고 나머지는 뺀다(칩을 반만 자르지 않는다).
 */
@Composable
fun CardTags(tags: List<String>, modifier: Modifier = Modifier, max: Int = 3) {
    val list = tags.filter { it.isNotBlank() }.take(max)
    FittingRow(modifier.clipToBounds(), spacing = 4.dp) {
        (list.ifEmpty { listOf(" ") }).forEach { t ->
            Text(
                t, style = AppTypography.Pill11, color = CategoryColors.CardTag.fg, maxLines = 1, softWrap = false,
                modifier = Modifier.then(if (list.isEmpty()) Modifier.alpha(0f) else Modifier)
                    .background(CategoryColors.CardTag.bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/** 한 줄 — 주어진 폭에 다 들어가는 아이까지만 차례로 놓는다(처음 넘치는 아이부터는 그리지 않는다). 높이는 가장 큰 아이. */
@Composable
fun FittingRow(modifier: Modifier = Modifier, spacing: Dp = 4.dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        val h = placeables.maxOfOrNull { it.height } ?: 0
        val maxW = constraints.maxWidth
        val shown = ArrayList<Pair<Placeable, Int>>()
        var x = 0
        for (p in placeables) {
            if (x + p.width > maxW) break
            shown += p to x
            x += p.width + gap
        }
        val w = if (constraints.hasBoundedWidth) maxW else (x - gap).coerceAtLeast(0)
        layout(w.coerceIn(constraints.minWidth, constraints.maxWidth), h.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            shown.forEach { (p, px) -> p.placeRelative(px, 0) }
        }
    }
}
