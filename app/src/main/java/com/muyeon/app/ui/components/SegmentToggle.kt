package com.muyeon.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** 알약 토글 — 컬리 [마켓컬리 | 뷰티컬리] 모양(회색 알약 안에 고른 쪽만 검정). 홈 [강사|레슨] · 캐스팅 [캐스팅|공연]. */
@Composable
fun SegmentToggle(
    options: List<ChipOption>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier,
    /** ★ 12-18 칸 너비 — 좁은 화면(폭 360)에서 위 바가 붙어 보이지 않게 줄일 수 있다. 모든 칸이 같은 너비. */
    segmentWidth: androidx.compose.ui.unit.Dp = 76.dp,
) {
    Row(modifier.clip(RoundedCornerShape(50)).background(AppColors.SurfaceMuted).padding(3.dp)) {
        options.forEach { o -> Segment(o.text, o.value == selected, segmentWidth) { onSelect(o.value) } }
    }
}

@Composable
private fun Segment(text: String, on: Boolean, width: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) AppColors.TextHead else AppColors.SurfaceMuted, label = "segBg")
    val fg by animateColorAsState(if (on) AppColors.TextOnPrimary else AppColors.TextSub, label = "segFg")
    Box(Modifier.width(width).height(34.dp).clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick), Alignment.Center) {
        Text(text, style = AppTypography.Body15Medium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = fg)
    }
}
