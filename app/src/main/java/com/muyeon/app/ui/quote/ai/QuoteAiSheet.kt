package com.muyeon.app.ui.quote.ai

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.domain.model.points.PointShortage

/** 주황 톤온톤 + 따뜻한 회색(초록·빨강 없음). */
internal object QaiColor {
    val Ink = Color(0xFF101116)
    val Grey0 = Color(0xFFF4F4F4)
    val Grey4 = Color(0xFFAFAFAF)
    val Grey6 = Color(0xFF6D6E71)
}

/**
 * 메시지 칸 제목 줄 오른쪽 [AI로 쓰기 · 200P] / [AI 메시지 · 남은 1번].
 *  꺼짐 · 읽는 중이면 자리는 그대로 두고 안 보이게(줄 높이가 바뀌지 않게).
 */
@Composable
fun QuoteAiChip(ui: QuoteAiUiState, onClick: () -> Unit) {
    val shown = ui.enabled
    val label = when (val c = QuoteAi.chipLabel(ui.cost, ui.bundle)) {
        is QuoteAi.ChipLabel.Reopen -> stringResource(R.string.quote_ai_chip_reopen, c.left)
        is QuoteAi.ChipLabel.Make -> stringResource(R.string.quote_ai_chip_cost, PointsFormat.number(c.cost))
        QuoteAi.ChipLabel.MakeFree -> stringResource(R.string.quote_ai_chip)
    }
    Box(
        Modifier.height(32.dp).fadeAlpha(if (shown) 1f else 0f).clip(RoundedCornerShape(16.dp))
            .background(MuyeonTone.OR100)
            .clickable(enabled = shown, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("quoteAi.open"),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = reqStyle(13f, 800, MuyeonTone.OR700, 1f), maxLines = 1) }
}

/** 시트 동작 묶음. */
class QuoteAiSheetActions(
    val onClose: () -> Unit,
    val onTone: (QuoteAiTone) -> Unit,
    val onToggle: (String) -> Unit,
    val onMake: () -> Unit,
    val onRemake: () -> Unit,
    val onPut: () -> Unit,
    val onConfirmReplace: () -> Unit,
    val onCancelReplace: () -> Unit,
)

/**
 * ★ 2026-12-20 AI로 견적 메시지 쓰기 — 아래 시트 하나에 고르기 · 만드는 중 · 결과를 바꿔 보여 준다.
 *  만드는 중에는 닫히지 않는다. [toast] = 시트가 떠 있을 때의 알림(시트 위에 보이게).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun QuoteAiSheet(ui: QuoteAiUiState, balance: Long?, toast: MuyeonToastData?, actions: QuoteAiSheetActions) {
    if (ui.view != QuoteAiView.CLOSED) {
        val loading by rememberUpdatedState(ui.view == QuoteAiView.LOADING)
        ModalBottomSheet(
            onDismissRequest = actions.onClose,
            sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != SheetValue.Hidden || !loading }),
            properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = !loading), // 만드는 중 뒤로가기로 숨지 않게
            containerColor = Color.White,
        ) {
            Box(Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp).testTag("quoteAi.sheet"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (ui.view) {
                        QuoteAiView.PICK -> PickBody(ui, balance, actions)
                        QuoteAiView.LOADING -> LoadingBody(ui.again)
                        QuoteAiView.RESULT -> ResultBody(ui, actions)
                        QuoteAiView.CLOSED -> Unit
                    }
                }
                MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter), bottomPadding = 24.dp)
            }
        }
    }
    if (ui.replaceAsk) {
        QuoteTwoButtonPopup(
            title = stringResource(R.string.quote_ai_replace_title),
            cancel = stringResource(R.string.quote_ai_replace_cancel),
            ok = stringResource(R.string.quote_ai_replace_ok),
            onCancel = actions.onCancelReplace, onOk = actions.onConfirmReplace, tag = "quoteAi.replace",
        )
    }
}

@Composable
internal fun QaiTitle(text: String) = Text(
    text, style = reqStyle(17f, 800, QaiColor.Ink), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
)

@Composable
internal fun QaiLabel(text: String) = Text(text, style = reqStyle(12f, 700, QaiColor.Grey6), modifier = Modifier.padding(top = 2.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickBody(ui: QuoteAiUiState, balance: Long?, actions: QuoteAiSheetActions) {
    val info = ui.info
    QaiTitle(stringResource(R.string.quote_ai_sheet_title))
    val req = info?.request
    if (req != null && !req.isEmpty) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("quoteAi.request"),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(stringResource(R.string.quote_ai_request), style = reqStyle(13f, 800, QaiColor.Ink), modifier = Modifier.padding(bottom = 2.dp))
            req.lines.forEach { Text(it.text, style = reqStyle(13f, 500, QaiColor.Ink)) }
            req.texts.forEach { t ->
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = MuyeonTone.OR500, fontWeight = FontWeight.ExtraBold)) { append("\u201C") }
                        append(t)
                        withStyle(SpanStyle(color = MuyeonTone.OR500, fontWeight = FontWeight.ExtraBold)) { append("\u201D") }
                    },
                    style = reqStyle(13f, 500, QaiColor.Ink),
                    modifier = Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .border(1.dp, MuyeonTone.OR200, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
    QaiLabel(stringResource(R.string.quote_ai_tone))
    QaiToneTabs(ui.tone, actions.onTone)
    val profile = info?.profile.orEmpty()
    if (profile.isNotEmpty()) {
        QaiLabel(stringResource(R.string.quote_ai_profile))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            profile.forEach { p ->
                val off = p.key in ui.exclude
                Box(
                    Modifier.height(32.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (off) QaiColor.Grey0 else MuyeonTone.OR100)
                        .clickable { actions.onToggle(p.key) }.padding(horizontal = 12.dp).testTag("quoteAi.profile.${p.key}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        p.label,
                        style = reqStyle(13f, 700, if (off) QaiColor.Grey4 else MuyeonTone.OR700, 1f)
                            .copy(textDecoration = if (off) TextDecoration.LineThrough else null),
                    )
                }
            }
        }
    }
    val cost = ui.cost
    QaiButton(
        if (cost > 0) stringResource(R.string.quote_ai_make_cost, PointsFormat.number(cost)) else stringResource(R.string.quote_ai_make),
        filled = true, enabled = true, onClick = actions.onMake, tag = "quoteAi.make", modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        if (cost > 0 && balance != null) stringResource(
            R.string.quote_ai_make_sub, PointsFormat.number(balance.coerceAtLeast(0)), PointsFormat.number((balance - cost).coerceAtLeast(0)),
        ) else stringResource(R.string.quote_ai_total),
        style = reqStyle(12f, 500, QaiColor.Grey6), textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("quoteAi.makeSub"),
    )
}

@Composable
private fun LoadingBody(again: Boolean) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(vertical = 24.dp).testTag("quoteAi.loading"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        CircularProgressIndicator(color = MuyeonTone.OR500, trackColor = MuyeonTone.OR100, strokeWidth = 4.dp, modifier = Modifier.size(40.dp))
        QaiTitle(stringResource(R.string.quote_ai_loading))
        Text(
            stringResource(if (again) R.string.quote_ai_loading_again else R.string.quote_ai_loading_first),
            style = reqStyle(12f, 500, QaiColor.Grey6), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ResultBody(ui: QuoteAiUiState, actions: QuoteAiSheetActions) {
    val b = ui.bundle
    val left = b?.left ?: 0
    QaiTitle(stringResource(R.string.quote_ai_result_title))
    QaiToneTabs(ui.tone, actions.onTone)
    ui.draft?.let { ToneDraft(it.text) } ?: ToneEmpty(ui.tone, left)
    QaiButton(stringResource(R.string.quote_ai_put), filled = true, enabled = ui.draft != null, onClick = actions.onPut, tag = "quoteAi.put")
    // 0번이면 흐리게 · 눌리지 않게(자리는 그대로).
    QaiButton(stringResource(R.string.quote_ai_again, left), filled = false, enabled = left > 0, onClick = actions.onRemake, tag = "quoteAi.again")
}

/** 고른 말투로 만든 글. */
@Composable
private fun ToneDraft(text: String) = Text(
    text,
    style = reqStyle(14f, 500, QaiColor.Ink, 1.65f),
    modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp).clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50)
        .border(1.5.dp, MuyeonTone.OR200, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("quoteAi.result"),
)

/** 이 말투로는 아직 만들지 않았을 때. */
@Composable
private fun ToneEmpty(tone: QuoteAiTone, left: Int) = Box(
    Modifier.fillMaxWidth().heightIn(min = 90.dp).clip(RoundedCornerShape(12.dp)).background(QaiColor.Grey0).padding(14.dp).testTag("quoteAi.toneEmpty"),
    contentAlignment = Alignment.Center,
) {
    Text(
        stringResource(if (left > 0) R.string.quote_ai_tone_empty else R.string.quote_ai_tone_empty_zero, stringResource(tone.label)),
        style = reqStyle(14f, 500, QaiColor.Grey6, 1.5f), textAlign = TextAlign.Center,
    )
}

private val QuoteAiTone.label: Int
    get() = when (this) {
        QuoteAiTone.POLITE -> R.string.quote_ai_tone_polite
        QuoteAiTone.FRIENDLY -> R.string.quote_ai_tone_friendly
        QuoteAiTone.SHORT -> R.string.quote_ai_tone_short
    }

@Composable
internal fun QaiToneTabs(value: QuoteAiTone, onChange: (QuoteAiTone) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QuoteAiTone.entries.forEach { t ->
            val on = t == value
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) MuyeonTone.OR500 else QaiColor.Grey0)
                    .clickable { onChange(t) }.testTag("quoteAi.tone.${t.code}"),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(t.label), style = reqStyle(13.5f, 700, if (on) Color.White else QaiColor.Grey6, 1f), maxLines = 1) }
        }
    }
}

/** 시트 · 팝업 버튼 — 높이 48 · 둥글기 12. 꺼짐 = 투명도 .35(자리 그대로). */
@Composable
internal fun QaiButton(text: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(48.dp).fadeAlpha(if (enabled) 1f else .35f).clip(RoundedCornerShape(12.dp))
            .background(if (filled) MuyeonTone.OR500 else Color.White)
            .then(if (filled) Modifier else Modifier.border(BorderStroke(1.dp, MuyeonTone.OR200), RoundedCornerShape(12.dp)))
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = reqStyle(15f, 700, if (filled) Color.White else MuyeonTone.OR800, 1f), maxLines = 1) }
}

/**
 * 가운데 팝업 — [취소][확인] 한 줄 같은 너비. 바꾸기 확인 · 포인트 부족이 같이 쓴다.
 *  [top] = 제목 위 그림(포인트 동전), [body] = 제목 아래 줄.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun QuoteTwoButtonPopup(
    title: String, cancel: String, ok: String, onCancel: () -> Unit, onOk: () -> Unit, tag: String,
    top: (@Composable () -> Unit)? = null, body: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 32.dp).widthIn(max = 320.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                .semantics { testTagsAsResourceId = true }.testTag(tag).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            top?.invoke()
            Text(title, style = reqStyle(17f, 700, QaiColor.Ink), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = if (top != null) 12.dp else 4.dp))
            body?.invoke()
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QaiButton(cancel, filled = false, enabled = true, onClick = onCancel, tag = "$tag.cancel", modifier = Modifier.weight(1f))
                QaiButton(ok, filled = true, enabled = true, onClick = onOk, tag = "$tag.ok", modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * ★ 2026-12-20 포인트 부족(AI 만들기 · 견적 보내기) — 가운데 팝업.
 *  P 동전 · "포인트 부족" · "필요 200P · 내 포인트 50P" · "혜택에서 포인트를 모으러 갈까요?" · [취소][포인트 모으기]
 */
@Composable
fun QuotePointsLackPopup(shortage: PointShortage, onCancel: () -> Unit, onCollect: () -> Unit) {
    QuoteTwoButtonPopup(
        title = stringResource(R.string.quote_lack_title),
        cancel = stringResource(R.string.quote_lack_cancel),
        ok = stringResource(R.string.quote_lack_collect),
        onCancel = onCancel, onOk = onCollect, tag = "quoteLack",
        top = { Image(painterResource(R.drawable.ic_point_coin), contentDescription = null, modifier = Modifier.size(58.dp)) },
        body = {
            Text(
                stringResource(R.string.quote_lack_sub, PointsFormat.number(shortage.required), PointsFormat.number(shortage.balance)),
                style = reqStyle(13f, 600, QaiColor.Grey6), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("quoteLack.sub"),
            )
            Text(
                stringResource(R.string.quote_lack_question),
                style = reqStyle(14f, 700, QaiColor.Ink), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        },
    )
}
