package com.muyeon.app.ui.chat.deposit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.height
import com.muyeon.app.ui.common.MuyeonSize
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.MuyeonLayout
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.domain.model.deposit.DepositRules

/**
 * ★ 2026-12-14 강사 예약금 설정 창(아래에서 올라오는 시트) — 4상태를 따로 그린다:
 *  불러오는 중([DepositSheetLoading]) · 내용([DepositSheetContent]) · 빈([DepositSheetEmpty]) · 오류([DepositSheetError]).
 *  상태 없는 그리기만 — 값·동작은 [ChatDepositViewModel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositSettingSheet(
    state: DepositSheetUiState,
    /** 방 상세 deposit.lessonFee(견적 회당 금액) — 있으면 1회 레슨비·레슨 날 받을 금액 줄. */
    lessonFee: Int?,
    onPick: (Int) -> Unit,
    onConsent: (Boolean) -> Unit,
    onViewTerms: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sending = (state as? DepositSheetUiState.Content)?.sending == true
    // 보내는 중에는 끌어 내려 닫히지 않게 한다(결과를 받은 뒤 VM 이 닫는다).
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !sending })
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MuyeonColors.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = MuyeonLayout.gutter).padding(bottom = 20.dp).testTag("deposit.sheet"),
        ) {
            Text(
                stringResource(R.string.deposit_sheet_title), color = MuyeonColors.textHead,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp,
            )
            when (state) {
                DepositSheetUiState.Loading -> DepositSheetLoading()
                is DepositSheetUiState.Content -> DepositSheetContent(state, lessonFee, onPick, onConsent, onViewTerms, onSend)
                DepositSheetUiState.Empty -> DepositSheetEmpty(onDismiss)
                is DepositSheetUiState.Error -> DepositSheetError(state.message, onRetry)
            }
        }
    }
}

@Composable
fun DepositSheetLoading() {
    Box(Modifier.fillMaxWidth().heightIn(min = 180.dp).testTag("deposit.sheet.loading"), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun DepositSheetEmpty(onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp).testTag("deposit.sheet.empty"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.deposit_sheet_empty), color = MuyeonColors.textSub, textAlign = TextAlign.Center,
            fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 21.sp,
        )
        SheetButton(stringResource(R.string.common_close), enabled = true, filled = false, onClick = onClose, tag = "deposit.sheet.close", modifier = Modifier.padding(top = 24.dp))
    }
}

@Composable
fun DepositSheetError(message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp).testTag("deposit.sheet.error"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.deposit_sheet_error), color = MuyeonColors.textHead, textAlign = TextAlign.Center,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp,
        )
        message?.let {
            Text(it, color = MuyeonColors.textSub, textAlign = TextAlign.Center, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        }
        SheetButton(stringResource(R.string.common_retry), enabled = true, filled = true, onClick = onRetry, tag = "deposit.sheet.retry", modifier = Modifier.padding(top = 24.dp))
    }
}

@Composable
fun DepositSheetContent(
    c: DepositSheetUiState.Content,
    lessonFee: Int?,
    onPick: (Int) -> Unit,
    onConsent: (Boolean) -> Unit,
    onViewTerms: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag("deposit.sheet.content")) {
        Text(
            stringResource(R.string.deposit_sheet_desc), color = MuyeonColors.textSub,
            fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp),
        )
        // 칩 — 고를 수 있는 값만(1만·2만·3만 중).
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(MuyeonSize.chipGap)) {
            c.options.choices.forEach { v ->
                AmountChip(v, selected = v == c.selected, enabled = !c.sending, onClick = { onPick(v) }, modifier = Modifier.weight(1f))
            }
        }
        val amount = c.selected
        if (amount == null) {
            Text(
                stringResource(R.string.deposit_sheet_pick), color = MuyeonColors.hint,
                fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 14.dp),
            )
        } else {
            DepositBreakdown(amount, c.options.feeRate, lessonFee)
        }
        if (c.consentRequired) {
            ConsentRow(c.consentChecked, enabled = !c.sending, onConsent = onConsent, onView = { onViewTerms(c.options.consentDocKey) })
        }
        SheetButton(
            stringResource(R.string.deposit_sheet_send), enabled = c.canSend, filled = true, loading = c.sending,
            onClick = onSend, tag = "deposit.sheet.send", modifier = Modifier.padding(top = 20.dp),
        )
    }
}

/** 고른 금액 아래 개조식 줄 — 1회 레슨비(있을 때) · 지금 받는 예약금 · 레슨 날 받을 금액 · 정산 예정. */
@Composable
fun DepositBreakdown(amount: Int, feeRate: Double, lessonFee: Int?) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lessonFee?.let { BreakdownLine(stringResource(R.string.deposit_sheet_line_fee), it) }
        BreakdownLine(stringResource(R.string.deposit_sheet_line_now), amount)
        DepositRules.remaining(lessonFee, amount)?.let { BreakdownLine(stringResource(R.string.deposit_sheet_line_remaining), it) }
        BreakdownLine(stringResource(R.string.deposit_sheet_line_net), DepositRules.netAmount(amount, feeRate), strong = true)
        Text(
            stringResource(R.string.deposit_sheet_net_note, feePercent(feeRate)), color = MuyeonColors.textSub,
            fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
        )
    }
}

private fun feePercent(rate: Double): String {
    val p = rate * 100
    return if (p % 1.0 == 0.0) p.toInt().toString() else String.format(java.util.Locale.KOREA, "%.1f", p)
}

@Composable
private fun BreakdownLine(label: String, value: Int, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MuyeonColors.textSub, fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.deposit_sheet_amount, HomeLabels.won(value)),
            color = if (strong) MuyeonTone.OR700 else MuyeonColors.textHead,
            fontFamily = customFontFamily, fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp,
        )
    }
}

@Composable
private fun AmountChip(value: Int, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(MuyeonSize.chipRadius)
    Box(
        modifier.height(MuyeonSize.chipHeight).clip(shape)
            .background(if (selected) MuyeonTone.OR50 else Color.White)
            .border(if (selected) MuyeonSize.highlightRing else 1.dp, if (selected) MuyeonTone.OR500 else MuyeonColors.border, shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .testTag("deposit.chip.$value"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.deposit_sheet_chip, HomeLabels.won(value)),
            color = if (selected) MuyeonTone.OR700 else MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = MuyeonSize.chipText, lineHeight = 20.sp,
        )
    }
}

@Composable
private fun ConsentRow(checked: Boolean, enabled: Boolean, onConsent: (Boolean) -> Unit, onView: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(enabled = enabled, role = Role.Checkbox) { onConsent(!checked) }.testTag("deposit.sheet.consent"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked, onCheckedChange = null, enabled = enabled,
                colors = CheckboxDefaults.colors(checkedColor = MuyeonTone.OR500, uncheckedColor = MuyeonColors.chevron),
            )
            Text(
                stringResource(R.string.deposit_sheet_consent), color = MuyeonColors.textHead,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        Text(
            stringResource(R.string.deposit_sheet_consent_view), color = MuyeonColors.textSub,
            fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 17.sp,
            modifier = Modifier.clickable(onClick = onView).padding(horizontal = 8.dp, vertical = 10.dp).testTag("deposit.sheet.terms"),
        )
    }
}

@Composable
internal fun SheetButton(
    text: String,
    enabled: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    /** 크기 규칙 — BOTTOM(화면·시트 아래 주 버튼 52/12/16 Bold) · CARD(카드 안 버튼 44/10/15 SemiBold). */
    size: DepositButtonSize = DepositButtonSize.BOTTOM,
) {
    val card = size == DepositButtonSize.CARD
    val shape = RoundedCornerShape(if (card) MuyeonSize.cardButtonRadius else MuyeonSize.bottomButtonRadius)
    val canTap = enabled && !loading
    // 색 규칙(톤온톤): 주 = OR500 채움(눌림 OR600) · 보조 = 흰 바탕 + OR200 테두리 + OR800 글자.
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    Box(
        modifier.fillMaxWidth().height(if (card) MuyeonSize.cardButtonHeight else MuyeonSize.bottomButtonHeight).clip(shape)
            .background(if (filled) (if (enabled || loading) (if (pressed) MuyeonTone.OR600 else MuyeonTone.OR500) else MuyeonColors.placeholder) else (if (pressed) MuyeonTone.OR50 else Color.White))
            .then(if (filled) Modifier else Modifier.border(1.dp, MuyeonTone.OR200, shape))
            .clickable(interactionSource = press, indication = null, enabled = canTap, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(
                text, color = if (filled) (if (enabled) Color.White else MuyeonColors.hint) else MuyeonTone.OR800,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontFamily = customFontFamily, fontWeight = if (card) FontWeight.SemiBold else FontWeight.Bold,
                fontSize = if (card) MuyeonSize.cardButtonText else MuyeonSize.bottomButtonText, lineHeight = 20.sp,
            )
        }
    }
}

enum class DepositButtonSize { BOTTOM, CARD }
