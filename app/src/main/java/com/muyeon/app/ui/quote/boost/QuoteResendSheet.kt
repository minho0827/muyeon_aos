package com.muyeon.app.ui.quote.boost

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import com.muyeon.app.ui.common.WriteExitDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonSwitch
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-17 조건 넓혀 다시 보내기 시트 — 지역 칩(시·도 추가 · 전국) · 성별 무관 · 비슷한 장르 → "새로 받을 강사님 n명" 바로 셈 →
 *   [취소] [500P로 보내기](같은 크기). 0명이면 위 칸 "조건에 맞는 새 강사님 없음" + 보내기 버튼 회색. 시스템 뒤로 = 닫기(보내는 중엔 안 닫힘).
 *   ★ 12-17 조건을 고른 채 닫으면(뒤로 · 바깥 · 내려 밀기 · [취소]) 나가기 팝업 3버튼 — 나가기(조건 남김) · 삭제하고 나가기 · 취소.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun QuoteResendSheet(
    ui: ResendSheetUi,
    region: String?,
    onChange: (ResendOptions) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    /** 닫기 요청(뒤로 · 바깥 · 내려 밀기 · [취소]) — 고른 조건이 있으면 VM 이 나가기 팝업을 띄운다. */
    onRequestClose: () -> Unit,
    onKeepAndClose: () -> Unit = {},
    onDiscardAndClose: () -> Unit = {},
    onCancelExit: () -> Unit = {},
) {
    val o = ui.options
    val base = ResendOptions.sidoOf(region)
    // 내려 밀기도 닫기 요청 — 조건을 골랐으면 시트는 그대로 두고 나가기 팝업.
    val sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { v ->
        when {
            v != SheetValue.Hidden -> true
            ui.sending -> false
            ui.options.widened -> { onRequestClose(); false }
            else -> true
        }
    })
    // 시스템 뒤로 · 바깥 누름은 시트를 먼저 내린 뒤 닫기 요청이 온다 — 팝업 [취소]면 시트를 다시 올린다.
    var wasAsking by remember { mutableStateOf(false) }
    LaunchedEffect(ui.confirmExit) {
        if (ui.confirmExit) wasAsking = true
        else if (wasAsking) { wasAsking = false; if (sheetState.targetValue == SheetValue.Hidden) sheetState.show() }
    }
    ModalBottomSheet(
        onDismissRequest = onRequestClose,
        sheetState = sheetState,
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().semantics { testTagsAsResourceId = true }.testTag("resend.sheet")) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter).padding(top = Dimensions.gutter),
                verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                    Text(stringResource(R.string.resend_title), style = AppTypography.Title20, color = AppColors.TextHead)
                    Text(stringResource(R.string.resend_sub), style = AppTypography.Sub13, color = AppColors.TextSub)
                }
                region?.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.resend_current_region, it), style = AppTypography.Sub13SemiBold, color = AppColors.TextBody) }
                Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                    Text(stringResource(R.string.resend_region_title), style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                        RegionChip(stringResource(R.string.resend_nationwide), o.nationwide, true, "resend.region.전국") { onChange(o.copy(nationwide = !o.nationwide)) }
                        ResendOptions.SIDO.filter { it != base }.forEach { sido ->
                            RegionChip(sido, !o.nationwide && sido in o.regions, !o.nationwide, "resend.region.$sido") { onChange(o.toggleRegion(sido)) }
                        }
                    }
                }
                SwitchLine(stringResource(R.string.resend_gender_any), o.genderAny, "resend.gender") { onChange(o.copy(genderAny = it)) }
                SwitchLine(stringResource(R.string.resend_similar_genres), o.similarGenres, "resend.similar") { onChange(o.copy(similarGenres = it)) }
            }
            Column(Modifier.padding(Dimensions.gutter), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
                PreviewBox(ui.preview, onRetry)
                val p = (ui.preview as? PointsUiState.Content)?.data
                val none = p != null && p.newRecipients <= 0
                // 0명이면 위 칸에 "조건에 맞는 새 강사님 없음" · 버튼은 회색(반 칸 버튼에 긴 글이 잘리지 않게 문구는 위 칸으로).
                val label = when {
                    p != null && p.cost <= 0 -> stringResource(R.string.resend_send_free)
                    else -> stringResource(R.string.resend_send, PointsFormat.number(p?.cost ?: com.muyeon.app.ui.points.rememberPointCosts().cost(com.muyeon.app.ui.points.PointCostTable.LESSON_REQUEST_BROADCAST)))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                    BoostButton(stringResource(R.string.resend_cancel), false, !ui.sending, "resend.cancel", Modifier.weight(1f), height = 52.dp, onClick = onRequestClose)
                    BoostButton(label, true, p != null && !none && !ui.sending, "resend.send", Modifier.weight(1f), height = 52.dp, onClick = onSend)
                }
            }
        }
        // ★ 12-17 나가기 팝업 3버튼(공통 WriteExitDialog) — 시트 위에 뜨게 시트 안에서 그린다.
        if (ui.confirmExit) WriteExitDialog(onKeepAndLeave = onKeepAndClose, onDeleteAndLeave = onDiscardAndClose, onDismiss = onCancelExit)
    }
}

/** 시·도 칩 — 높이 36 · 최소 너비 56 고정. 고름 = OR50 바탕 + OR500 테두리. */
@Composable
private fun RegionChip(text: String, on: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Text(
        text, style = if (on) AppTypography.Chip14Selected else AppTypography.Chip14, maxLines = 1, textAlign = TextAlign.Center,
        color = when { !enabled -> AppColors.TextDisabled; on -> MuyeonTone.OR800; else -> AppColors.TextBody },
        modifier = Modifier.testTag(tag).height(36.dp).width(if (text.length > 2) 64.dp else 56.dp).clip(shape)
            .background(if (on) MuyeonTone.OR50 else AppColors.Surface)
            .border(1.dp, if (on) MuyeonTone.OR500 else AppColors.ChipBorder, shape)
            .semantics { role = Role.Checkbox; toggleableState = androidx.compose.ui.state.ToggleableState(on) }
            .clickable(enabled = enabled, onClick = onClick).wrapContentHeight(),
    )
}

@Composable
private fun SwitchLine(text: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).testTag(tag).clickable { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = AppTypography.Body15Medium, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        MuyeonSwitch(on, onChange, label = text)
    }
}

/** 새로 받을 강사님 수 — 4상태(조건 없음 · 세는 중 · n명 · 실패+다시 시도). */
@Composable
private fun PreviewBox(preview: PointsUiState<ResendPreview>, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).background(MuyeonTone.OR50, RoundedCornerShape(Dimensions.spacingM)).padding(horizontal = Dimensions.spacingL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (text, color) = when (preview) {
            PointsUiState.Empty -> stringResource(R.string.resend_pick_hint) to AppColors.TextSub
            PointsUiState.Loading -> stringResource(R.string.resend_preview_loading) to AppColors.TextSub
            is PointsUiState.Content -> if (preview.data.newRecipients <= 0) stringResource(R.string.resend_none) to AppColors.TextSub
                else stringResource(R.string.resend_preview, PointsFormat.number(preview.data.newRecipients.toLong())) to MuyeonTone.OR900
            is PointsUiState.Error -> stringResource(R.string.resend_preview_error) to AppColors.TextSub
        }
        Text(text, style = AppTypography.Body15Medium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("resend.preview"))
        if (preview is PointsUiState.Error) Text(
            stringResource(R.string.boost_retry), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700,
            modifier = Modifier.clickable(onClick = onRetry).padding(8.dp),
        )
    }
}
