package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 메뉴 한 줄 — 아이콘 + 글자. danger 면 빨간 글자·아이콘(삭제·신고). */
data class StyleMenuItem(val icon: ImageVector, val label: String, val danger: Boolean = false, val sub: String? = null, val onClick: () -> Unit)

/**
 * ★ 12-05 스타일 더보기 시트 — 참고 화면(인스타 게시물 메뉴): 둥근 묶음 카드 여러 개, 줄마다 아이콘 + 글자, 줄 사이 얇은 선,
 *   위험한 것(삭제·신고)은 빨간색으로 맨 아래. 무용연은 밝은 화면이라 회색 바탕 + 흰 카드.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleMenuSheet(groups: List<List<StyleMenuItem>>, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.SurfaceMuted,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            groups.filter { it.isNotEmpty() }.forEach { group ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.Surface)) {
                    group.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = AppColors.DividerStrong)
                        val tint = if (item.danger) AppColors.Danger else AppColors.TextHead
                        Row(
                            Modifier.fillMaxWidth().height(56.dp).clickable { onDismiss(); item.onClick() }.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(item.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(item.label, style = AppTypography.Body15.copy(fontSize = 16.sp), color = tint, modifier = Modifier.weight(1f))
                            // 오른쪽 작은 회색 글자(예: 조회 N · 상품 클릭 N)
                            item.sub?.let { Text(it, style = AppTypography.Sub13, color = AppColors.TextHint) }
                        }
                    }
                }
            }
        }
    }
}
