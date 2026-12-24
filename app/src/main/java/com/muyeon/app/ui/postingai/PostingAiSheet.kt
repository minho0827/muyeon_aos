package com.muyeon.app.ui.postingai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.quote.ai.QaiButton
import com.muyeon.app.ui.quote.ai.QaiColor
import com.muyeon.app.ui.quote.ai.QaiLabel
import com.muyeon.app.ui.quote.ai.QaiTitle
import com.muyeon.app.ui.quote.ai.QaiToneTabs
import com.muyeon.app.ui.quote.ai.QuoteAiTone
import com.muyeon.app.ui.quote.ai.QuoteTwoButtonPopup
import com.muyeon.app.ui.reqlist.reqStyle

/** 내용 칸 제목 오른쪽 [AI로 쓰기 · 500P] / [AI 글 · 다시 만들기 1번]. 꺼짐 · 확인 중이면 자리만 두고 안 보인다. */
@Composable
fun PostingAiButton(ui: PostingAiUi, onClick: () -> Unit) {
    val on = ui.enabled == true
    val left = ui.bundle?.left ?: 0
    val label = when {
        left > 0 -> stringResource(R.string.posting_ai_reopen, left)
        ui.cost > 0 -> stringResource(R.string.quote_ai_chip_cost, PointsFormat.number(ui.cost))
        else -> stringResource(R.string.quote_ai_chip)
    }
    Box(
        Modifier.heightIn(min = 36.dp).fadeAlpha(if (on) 1f else 0f).clip(RoundedCornerShape(18.dp)).background(MuyeonTone.OR100)
            .clickable(enabled = on, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp).testTag("postingAi.open"),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = reqStyle(13f, 800, MuyeonTone.OR700, 1.1f), maxLines = 1) }
}

class PostingAiSheetActions(
    val onClose: () -> Unit, val onTone: (QuoteAiTone) -> Unit, val onToggle: (Int) -> Unit,
    val onRefreshAll: () -> Unit, val onRefresh: (String) -> Unit, val onAddCustom: (String) -> Unit, val onRemoveCustom: (String) -> Unit,
    val onRetry: () -> Unit, val onMake: () -> Unit, val onPick: () -> Unit, val onPut: () -> Unit,
    val onConfirmReplace: () -> Unit, val onCancelReplace: () -> Unit,
)

fun PostingAiViewModel.sheetActions(current: () -> String) = PostingAiSheetActions(
    ::close, ::tone, ::toggle, ::refreshAll, ::refresh, ::addCustom, ::removeCustom, ::retry, ::make, ::startPick, { put(current()) }, ::fill, ::cancelReplace,
)

/** ★ 2026-12-24 공고 AI 시트 — 만드는 중에는 닫히지 않는다. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PostingAiSheet(ui: PostingAiUi, actions: PostingAiSheetActions) {
    if (ui.view != PostingAiView.CLOSED) {
        val loading by rememberUpdatedState(ui.view == PostingAiView.LOADING)
        ModalBottomSheet(
            onDismissRequest = actions.onClose, containerColor = Color.White,
            sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != SheetValue.Hidden || !loading }),
            // 뒤로가기는 confirmValueChange 를 거치지 않고 숨긴다 — 만드는 중에는 뒤로가기 닫기 자체를 끈다.
            properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = !loading),
        ) {
            Column(Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.navigationBarsPadding().imePadding().testTag("postingAi.sheet")) {
                when (ui.view) {
                    PostingAiView.PICK -> PostingAiPick(ui, actions)
                    PostingAiView.LOADING -> PostingAiLoading(ui.again)
                    PostingAiView.RESULT -> PostingAiResultBody(ui, actions)
                    PostingAiView.CLOSED -> Unit
                }
            }
        }
    }
    if (ui.replaceAsk) QuoteTwoButtonPopup(
        title = stringResource(R.string.posting_ai_replace_title), cancel = stringResource(R.string.quote_ai_replace_cancel),
        ok = stringResource(R.string.quote_ai_replace_ok), onCancel = actions.onCancelReplace, onOk = actions.onConfirmReplace, tag = "postingAi.replace",
    )
}

/** 스크롤되는 칩 + 아래 고정 [만들기] — 칩이 많아도 버튼이 늘 보인다. */
@Composable
private fun ColumnScope.PostingAiPick(ui: PostingAiUi, a: PostingAiSheetActions) {
    Column(
        Modifier.fillMaxHeight(.8f).weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).testTag("postingAi.scroll"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QaiTitle(stringResource(R.string.posting_ai_title))
        PostingAiFacts(ui.context)
        QaiLabel(stringResource(R.string.quote_ai_tone))
        QaiToneTabs(ui.tone, a.onTone)
        when (ui.chips) {
            PointsUiState.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 180.dp), Alignment.Center) { CircularProgressIndicator(color = MuyeonTone.OR500) }
            is PointsUiState.Error -> PostingAiChipsError(a.onRetry)
            PointsUiState.Empty -> Text(stringResource(R.string.posting_ai_chips_empty), style = reqStyle(13f, 500, QaiColor.Grey6))
            is PointsUiState.Content -> PostingAiChipGroups(ui, a)
        }
        PostingAiCustom(ui.custom, a.onAddCustom, a.onRemoveCustom)
    }
    PostingAiMakeBar(ui, a.onMake)
}

@Composable
private fun PostingAiFacts(c: PostingAiContext) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).padding(horizontal = 14.dp, vertical = 12.dp).testTag("postingAi.facts"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.posting_ai_facts), style = reqStyle(13f, 800, QaiColor.Ink))
        Text(
            if (c.facts.isEmpty()) stringResource(R.string.posting_ai_facts_empty) else c.facts.joinToString(" · ") { it.value },
            style = reqStyle(13f, 500, QaiColor.Ink, 1.5f),
        )
        if (c.genre == null) Text(stringResource(R.string.posting_ai_need_genre), style = reqStyle(12f, 700, MuyeonTone.OR700))
    }
}

@Composable
private fun PostingAiChipGroups(ui: PostingAiUi, a: PostingAiSheetActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.posting_ai_count, ui.total, ui.picked), style = reqStyle(12f, 700, QaiColor.Grey6),
            modifier = Modifier.weight(1f).testTag("postingAi.count"),
        )
        PostingAiTextButton(stringResource(R.string.posting_ai_refresh), "postingAi.refresh", a.onRefreshAll, strong = true)
    }
    ui.groups.forEach { g -> PostingAiChipGroup(g, ui.pager.shown[g.key].orEmpty(), ui.selected, a.onToggle) { a.onRefresh(g.key) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostingAiChipGroup(g: PostingChipGroup, shown: List<Int>, selected: List<Int>, onToggle: (Int) -> Unit, onMore: () -> Unit) {
    val byId = g.chips.associateBy { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("postingAi.group.${g.key}")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(g.title, style = reqStyle(14f, 800, QaiColor.Ink), modifier = Modifier.weight(1f))
            if (g.chips.size > ChipPager.PAGE) PostingAiTextButton(stringResource(R.string.posting_ai_more), "postingAi.more.${g.key}", onMore)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.mapNotNull { byId[it] }.forEach { c -> PostingAiChipView(c.label, c.id in selected, "postingAi.chip.${c.id}") { onToggle(c.id) } }
        }
    }
}

@Composable
private fun PostingAiChipView(label: String, on: Boolean, tag: String, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) MuyeonTone.OR500 else QaiColor.Grey0)
        .semantics { selected = on; role = Role.Checkbox }.clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 9.dp).testTag(tag),
    contentAlignment = Alignment.Center,
) { Text(label, style = reqStyle(13f, 700, if (on) Color.White else QaiColor.Ink, 1.1f)) }

@Composable
private fun PostingAiTextButton(text: String, tag: String, onClick: () -> Unit, strong: Boolean = false) = Box(
    Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(if (strong) MuyeonTone.OR100 else Color.White)
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp).testTag(tag),
    contentAlignment = Alignment.Center,
) { Text(text, style = reqStyle(13f, 700, MuyeonTone.OR700, 1.1f), maxLines = 1) }

@Composable
private fun PostingAiChipsError(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.posting_ai_chips_error), style = reqStyle(13f, 500, QaiColor.Grey6))
        PostingAiTextButton(stringResource(R.string.posting_ai_retry), "postingAi.retry", onRetry, strong = true)
    }
}

/** 직접 추가 — 20자 · 5개. 추가한 말은 눌러서 뺀다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostingAiCustom(custom: List<String>, onAdd: (String) -> Unit, onRemove: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val add = { onAdd(text); text = "" }
    Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.posting_ai_custom, custom.size, PostingAi.MAX_CUSTOM), style = reqStyle(14f, 800, QaiColor.Ink))
        if (custom.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            custom.forEach { c -> PostingAiChipView(c, true, "postingAi.custom.$c") { onRemove(c) } }
        }
        Row(
            Modifier.fillMaxWidth().fadeAlpha(if (custom.size < PostingAi.MAX_CUSTOM) 1f else .4f).border(1.dp, MuyeonTone.OR200, RoundedCornerShape(12.dp)).padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(vertical = 13.dp)) {
                if (text.isEmpty()) Text(stringResource(R.string.posting_ai_custom_hint), style = reqStyle(14f, 500, QaiColor.Grey4))
                BasicTextField(
                    text, { text = it.take(PostingAi.CUSTOM_LEN) }, enabled = custom.size < PostingAi.MAX_CUSTOM, singleLine = true,
                    textStyle = reqStyle(14f, 500, QaiColor.Ink), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }), modifier = Modifier.fillMaxWidth().testTag("postingAi.customField"),
                )
            }
            PostingAiTextButton(stringResource(R.string.posting_ai_custom_add), "postingAi.customAdd", add, strong = true)
        }
    }
}

@Composable
private fun PostingAiMakeBar(ui: PostingAiUi, onMake: () -> Unit) {
    val left = ui.bundle?.left ?: 0
    val cost = if (left > 0) 0 else ui.cost
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QaiButton(
            when {
                left > 0 -> stringResource(R.string.quote_ai_again, left)
                cost > 0 -> stringResource(R.string.quote_ai_make_cost, PointsFormat.number(cost))
                else -> stringResource(R.string.quote_ai_make)
            },
            filled = true, enabled = ui.canMake, onClick = onMake, tag = "postingAi.make",
        )
        Text(
            when {
                left > 0 -> stringResource(R.string.posting_ai_again_free)
                cost > 0 && ui.balance != null -> stringResource(R.string.quote_ai_make_sub, PointsFormat.number(ui.balance.coerceAtLeast(0)), PointsFormat.number((ui.balance - cost).coerceAtLeast(0)))
                else -> stringResource(R.string.quote_ai_total)
            },
            style = reqStyle(12f, 500, QaiColor.Grey6), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("postingAi.makeSub"),
        )
    }
}

@Composable
private fun PostingAiLoading(again: Boolean) = Column(
    Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(24.dp).testTag("postingAi.loading"), horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
) {
    CircularProgressIndicator(color = MuyeonTone.OR500, trackColor = MuyeonTone.OR100, strokeWidth = 4.dp, modifier = Modifier.size(40.dp))
    QaiTitle(stringResource(R.string.posting_ai_loading))
    Text(stringResource(if (again) R.string.quote_ai_loading_again else R.string.quote_ai_loading_first), style = reqStyle(12f, 500, QaiColor.Grey6), textAlign = TextAlign.Center)
}

@Composable
private fun ColumnScope.PostingAiResultBody(ui: PostingAiUi, a: PostingAiSheetActions) {
    val b = ui.bundle
    val left = b?.left ?: 0
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QaiTitle(stringResource(R.string.posting_ai_result))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).border(1.5.dp, MuyeonTone.OR200, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(b?.title.orEmpty(), style = reqStyle(16f, 800, QaiColor.Ink, 1.4f), modifier = Modifier.testTag("postingAi.resultTitle"))
            Text(b?.text.orEmpty(), style = reqStyle(14f, 500, QaiColor.Ink, 1.65f), modifier = Modifier.testTag("postingAi.result"))
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QaiButton(stringResource(R.string.posting_ai_put), filled = true, enabled = b != null, onClick = a.onPut, tag = "postingAi.put")
        QaiButton(stringResource(R.string.posting_ai_pick_again, left), filled = false, enabled = left > 0, onClick = a.onPick, tag = "postingAi.again")
        Text(stringResource(R.string.posting_ai_again_free), style = reqStyle(12f, 500, QaiColor.Grey6), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
