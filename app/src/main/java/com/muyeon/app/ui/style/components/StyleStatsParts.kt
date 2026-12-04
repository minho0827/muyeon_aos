package com.muyeon.app.ui.style.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleDaily

/** 합계 한 칸(이름·숫자). */
data class StyleStatCell(val label: String, val value: Int)

/** ★ 2026-12-05 통계 합계 칸 — 회색 둥근 칸 안 숫자(굵게)·이름. 한 줄에 3칸씩. */
@Composable
fun StyleStatGrid(cells: List<StyleStatCell>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MuyeonList.fillBg).padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("%,d".format(c.value), style = AppTypography.Title18, color = AppColors.TextHead)
                        Text(c.label, style = AppTypography.Caption12, color = AppColors.TextSub)
                    }
                }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

private val ViewColor = Color(0xFFC9CDD4)

/** ★ 2026-12-05 최근 14일 막대 — 날짜마다 조회(회색)·클릭(주황) 두 막대. 아래 첫·끝 날짜(MM.dd). */
@Composable
fun StyleDailyBars(daily: List<StyleDaily>, modifier: Modifier = Modifier) {
    val max = (daily.maxOfOrNull { maxOf(it.views, it.clicks) } ?: 0).coerceAtLeast(1)
    val click = AppColors.Primary
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(ViewColor, stringResource(R.string.style_legend_view))
            Legend(click, stringResource(R.string.style_legend_click))
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (daily.isEmpty()) return@Canvas
            val slot = size.width / daily.size
            val bar = (slot * 0.32f).coerceAtLeast(2f)
            daily.forEachIndexed { i, d ->
                val x0 = i * slot + slot / 2f - bar
                val hv = size.height * d.views / max
                val hc = size.height * d.clicks / max
                drawRoundRect(ViewColor, Offset(x0, size.height - hv), Size(bar, hv), CornerRadius(2f, 2f))
                drawRoundRect(click, Offset(x0 + bar, size.height - hc), Size(bar, hc), CornerRadius(2f, 2f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(daily.firstOrNull()?.date?.let(::shortDate).orEmpty(), style = AppTypography.Caption12, color = AppColors.TextHint, modifier = Modifier.weight(1f))
            Text(daily.lastOrNull()?.date?.let(::shortDate).orEmpty(), style = AppTypography.Caption12, color = AppColors.TextHint, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

/** "2026-12-05" → "12.05". */
private fun shortDate(d: String): String = d.takeIf { it.length >= 10 }?.let { it.substring(5, 7) + "." + it.substring(8, 10) } ?: d

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = AppTypography.Caption12, color = AppColors.TextSub)
    }
}
