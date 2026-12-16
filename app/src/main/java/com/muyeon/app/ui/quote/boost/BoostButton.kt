package com.muyeon.app.ui.quote.boost

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-17 같은 줄 버튼(높이 고정 · 너비는 부모가 weight 로 같게) — 주 = OR500 바탕 흰 글자, 보조 = OR50 바탕 OR800 글자,
 *   막힘 = 회색. 글자가 길면 한 줄 말줄임(글자 크기는 줄이지 않는다).
 */
@Composable
fun BoostButton(text: String, primary: Boolean, enabled: Boolean, tag: String, modifier: Modifier = Modifier, height: Dp = 44.dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val bg = when { !enabled -> AppColors.SurfaceMuted; primary -> MuyeonTone.OR500; else -> MuyeonTone.OR50 }
    val line = when { !enabled -> AppColors.Divider; primary -> MuyeonTone.OR500; else -> MuyeonTone.OR200 }
    val fg = when { !enabled -> AppColors.TextDisabled; primary -> AppColors.TextOnPrimary; else -> MuyeonTone.OR800 }
    Text(
        text, style = AppTypography.Body14SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        modifier = modifier.testTag(tag).height(height).clip(shape).background(bg).border(1.dp, line, shape)
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp).wrapContentHeight(),
    )
}
