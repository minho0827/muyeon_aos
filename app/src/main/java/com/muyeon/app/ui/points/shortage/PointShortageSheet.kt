package com.muyeon.app.ui.points.shortage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.PointCoin
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.points.QuickMission

/**
 * ★ 2026-12-16 "모으기 먼저" 시트(시안 short) — 'nP 부족' · '견적 보내기 200P · 보유 50P' · 빠른 미션(순서대로 +nP) · 합계 · [취소] [포인트 모으기].
 *   [label] = 하던 일 이름(서버 기능 코드로 못 고르면 화면이 준 이름).
 */
@Composable
fun PointShortageHost(state: PointShortageState, fallbackLabel: String) {
    val s = state.shortage ?: return
    val label = PointShortageState.featureLabel(s.feature)?.let { stringResource(it) }
        ?: s.label ?: fallbackLabel.ifBlank { stringResource(R.string.points_feature_default) }
    PointShortageSheet(s, label, onCollect = { state.collect(label) }, onDismiss = state::dismiss)
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PointShortageSheet(shortage: PointShortage, label: String, onCollect: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("points.shortSheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Text(stringResource(R.string.points_short_title, PointsFormat.number(shortage.shortfall)), style = AppTypography.Title20, color = AppColors.TextHead)
                Text(
                    stringResource(R.string.points_short_sub, label, PointsFormat.number(shortage.required), PointsFormat.number(shortage.balance)),
                    style = AppTypography.Sub13, color = AppColors.TextSub,
                )
            }
            if (shortage.quick.isNotEmpty()) QuickList(shortage.quick, shortage.quickTotal)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                SheetButton(SheetAction(stringResource(R.string.points_short_cancel), primary = false, onClick = onDismiss), Modifier.weight(1f))
                SheetButton(SheetAction(stringResource(R.string.points_short_collect), primary = true, onClick = onCollect), Modifier.weight(1f).testTag("points.shortCollect"))
            }
        }
    }
}

@Composable
private fun QuickList(quick: List<QuickMission>, total: Long) {
    Column(
        Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(Dimensions.cardRadius)).padding(Dimensions.spacingL),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.points_short_quick), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.points_short_quick_total, PointsFormat.number(total)), style = AppTypography.Body14SemiBold, color = AppColors.Primary, modifier = Modifier.testTag("points.shortTotal"))
        }
        quick.forEach { q ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                PointCoin(size = Dimensions.iconM)
                Text(q.title, style = AppTypography.Body14, color = AppColors.TextBody, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.points_short_quick_amount, PointsFormat.number(q.amount)), style = AppTypography.Body14SemiBold, color = AppColors.Primary)
            }
        }
    }
}
