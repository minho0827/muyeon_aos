package com.muyeon.app.ui.style.category

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-10 종류 팝업 — 왼쪽 대분류 · 오른쪽 소분류([StyleCategoryPanes]). 고르면 바로 정해지고 닫힌다.
 *   뒤로 · 바깥 누르기 · 아래로 끌기는 이 팝업만 닫는다(태그 시트의 입력값은 ViewModel 에 있다).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleCategoryPickerSheet(
    state: StyleCategoryUiState,
    picked: String?,
    onPick: (String?) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(SHEET_FRACTION).testTag("style.categoryPicker")) {
            PickerHeader(canClear = picked != null, onClear = { onPick(null) }, onClose = onDismiss)
            HorizontalDivider(color = AppColors.Divider)
            PickerBody(state, picked, { onPick(it) }, onRetry, Modifier.weight(1f))
        }
    }
}

private const val SHEET_FRACTION = 0.75f

/** 상태마다 다른 부품 하나. */
@Composable
private fun PickerBody(state: StyleCategoryUiState, picked: String?, onPick: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier) = when (state) {
    StyleCategoryUiState.Loading -> PickerLoading(modifier)
    is StyleCategoryUiState.Content -> StyleCategoryPanes(state.tree, picked, onPick, modifier)
    StyleCategoryUiState.Error -> PickerError(state, picked, onPick, onRetry, modifier)
}

/** 제목 · [선택 안 함](고른 것이 없으면 자리만) · 닫기. */
@Composable
private fun PickerHeader(canClear: Boolean, onClear: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.style_tag_category), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.style_category_clear), style = AppTypography.Sub13, color = AppColors.TextSub,
            modifier = Modifier.fadeAlpha(if (canClear) 1f else 0f).clip(RoundedCornerShape(8.dp)).clickable(enabled = canClear, onClick = onClear)
                .padding(horizontal = 10.dp, vertical = 12.dp).testTag("style.categoryPicker.clear"),
        )
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose).testTag("style.categoryPicker.close"), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconM))
        }
    }
}

@Composable
private fun PickerLoading(modifier: Modifier) {
    val a11y = stringResource(R.string.style_category_loading)
    Box(modifier.fillMaxWidth().semantics { contentDescription = a11y }.testTag("style.categoryPicker.loading"), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppColors.Primary)
    }
}

/** 못 받음 — 안내 줄 + [다시 시도], 아래는 앱 기본 대분류(소분류 없이 고를 수 있다). */
@Composable
private fun PickerError(state: StyleCategoryUiState, picked: String?, onPick: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier) {
    Column(modifier.testTag("style.categoryPicker.error")) {
        Row(
            Modifier.fillMaxWidth().background(AppColors.SurfaceMuted).heightIn(min = 44.dp).padding(start = Dimensions.gutter, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.style_category_failed), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.common_retry), style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRetry).padding(12.dp).testTag("style.categoryPicker.retry"),
            )
        }
        StyleCategoryPanes(state.tree, picked, onPick, Modifier.weight(1f))
    }
}
