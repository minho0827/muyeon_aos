package com.muyeon.app.ui.quote.owner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.lesson.LessonRefundPolicyRepo
import com.muyeon.app.ui.quote.QuoteDepositField
import com.muyeon.app.ui.quote.QuoteMessageField
import com.muyeon.app.ui.quote.price.HallFee
import com.muyeon.app.ui.quote.price.PriceUnit
import com.muyeon.app.ui.quote.price.QuotePriceInput
import com.muyeon.app.ui.quote.price.components.QuotePriceSection
import com.muyeon.app.ui.quote.price.components.rememberQuotePriceFormState
import com.muyeon.app.ui.quote.price.components.rememberQuotePriceHint
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.launch

/**
 * 보낸 제안 고치기 — 보내기 시트와 같은 칸(금액 · 단위 · 홀비 · 금액 메모 · 예약금 · 메시지)을 보낸 값으로 채워 연다. 프로필 첨부는 고칠 수 없다(서버도 안 받는다).
 * @param onSave 고친 칸 → 성공 여부. 실패면 시트를 열어 둔 채 버튼을 되살린다(문구는 부르는 쪽이 띄운다).
 */
@Composable
fun QuoteResponseEditSheet(
    categoryLabel: String,
    sent: QuoteResponseDraft,
    /** ★ 2026-11-27 장소 칸(장소 주인이 강사일 때만) · 회당 수업 길이 필수 여부(학원 요청이 아니면). */
    askPlace: Boolean = false,
    durationRequired: Boolean = false,
    /** ★ 2026-12-09 같은 장르 금액 안내를 읽을 요청 id — null 이면 안내 줄을 안 보인다. */
    quoteId: Int? = null,
    onDismiss: () -> Unit,
    onSave: suspend (QuoteResponseDraft) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    val price = rememberQuotePriceFormState(
        QuotePriceInput(sent.priceAmount, PriceUnit.of(sent.priceUnit), sent.priceMemo.orEmpty(), HallFee.of(sent.hallFee)),
    )
    val priceHint by rememberQuotePriceHint(quoteId)
    val amountFocus = remember { FocusRequester() }
    var takesDeposit by remember { mutableStateOf(sent.depositAmount != null) }
    var depositAmount by remember { mutableIntStateOf(sent.depositAmount ?: 10_000) }
    var message by remember { mutableStateOf(sent.message) }
    var durationMin by remember { mutableStateOf(sent.durationMin) }
    var place by remember { mutableStateOf(sent.place.orEmpty()) }
    var policy by remember { mutableStateOf(LessonRefundPolicyRepo.current()) }
    LaunchedEffect(Unit) { policy = LessonRefundPolicyRepo.get() }
    var saving by remember { mutableStateOf(false) }
    val problem = if (takesDeposit) price.amount?.let { policy.depositError(depositAmount, it) } else null
    val canSave = message.trim().isNotEmpty() && !saving && problem == null && (!durationRequired || durationMin != null)

    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(MuyeonColors.surface).testTag("quoteResponse.editSheet")) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.quote_owner_edit_title, categoryLabel),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp, color = MuyeonColors.textHead,
                )
                Text(stringResource(R.string.quote_owner_edit_note), fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub)
                QuotePriceSection(price, priceHint, amountFocus)
                com.muyeon.app.ui.chat.proposal.ProposalDurationChips(
                    durationMin, label = stringResource(R.string.quote_respond_duration_label), required = durationRequired,
                ) { durationMin = it }
                if (askPlace) {
                    com.muyeon.app.ui.chat.proposal.ProposalPlaceField(place, label = stringResource(R.string.quote_respond_place_label)) { place = it }
                }
                QuoteDepositField(takesDeposit, { takesDeposit = it }, depositAmount, { depositAmount = it }, policy, problem)
                QuoteMessageField(message) { message = it }
            }
            Text(
                stringResource(if (saving) R.string.quote_owner_saving else R.string.quote_owner_edit_save),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp,
                color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (canSave) MuyeonColors.primary else Color.Gray.copy(alpha = 0.4f))
                    .clickable(enabled = canSave) {
                        saving = true
                        val draft = QuoteResponseDraft(
                            priceAmount = price.amount, priceUnit = price.unit.code,
                            depositAmount = if (takesDeposit) depositAmount else null, message = message.trim(),
                            durationMin = durationMin,
                            // 장소 칸이 없으면(장소 주인이 회원) 보낸 값 그대로 — 바뀐 칸에 안 들어간다.
                            place = if (askPlace) place.trim().ifEmpty { null } else sent.place,
                            priceMemo = price.memo.trim().ifEmpty { null },
                            hallFee = price.hallFee?.code,
                        )
                        scope.launch { if (!onSave(draft)) saving = false }
                    }
                    .padding(vertical = 15.dp)
                    .testTag("quoteResponse.editSave"),
            )
        }
    }
}
