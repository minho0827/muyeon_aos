package com.muyeon.app.ui.quote.price.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.Pill
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.price.HallFee
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.CategoryColors

/**
 * ★ 2026-12-09 회원이 받은 견적 카드·채팅 견적 카드의 금액 줄 — 예상 금액(단위 작게 + 금액 크게) · 홀비 알약 · 조건 줄.
 */

/** 조건 한 줄(라벨 · 값). 값이 빈 줄은 만들지 않는다. */
data class QuoteTermLine(val label: String, val value: String)

object QuoteCardTerms {
    /** 메모 줄은 금액과 메모가 둘 다 있을 때만 — 금액이 없으면 메모가 금액 자리에 이미 보인다. */
    fun memoLine(amount: Int?, memo: String?): String? = memo?.trim()?.takeIf { amount != null && it.isNotEmpty() }

    /** 예약금 줄은 결제 방식이 DEPOSIT 이고 금액이 있을 때만. */
    fun depositLine(paymentMode: String?, depositAmount: Int?): Int? = depositAmount?.takeIf { paymentMode == "DEPOSIT" && it > 0 }

    /** 빈 값 줄은 뺀다. */
    fun lines(vararg pairs: Pair<String, String?>): List<QuoteTermLine> =
        pairs.mapNotNull { (label, value) -> value?.trim()?.takeIf { it.isNotEmpty() }?.let { QuoteTermLine(label, it) } }
}

/** 예상 금액 + 오른쪽 홀비 알약. */
@Composable
fun QuotePriceBlock(amount: Int?, unit: String?, memo: String?, hallFee: String?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("quoteCard.price"), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.quote_card_price_label), style = AppTypography.Caption12, color = AppColors.TextSub)
            QuotePriceAmount(amount, unit, memo)
        }
        HallFeePill(hallFee, Modifier.padding(start = 8.dp, bottom = 6.dp))
    }
}

/** "회당" 작게(14) + "40,000원" 크게(22 굵게). 금액이 없으면 메모, 그것도 없으면 '협의 가능'. */
@Composable
fun QuotePriceAmount(amount: Int?, unit: String?, memo: String?, modifier: Modifier = Modifier) {
    val parts = QuoteUi.priceParts(amount, unit)
    val fallback = memo?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.quote_card_negotiable)
    val text = buildAnnotatedString {
        parts?.let { (prefix, won) ->
            withStyle(SpanStyle(fontSize = AppTypography.Chip14.fontSize, fontWeight = AppTypography.Chip14.fontWeight, color = AppColors.TextSub)) { append("$prefix ") }
            append(won)
        } ?: append(fallback)
    }
    Text(text, style = AppTypography.Title22, color = AppColors.TextHead, modifier = modifier)
}

/** 홀비 알약 — 포함·별도만. 필요 없음·없음이면 그리지 않는다. */
@Composable
fun HallFeePill(hallFee: String?, modifier: Modifier = Modifier) {
    HallFee.pillOf(hallFee)?.let { Pill(stringResource(it), CategoryColors.Default, modifier.testTag("quoteCard.hallFee")) }
}

/** 조건 줄 묶음 — 라벨 칸 56 · 힌트색 라벨. 줄이 없으면 아무것도 안 그린다. */
@Composable
fun QuoteTermRows(lines: List<QuoteTermLine>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    Column(modifier.fillMaxWidth().testTag("quoteCard.terms"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { QuoteTermRow(it) }
    }
}

@Composable
private fun QuoteTermRow(line: QuoteTermLine) {
    Row(Modifier.fillMaxWidth()) {
        Text(line.label, style = AppTypography.Sub13, color = AppColors.TextHint, modifier = Modifier.width(56.dp))
        Text(line.value, style = AppTypography.Sub13, color = AppColors.TextBody, modifier = Modifier.weight(1f))
    }
}

/** 받은 견적 카드 조건 줄 — 수업(분) · 장소 · 예약금 · 메모. */
@Composable
fun QuoteResponseTermRows(
    durationMin: Int?, place: String?, amount: Int?, memo: String?,
    paymentMode: String? = null, depositAmount: Int? = null, modifier: Modifier = Modifier,
) {
    QuoteTermRows(
        QuoteCardTerms.lines(
            stringResource(R.string.quote_card_term_lesson) to durationMin?.takeIf { it > 0 }?.let { stringResource(R.string.quote_card_duration, it) },
            stringResource(R.string.quote_card_term_place) to place,
            stringResource(R.string.quote_card_term_deposit) to QuoteCardTerms.depositLine(paymentMode, depositAmount)?.let {
                stringResource(R.string.quote_card_deposit_value, String.format(java.util.Locale.KOREA, "%,d", it))
            },
            stringResource(R.string.quote_card_term_memo) to QuoteCardTerms.memoLine(amount, memo),
        ),
        modifier,
    )
}
