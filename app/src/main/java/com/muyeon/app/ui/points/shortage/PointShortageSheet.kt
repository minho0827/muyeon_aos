package com.muyeon.app.ui.points.shortage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointShortage

/**
 * ★ 2026-12-16 "모으기 먼저" 시트 — 'nP 부족' · '견적 보내기 200P · 보유 50P' · [포인트 모으기].
 *   ★ 12-17 A안(S1): 빠른 미션 목록 · [취소] 뺌(닫기 = 바깥 누름 · 내려 밀기 · 뒤로).
 *   [label] = 하던 일 이름(서버 기능 코드로 못 고르면 화면이 준 이름).
 */
@Composable
fun PointShortageHost(state: PointShortageState, fallbackLabel: String) {
    val s = state.shortage ?: return
    val label = PointShortageState.featureLabel(s.feature)?.let { stringResource(it) }
        ?: s.label ?: fallbackLabel.ifBlank { stringResource(R.string.points_feature_default) }
    val canBuy = com.muyeon.app.ui.points.purchase.rememberPurchaseVisible()
    PointShortageSheet(s, label, onCollect = { state.collect(label) }, onDismiss = state::dismiss, onBuy = if (canBuy) ({ state.buy(label) }) else null)
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PointShortageSheet(shortage: PointShortage, label: String, onCollect: () -> Unit, onDismiss: () -> Unit, onBuy: (() -> Unit)? = null) {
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
            // ★ 12-17 A안(S1) — 미션 목록은 혜택 화면에만. 모자란 금액 + [포인트 모으기] + (구매 스위치 켜짐이면) 글자 버튼 [포인트 구매].
            SheetButton(SheetAction(stringResource(R.string.points_short_collect), primary = true, onClick = onCollect), Modifier.fillMaxWidth().testTag("points.shortCollect"))
            // ★ 12-17 A안(S1) 글자 버튼 [포인트 구매] — 구매 스위치가 켜져 있을 때만.
            onBuy?.let { buy ->
                Text(
                    stringResource(R.string.purchase_entry), style = AppTypography.Body14SemiBold, color = com.muyeon.app.ui.common.MuyeonTone.OR800,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = buy).padding(vertical = Dimensions.spacingS).testTag("points.shortBuy"),
                )
            }
        }
    }
}
