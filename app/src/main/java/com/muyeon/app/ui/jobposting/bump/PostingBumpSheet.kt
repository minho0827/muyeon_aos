package com.muyeon.app.ui.jobposting.bump

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-17 끌어올리기 확인 시트(★ 12-17 A안 S3 · C7 · C9 · C33 포인트 사용 확인) — "300P 사용" · 공고 제목 ·
 *   "목록 맨 위 · 24시간 강조" · 회색 칸 [보유 포인트 1,000P → 700P] · 규칙 · [취소] [끌어올리기](같은 크기 — 컴포넌트 크기 규칙 · ★ 12-18 제목이 "300P 사용"이라 버튼은 짧게, 두 줄 잘림 막음).
 *   시스템 뒤로 · 바깥 누름 = [취소]. 보내는 중에는 닫히지 않고 두 버튼 모두 막힌다.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun PostingBumpSheet(ui: BumpSheetUi, onConfirm: () -> Unit, onDismiss: () -> Unit, onRetryBalance: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !ui.sending }),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("bump.sheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Text(stringResource(R.string.bump_sheet_title, PointsFormat.number(ui.target.cost)), style = AppTypography.Title20, color = AppColors.TextHead)
                Text(ui.target.title, style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(stringResource(R.string.bump_sheet_effect), style = AppTypography.Body14SemiBold, color = MuyeonTone.OR900)
            Row(
                Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(Dimensions.spacingM)).padding(Dimensions.spacingL),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.bump_sheet_balance_label), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
                CostLine(ui, onRetryBalance)
            }
            Text(stringResource(R.string.bump_sheet_rule), style = AppTypography.Caption12, color = AppColors.TextSub)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                SheetButton(SheetAction(stringResource(R.string.bump_sheet_cancel), primary = false, onClick = onDismiss), Modifier.weight(1f).testTag("bump.cancel"), enabled = !ui.sending)
                SheetButton(SheetAction(stringResource(R.string.bump_sheet_confirm), primary = true, onClick = onConfirm), Modifier.weight(1f).testTag("bump.confirm"), enabled = !ui.sending)
            }
        }
    }
}

/** 비용 줄 — 보유 포인트 4상태별 한 줄. */
@Composable
private fun CostLine(ui: BumpSheetUi, onRetry: () -> Unit) {
    val cost = PointsFormat.number(ui.target.cost)
    when (val b = ui.balance) {
        PointsUiState.Loading -> CostText(stringResource(R.string.bump_sheet_balance_loading))
        is PointsUiState.Content -> CostText(
            stringResource(R.string.bump_sheet_balance_change, PointsFormat.number(b.data), PointsFormat.number((b.data - ui.target.cost).coerceAtLeast(0))),
            Modifier.testTag("bump.cost"),
        )
        PointsUiState.Empty -> CostText(stringResource(R.string.bump_sheet_cost_only, cost))
        is PointsUiState.Error -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            CostText(stringResource(R.string.bump_sheet_balance_error))
            Text(
                stringResource(R.string.boost_retry), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700,
                modifier = Modifier.height(Dimensions.iconL).clickable(onClick = onRetry),
            )
        }
    }
}

@Composable
private fun CostText(text: String, modifier: Modifier = Modifier) =
    Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
