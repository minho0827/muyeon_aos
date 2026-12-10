package com.muyeon.app.ui.style.tag

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.style.components.StyleBrandLogo
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 누르면 팝업이 열리는 한 줄 칸 — 회색 바탕 · 오른쪽 화살표. 종류와 브랜드가 같이 쓴다. */
@Composable
internal fun TagSelectBox(onClick: () -> Unit, tag: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).clickable(role = Role.Button, onClick = onClick).padding(12.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = AppColors.TextSub, modifier = Modifier.size(Dimensions.iconM))
    }
}

/** 라벨 + 회색 "선택". */
@Composable
internal fun OptionalHeader(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = AppTypography.Sub13, color = AppColors.TextHead)
        Text(stringResource(R.string.style_logo_optional), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

/** 64dp 사진 칸 — 비었으면 [addLabel] 칸(누르면 고르기), 있으면 미리보기 + X. 로고·상품 사진이 같이 쓴다. */
@Composable
internal fun ImageSlot(url: String?, uploading: Boolean, addLabel: String, onPick: () -> Unit, onRemove: () -> Unit, tag: String) {
    Box(Modifier.size(64.dp)) {
        if (url != null) {
            StyleBrandLogo(url, 64.dp)
            Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).background(AppColors.TextHead.copy(alpha = 0.7f), CircleShape)
                    .clickable(onClick = onRemove).testTag("$tag.remove"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, stringResource(R.string.common_delete), tint = AppColors.Surface, modifier = Modifier.size(14.dp)) }
        } else {
            Column(
                Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted)
                    .border(1.dp, AppColors.DividerStrong, RoundedCornerShape(10.dp))
                    .clickable(enabled = !uploading, onClick = onPick).testTag("$tag.add"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                if (uploading) CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.Primary, strokeWidth = 2.dp)
                else {
                    Icon(Icons.Filled.AddPhotoAlternate, null, tint = AppColors.TextSub, modifier = Modifier.size(20.dp))
                    Text(addLabel, style = AppTypography.Caption12, color = AppColors.TextSub)
                }
            }
        }
    }
}
