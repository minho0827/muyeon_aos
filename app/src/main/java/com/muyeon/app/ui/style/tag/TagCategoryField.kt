package com.muyeon.app.ui.style.tag

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.muyeon.app.R
import com.muyeon.app.ui.style.category.StyleCategoryPickerSheet
import com.muyeon.app.ui.style.category.StyleCategoryUiState
import com.muyeon.app.ui.style.category.pathText
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-10 종류 칸 — [종류 | 고른 값 또는 '선택' | 화살표]. 누르면 종류 팝업 하나.
 */
@Composable
fun TagCategoryField(state: StyleCategoryUiState, picked: String?, onPick: (String?) -> Unit, onRetry: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val value = state.tree.pathText(picked)
    TagSelectBox(onClick = { open = true }, tag = "style.tag.category") {
        Text(stringResource(R.string.style_tag_category), style = AppTypography.Body15, color = AppColors.TextHead)
        Text(
            value ?: stringResource(R.string.style_tag_category_pick), style = AppTypography.Body15, textAlign = TextAlign.End,
            color = if (value == null) AppColors.TextSub else AppColors.TextHead,
            modifier = Modifier.weight(1f).padding(horizontal = Dimensions.spacingS).testTag("style.tag.category.value"),
        )
    }
    if (open) StyleCategoryPickerSheet(state, picked, onPick = { open = false; onPick(it) }, onRetry = onRetry, onDismiss = { open = false })
}
