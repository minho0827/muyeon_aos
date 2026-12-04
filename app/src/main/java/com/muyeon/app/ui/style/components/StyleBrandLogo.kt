package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors

/**
 * ★ 12-05 브랜드 로고 — 흰 바탕 둥근 사각 안에 비율 그대로(Fit). 작은 표시는 썸네일(&variant=thumb).
 *   쓰는 곳: 브랜드 고르기 목록(20), 사진 위 말풍선(20), 상세 상품 목록(36), 태그 시트 미리보기(40·64).
 */
@Composable
fun StyleBrandLogo(url: String, size: Dp, modifier: Modifier = Modifier) {
    val corner = RoundedCornerShape(if (size <= 24.dp) 5.dp else 8.dp)
    Box(
        modifier.size(size).clip(corner).background(Color.White).border(0.5.dp, AppColors.DividerStrong, corner)
            .padding(if (size <= 24.dp) 1.dp else 3.dp),
    ) {
        RemoteImage(if (size <= 40.dp) styleThumb(url) else url, Modifier.size(size), contentScale = ContentScale.Fit)
    }
}
