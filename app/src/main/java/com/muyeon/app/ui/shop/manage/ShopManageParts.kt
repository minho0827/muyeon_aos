package com.muyeon.app.ui.shop.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopManageStatus

/** 운영자 잠금(읽기 전용)일 때 true — 칩 · 버튼을 끈다. 수정 화면이 제공한다. */
internal val LocalManageReadOnly = androidx.compose.runtime.staticCompositionLocalOf { false }

/** 상태 이름(판매중 · 품절 · 숨김). */
@Composable
internal fun statusName(s: ShopManageStatus): String = stringResource(ShopManageListViewModel.statusRes(s))

/** 둥근 칩 — iOS ShopPill 과 같다(높이 32 · 13sp · 고르면 검정 채움, 아니면 연회색 바탕 + 선). */
@Composable
internal fun ShopManagePill(text: String, on: Boolean, tag: String, enabled: Boolean = !LocalManageReadOnly.current, onClick: () -> Unit) {
    Box(
        Modifier.height(32.dp).clip(CircleShape)
            .background(if (on) AppColors.TextHead else AppColors.SurfaceMuted)
            .border(1.dp, if (on) Color.Transparent else AppColors.Divider, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { selected = on; role = Role.Button }
            .testTag(tag)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) Color.White else AppColors.TextBody, maxLines = 1)
    }
}

/** 검색 칸 — iOS ShopSearchField(캡슐 · 높이 42 · 돋보기 · 지우기 X). */
@Composable
internal fun ShopManageSearchField(text: String, hint: String, tag: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    Row(
        modifier.fillMaxWidth().height(42.dp).clip(CircleShape).background(AppColors.SurfaceMuted).padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = AppColors.TextHint, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text(hint, style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1)
            BasicTextField(
                text, { onChange(it.take(120)) }, singleLine = true, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.TextHead),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag(tag),
            )
        }
        if (text.isNotEmpty()) {
            Box(Modifier.size(28.dp).clip(CircleShape).clickable { onChange("") }, Alignment.Center) {
                Icon(Icons.Rounded.Close, stringResource(R.string.common_close), tint = AppColors.TextHint, modifier = Modifier.size(14.dp))
            }
        }
    }
}
