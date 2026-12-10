package com.muyeon.app.ui.quote.price.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.ThousandsCommaTransformation
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.quote.QuoteFieldLabel
import com.muyeon.app.ui.quote.price.HallFee
import com.muyeon.app.ui.quote.price.PriceUnit
import com.muyeon.app.ui.quote.price.QuotePriceHint
import com.muyeon.app.ui.quote.price.QuotePriceHintApi
import com.muyeon.app.ui.quote.price.QuotePriceInput
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import org.koin.compose.koinInject

/**
 * ★ 2026-12-09 견적 금액 칸 부품 — 보내기 시트(QuoteRespondSheet)·고치기 시트(QuoteResponseEditSheet)가 같이 쓴다.
 *  [QuotePriceSection] = 단위 칩 + 금액 칸 + 금액 안내 줄 + 홀비 칩 + 금액 메모.
 */

/** 금액 칸 상태 — 금액(숫자만) · 단위 · 메모 · 홀비. */
@Stable
class QuotePriceFormState(initial: QuotePriceInput) {
    var amountText by mutableStateOf(initial.amount?.toString().orEmpty())
    var unit by mutableStateOf(initial.unit)
    var memo by mutableStateOf(initial.memo.take(QuotePriceInput.MEMO_MAX))
    var hallFee by mutableStateOf(initial.hallFee)

    val amount: Int? get() = amountText.toIntOrNull()

    /** 같은 칩을 다시 누르면 고른 것을 푼다. */
    fun toggleHallFee(h: HallFee) { hallFee = if (hallFee == h) null else h }

    fun input(): QuotePriceInput = QuotePriceInput(amount, unit, memo.trim(), hallFee)

    companion object {
        /** 화면이 다시 만들어져도 쓰던 금액을 잃지 않게. */
        val Saver = androidx.compose.runtime.saveable.listSaver<QuotePriceFormState, String?>(
            save = { listOf(it.amountText, it.unit.code, it.memo, it.hallFee?.code) },
            restore = { v -> QuotePriceFormState(QuotePriceInput(v[0]?.toIntOrNull(), PriceUnit.of(v[1]), v[2].orEmpty(), HallFee.of(v[3]))) },
        )
    }
}

@Composable
fun rememberQuotePriceFormState(initial: QuotePriceInput = QuotePriceInput(null)): QuotePriceFormState =
    remember { QuotePriceFormState(initial) }

/** 같은 장르 금액 안내 — 요청 id 가 없거나 실패·null 이면 null(안내 줄·카드 숨김). */
@Composable
fun rememberQuotePriceHint(quoteId: Int?, api: QuotePriceHintApi = koinInject()): State<QuotePriceHint?> =
    produceState<QuotePriceHint?>(null, quoteId) { value = quoteId?.takeIf { it > 0 }?.let { api.hint(it) } }

/** "4~5만 원" / "4만 원". */
@Composable
fun QuotePriceHint.rangeLabel(): String {
    val single = stringResource(R.string.quote_price_hint_single, lowMan)
    val range = highMan?.let { stringResource(R.string.quote_price_hint_range, lowMan, it) }
    return range ?: single
}

/** 금액 묶음 — 보내기·고치기 시트에 그대로 넣는다. */
@Composable
fun QuotePriceSection(state: QuotePriceFormState, hint: QuotePriceHint?, amountFocus: FocusRequester) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuoteFieldLabel(stringResource(R.string.quote_price_label))
            PriceUnitChips(state.unit) { state.unit = it }
            PriceAmountField(state.amountText, state.unit, amountFocus) { state.amountText = it }
            hint?.let { PriceHintLine(it) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuoteFieldLabel(stringResource(R.string.quote_hall_fee_label))
            HallFeeChips(state.hallFee, state::toggleHallFee)
            Text(stringResource(R.string.quote_hall_fee_help), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        PriceNoteField(state.memo) { state.memo = it }
    }
}

/** [회당][한 달][전체] — 앱 칩(ChipRow) 그대로. */
@Composable
fun PriceUnitChips(selected: PriceUnit, onSelect: (PriceUnit) -> Unit) {
    ChipRow(
        options = PriceUnit.entries.map { ChipOption(it.code, stringResource(it.chip)) },
        selected = selected.code,
        onSelect = { onSelect(PriceUnit.of(it)) },
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.testTag("quotePrice.unit"),
    )
}

/** 금액 칸 — 왼쪽 단위 글자 · 오른쪽 '원' · 금액은 오른쪽 정렬 굵게(쉼표는 보이기만). */
@Composable
fun PriceAmountField(amountText: String, unit: PriceUnit, focus: FocusRequester, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = amountText,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(AMOUNT_MAX_DIGITS)) },
        leadingIcon = { Text(stringResource(unit.chip), style = AppTypography.Chip14, color = AppColors.TextSub) },
        trailingIcon = { Text(stringResource(R.string.quote_price_won), style = AppTypography.Chip14, color = AppColors.TextSub) },
        placeholder = {
            Text(
                stringResource(R.string.quote_price_amount_placeholder), style = AppTypography.Body14, color = AppColors.TextHint,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
        },
        textStyle = AppTypography.Section16.copy(textAlign = TextAlign.End, color = AppColors.TextHead),
        visualTransformation = ThousandsCommaTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AppColors.Primary, unfocusedBorderColor = AppColors.ChipBorder),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("quotePrice.amount"),
    )
}

/** "같은 장르 평균 · 회당 4~5만 원" — 안내가 있을 때만 부른다. */
@Composable
fun PriceHintLine(hint: QuotePriceHint) {
    Text(
        stringResource(R.string.quote_price_hint_line, hint.rangeLabel()),
        style = AppTypography.Caption12, color = AppColors.TextHint,
        modifier = Modifier.testTag("quotePrice.hint"),
    )
}

/** [포함][별도][필요 없음] — 처음엔 아무것도 안 골라져 있다. 고른 칩을 다시 누르면 풀린다. */
@Composable
fun HallFeeChips(selected: HallFee?, onToggle: (HallFee) -> Unit) {
    ChipRow(
        options = HallFee.entries.map { ChipOption(it.code, stringResource(it.chip)) },
        selected = selected?.code.orEmpty(),
        onSelect = { code -> HallFee.of(code)?.let(onToggle) },
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.testTag("quotePrice.hallFee"),
    )
}

/** 금액 메모(선택 · 40자) — 회원 카드 '메모' 줄로 보인다. */
@Composable
fun PriceNoteField(memo: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        QuoteFieldLabel(stringResource(R.string.quote_price_memo_label))
        OutlinedTextField(
            value = memo,
            onValueChange = { onChange(it.replace("\n", " ").take(QuotePriceInput.MEMO_MAX)) },
            placeholder = { Text(stringResource(R.string.quote_price_memo_placeholder), style = AppTypography.Body14, color = AppColors.TextHint) },
            textStyle = AppTypography.Body15.copy(color = AppColors.TextHead),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AppColors.Primary, unfocusedBorderColor = AppColors.ChipBorder),
            modifier = Modifier.fillMaxWidth().testTag("quotePrice.memo"),
        )
        Text(
            stringResource(R.string.quote_price_memo_counter, memo.length, QuotePriceInput.MEMO_MAX),
            style = AppTypography.Caption12, color = AppColors.TextHint, textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val AMOUNT_MAX_DIGITS = 9
