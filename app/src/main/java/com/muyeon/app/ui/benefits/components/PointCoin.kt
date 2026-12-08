package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-08 P 동전(ic_point_coin) — 색을 입히지 않는다(원래 주황·흰색 그대로). 글자 옆 장식이라 읽지 않는다. */
@Composable
fun PointCoin(modifier: Modifier = Modifier, size: Dp = Dimensions.iconM) {
    Image(painterResource(R.drawable.ic_point_coin), contentDescription = null, modifier = modifier.size(size))
}
