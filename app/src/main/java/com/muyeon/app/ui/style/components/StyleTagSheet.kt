package com.muyeon.app.ui.style.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.style.StyleTagSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleLimits

/**
 * ★ 2026-12-05 상품 태그 입력 시트 — 브랜드 · 상품 이름(둘 중 하나 필수) · 쇼핑몰 주소(필수) → [붙이기].
 *   고치기면 [태그 지우기]도.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleTagSheet(
    state: StyleTagSheetState,
    onBrand: (String) -> Unit,
    onName: (String) -> Unit,
    onUrl: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Text(stringResource(R.string.style_tag_editor_title), style = AppTypography.Title18, color = AppColors.TextHead)
            FormFieldHeader(stringResource(R.string.style_tag_brand))
            FormTextField(state.brand, onBrand, stringResource(R.string.style_tag_brand), max = StyleLimits.BRAND_MAX, tag = "style.tag.brand")
            FormFieldHeader(stringResource(R.string.style_tag_name))
            FormTextField(state.name, onName, stringResource(R.string.style_tag_name), max = StyleLimits.NAME_MAX, tag = "style.tag.name")
            FormFieldHeader(stringResource(R.string.style_tag_url), required = true)
            FormTextField(state.url, onUrl, "https://", max = StyleLimits.URL_MAX, tag = "style.tag.url", keyboardType = KeyboardType.Uri)
            state.errorRes?.let { Text(stringResource(it), style = AppTypography.Sub13, color = AppColors.Danger) }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS), modifier = Modifier.padding(top = Dimensions.spacingS, bottom = Dimensions.spacingL)) {
                if (state.tagIndex != null) SheetButton(SheetAction(stringResource(R.string.style_tag_delete), false, onDelete), Modifier.weight(1f))
                SheetButton(SheetAction(stringResource(R.string.style_tag_save), true, onSave), Modifier.weight(1f))
            }
        }
    }
}
