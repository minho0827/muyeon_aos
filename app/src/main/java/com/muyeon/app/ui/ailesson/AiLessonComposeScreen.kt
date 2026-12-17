package com.muyeon.app.ui.ailesson

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiChevron
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.AiPriceCard
import com.muyeon.app.ui.ailesson.components.AiScheduleCard
import com.muyeon.app.ui.ailesson.components.AiSettingRow
import com.muyeon.app.ui.ailesson.components.AiTopBar
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.ailesson.components.aiTags
import com.muyeon.app.ui.ailesson.components.repeatEndText
import com.muyeon.app.ui.ailesson.components.repeatText
import com.muyeon.app.ui.ailesson.components.scheduleLine
import com.muyeon.app.ui.ailesson.components.templateMeta
import com.muyeon.app.ui.common.MuyeonSwitch
import com.muyeon.app.ui.blocks.BlockEditorColumn
import com.muyeon.app.ui.blocks.BlockEditorToolbar
import com.muyeon.app.ui.blocks.ContentBlock
import com.muyeon.app.ui.blocks.rememberBlockEditor
import androidx.compose.runtime.LaunchedEffect
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.common.rememberMuyeonSheetState

/**
 * L6 새 레슨 — PACERA CreatePostView 그대로: ✕ · 새 레슨 · [올리기] / 제목 + 블록 본문(글·사진) /
 *   아래 줄 사진 · n/10 · 톱니(레슨 설정 시트). 사진 길게 누르기 → 순서 편집·삭제. 고친 것이 있으면 나가기 팝업 3버튼.
 */
@Composable
fun AiLessonComposeScreen(vm: AiLessonViewModel, onLeave: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val c = s.compose ?: return
    val pick = s.pick ?: return
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var askExit by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var priceOpen by rememberSaveable { mutableStateOf(false) }
    val editor = rememberBlockEditor(c.blocks, locked = s.pasting, onBlocks = vm::setBlocks, onToast = vm::blockToast)
    val scroll = rememberScrollState()
    // 붙여 넣는 동안 새 블록이 보이게 아래로 따라간다.
    LaunchedEffect(s.pasting, c.blocks.size, c.blocks.lastOrNull()?.let { (it as? ContentBlock.Text)?.value?.length }) {
        if (s.pasting) scroll.animateScrollTo(scroll.maxValue)
    }

    fun tryLeave() {
        if (s.pasting) { vm.finishPaste(); return }
        if (c.dirty) askExit = true else onLeave()
    }
    BackHandler(enabled = !s.submitting) { tryLeave() }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            AiTopBar(stringResource(R.string.ai_lesson_compose_title), onClose = { tryLeave() }, centerTitle = true) {
                Text(
                    stringResource(R.string.ai_lesson_submit), style = aiText(14, FontWeight.Bold),
                    color = if (s.canSubmit && !s.pasting) AiInk.or500 else AiInk.hint,
                    modifier = Modifier.aiClick(enabled = !s.submitting && !s.pasting) {
                        focus.clearFocus()
                        val miss = vm.missing()
                        if (miss == null) vm.submit(context) else {
                            vm.toast(miss)
                            if (miss == R.string.ai_lesson_need_price) { priceOpen = true; settings = true }
                        }
                    }.padding(horizontal = 14.dp, vertical = 12.dp).testTag("ai.submit"),
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).testTag("ai.compose"),
            ) {
                BasicTextField(
                    value = c.title, onValueChange = vm::setTitle, singleLine = true, readOnly = s.pasting,
                    textStyle = aiText(19, FontWeight.Bold, 1.3f).copy(color = AiInk.head),
                    cursorBrush = SolidColor(AiInk.or500),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    decorationBox = { inner ->
                        Box { if (c.title.isEmpty()) Text(stringResource(R.string.ai_lesson_title_placeholder), style = aiText(19, FontWeight.Bold, 1.3f), color = AiInk.off); inner() }
                    },
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp).testTag("ai.compose.title"),
                )
                // 한 줄 글로 이어 붙여 큰 글자에서도 단어 단위로 줄바꿈(따로 놓으면 'AI 초안'이 세로로 쪼개짐).
                val aiMark = stringResource(R.string.ai_lesson_meta_ai)
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append("${pick.genreName} · ${templateMeta(pick.template)} · ")
                        withStyle(androidx.compose.ui.text.SpanStyle(color = AiInk.or700, fontWeight = FontWeight.SemiBold)) { append(aiMark.replace(' ', '\u00A0')) }
                    },
                    style = aiText(12), color = AiInk.sub,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
                )
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(AiInk.fill))
                BlockEditorColumn(editor, c.blocks, stringResource(R.string.ai_lesson_body_placeholder), locked = s.pasting, modifier = Modifier.padding(top = 6.dp), tag = "ai.compose")
                Box(Modifier.fillMaxWidth().height(60.dp).pointerInput(Unit) { detectTapGestures { focus.clearFocus() } })
            }
            // 아래 줄 — 사진 · n/10 · 톱니.
            BlockEditorToolbar(editor, c.blocks, locked = s.pasting, modifier = Modifier.navigationBarsPadding(), tag = "ai.compose") {
                val set = stringResource(R.string.ai_lesson_settings)
                Box(
                    Modifier.size(48.dp).aiClick(enabled = !s.pasting) { focus.clearFocus(); settings = true }.semantics { contentDescription = set }.testTag("ai.compose.settings"),
                    Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_web_gear), null, tint = AiInk.head.copy(alpha = 0.7f), modifier = Modifier.size(22.dp)) }
            }
        }
        if (s.pasting) PastingLock()
        if (s.submitting) SubmittingOverlay()
    }

    if (settings) SettingsSheet(vm, s, pick, priceOpen, onPriceToggle = { priceOpen = !priceOpen }, onDismiss = { settings = false; priceOpen = false })
    if (askExit) {
        WriteExitDialog(
            onKeepAndLeave = { vm.keepAndLeave(); onLeave() },
            onDeleteAndLeave = { vm.discardCompose(); onLeave() },
            onDismiss = { askExit = false },
        )
    }
}



@Composable
private fun SubmittingOverlay() {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)).pointerInput(Unit) { detectTapGestures { } }.testTag("ai.submitting"), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = AiInk.or500, modifier = Modifier.size(40.dp))
            Text(stringResource(R.string.ai_lesson_submitting), style = aiText(16), color = Color.White, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(vm: AiLessonViewModel, s: AiFlowState, pick: PickedTemplate, priceOpen: Boolean, onPriceToggle: () -> Unit, onDismiss: () -> Unit) {
    var timeSheet by rememberSaveable { mutableStateOf(false) }
    val c = s.compose ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp).testTag("ai.settings").aiTags()) {
            Text(stringResource(R.string.ai_lesson_settings), style = aiText(18, FontWeight.Bold), color = AiInk.head, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            AiSettingRow(R.drawable.ic_web_filter, stringResource(R.string.ai_lesson_set_genre), "${pick.genreName} · ${templateMeta(pick.template)}", tag = "ai.set.genre") {
                Text(stringResource(R.string.ai_lesson_set_template), style = aiText(12), color = AiInk.hint)
            }
            val price = AiLessonPrice.value(s.price)
            AiSettingRow(
                R.drawable.ic_deposit_won, stringResource(R.string.ai_lesson_price_title),
                price?.let { AiLessonPrice.label(it) } ?: stringResource(R.string.ai_lesson_set_need), descStrong = price == null,
                tag = "ai.set.price", onClick = onPriceToggle,
            ) { AiChevron() }
            if (priceOpen) {
                Box(Modifier.padding(start = 56.dp, end = 20.dp, bottom = 10.dp)) {
                    AiPriceCard(s.price, allowSkip = false, showHeader = false, onPrice = vm::setPrice)
                }
            }
            AiSettingRow(
                R.drawable.ic_web_clock, stringResource(R.string.ai_lesson_time_title),
                if (s.rows.isEmpty()) stringResource(R.string.ai_lesson_set_need) else scheduleLine(s.rows), descStrong = s.rows.isEmpty(),
                tag = "ai.set.time", onClick = { timeSheet = true },
            ) { AiChevron() }
            AiSettingRow(
                R.drawable.ic_chat_retry, stringResource(R.string.ai_lesson_repeat),
                if (s.rows.isEmpty()) "-" else "${repeatText(s.rows, s.repeat)} · ${repeatEndText(s.rows, s.repeat)}",
                tag = "ai.set.repeat", onClick = { timeSheet = true },
            ) { AiChevron() }
            val pub = stringResource(R.string.ai_lesson_set_public)
            AiSettingRow(R.drawable.ic_web_community, pub, stringResource(R.string.ai_lesson_set_public_desc), tag = "ai.set.public") {
                MuyeonSwitch(c.isPublic, vm::setPublic, label = pub)
            }
            val req = stringResource(R.string.ai_lesson_set_requests)
            AiSettingRow(R.drawable.ic_chat_bubble, req, stringResource(R.string.ai_lesson_set_requests_desc), tag = "ai.set.requests") {
                MuyeonSwitch(c.acceptRequests, vm::setAcceptRequests, label = req)
            }
        }
    }
    if (timeSheet) {
        ModalBottomSheet(onDismissRequest = { timeSheet = false }, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(Modifier.aiTags().fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                AiScheduleCard(
                    rows = s.rows, repeat = s.repeat, today = vm.todayYmd(),
                    onRemove = vm::removeRow, onSave = vm::saveRow, onRepeatMode = vm::setRepeatMode, onRepeatEnd = vm::setRepeatEnd,
                    onNeedWeekly = { vm.toast(R.string.ai_lesson_end_need_weekly) },
                )
            }
        }
    }
}

/** AI 초안 붙여넣는 중 — 위 칩 + 화면 잠금(누름 막기). */
@Composable
private fun PastingLock() {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }.testTag("ai.pasting")) {
        Text(
            stringResource(R.string.block_ai_pasting), style = aiText(13, FontWeight.SemiBold), color = Color.White,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 100.dp).clip(RoundedCornerShape(16.dp)).background(AiInk.head)
                .padding(horizontal = 14.dp, vertical = 8.dp).testTag("ai.pasting.chip"),
        )
    }
}
