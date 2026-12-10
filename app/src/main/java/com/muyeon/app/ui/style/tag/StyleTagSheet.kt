package com.muyeon.app.ui.style.tag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.style.StyleLogoSlot
import com.muyeon.app.ui.style.StyleTagSheetState
import com.muyeon.app.ui.style.category.StyleCategoryUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleBrand

/**
 * ★ 2026-12-05 상품 태그 입력 시트 — 브랜드 · 상품 이름(둘 중 하나 필수) · 쇼핑몰 주소(필수) → [붙이기].
 *   ★ 12-10 칸마다 컴포넌트 하나(Tag…Field). 이 파일은 순서만 정한다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleTagSheet(
    state: StyleTagSheetState,
    brands: List<StyleBrand>,
    logo: StyleLogoSlot,
    brandActions: TagBrandActions,
    categories: StyleCategoryUiState,
    onPickCategory: (String?) -> Unit,
    onRetryCategories: () -> Unit,
    onName: (String) -> Unit,
    onPickProduct: () -> Unit,
    onRemoveProduct: () -> Unit,
    onPrice: (String) -> Unit,
    onUrl: (String) -> Unit,
    onUrlBlur: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    // ★ 12-05 키보드가 가격·주소 칸을 가리지 않게 — 시트가 키보드 높이만큼 비키고, 안은 스크롤
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Text(stringResource(R.string.style_tag_editor_title), style = AppTypography.Title18, color = AppColors.TextHead)
            TagCategoryField(categories, state.category, onPickCategory, onRetryCategories)
            TagBrandField(state, brands, logo, brandActions)
            TagNameField(state.name, onName)
            TagPhotoField(state.productImage, state.productUploading, onPickProduct, onRemoveProduct)
            TagPriceField(state.price, onPrice)
            TagUrlField(state, onUrl, onUrlBlur)
            state.errorRes?.let { Text(stringResource(it), style = AppTypography.Sub13, color = AppColors.Danger) }
            TagSaveBar(editing = state.tagIndex != null, saving = state.saving, linkBroken = state.linkBroken, onSave = onSave, onDelete = onDelete)
        }
    }
}
