package com.muyeon.app.ui.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors

/**
 * 필터 아이콘 버튼 — 웹 .job-board-head 필터(가로선 셋 · 적용 중이면 주황 점). 레슨 탭 · 레슨을 찾는 회원이 같이 쓴다.
 *   점은 자리를 지키고 투명도로만 보였다 숨는다.
 */
@Composable
fun FilterIconButton(filterOn: Boolean, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clickable(onClickLabel = contentDescription, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_web_filter), contentDescription = contentDescription, tint = AppColors.TextSub, modifier = Modifier.size(24.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(7.dp).fadeAlpha(if (filterOn) 1f else 0f).background(AppColors.Primary, CircleShape))
    }
}
