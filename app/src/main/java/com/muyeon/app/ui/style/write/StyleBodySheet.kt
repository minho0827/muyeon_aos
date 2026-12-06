package com.muyeon.app.ui.style.write

import com.muyeon.domain.model.style.StyleBody

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.style.StyleBodySheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-06 체형 정보 시트(참고 영상 74~88초 · IMG_7190~7192) — 제목 "체형 정보" + ⓘ(맞춤 정보 안내 시트) · 설명 ·
 *   키·몸무게 밑줄 칸(숫자 키패드, 오른쪽 ⊗ 지우기, 틀리면 빨간 줄 + 안내) · "[선택] 개인 정보 수집 및 이용 동의" 체크 + [보기](전체 화면 동의 전문) ·
 *   [동의 후 저장하기](키 30~250 + 동의 체크일 때만 검정) · 저장된 값이 있으면 [지우기].
 *   저장하면 회색 막과 도는 표시 → 시트가 내려가고 화면 위 알림(부르는 쪽).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleBodySheet(
    state: StyleBodySheetState,
    onHeight: (String) -> Unit,
    onWeight: (String) -> Unit,
    onConsent: () -> Unit,
    onInfo: (Boolean) -> Unit,
    onConsentDoc: (Boolean) -> Unit,
    onPolicy: () -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
    onClosed: () -> Unit,
) {
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(state.closing) { if (state.closing) { runCatching { sheet.hide() }; onClosed() } }
    ModalBottomSheet(
        onDismissRequest = onClosed, sheetState = sheet, containerColor = AppColors.Surface,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        val focus = LocalFocusManager.current
        val heightFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(250); runCatching { heightFocus.requestFocus() } }
        Box {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter).padding(bottom = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.style_body_info), style = AppTypography.Section16, color = AppColors.TextHead)
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).clickable { onInfo(true) }.testTag("style.body.info"),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Info, stringResource(R.string.style_body_info_a11y), tint = AppColors.TextHint, modifier = Modifier.size(16.dp)) }
                }
                Text(
                    stringResource(R.string.style_body_sheet_desc2), style = AppTypography.Caption12, color = AppColors.TextSub,
                    modifier = Modifier.padding(top = 10.dp, bottom = 18.dp),
                )
                NumberField(
                    stringResource(R.string.style_body_height), state.height, stringResource(R.string.style_body_height_hint), "cm", onHeight,
                    error = if (state.heightError) stringResource(R.string.style_body_height_error, StyleBody.HEIGHT_RANGE.first, StyleBody.HEIGHT_RANGE.last) else null,
                    imeAction = ImeAction.Next, onIme = { focus.moveFocus(FocusDirection.Down) },
                    modifier = Modifier.focusRequester(heightFocus), tag = "style.body.height",
                )
                Spacer(Modifier.height(16.dp))
                NumberField(
                    stringResource(R.string.style_body_weight), state.weight, stringResource(R.string.style_body_weight_hint), "kg", onWeight,
                    error = if (state.weightError) stringResource(R.string.style_body_weight_error, StyleBody.WEIGHT_RANGE.first, StyleBody.WEIGHT_RANGE.last) else null,
                    imeAction = ImeAction.Done, onIme = { focus.clearFocus() }, tag = "style.body.weight",
                )
                ConsentRow(state.consent, onConsent) { onConsentDoc(true) }
                state.error?.let { Text(it, style = AppTypography.Caption12, color = AppColors.Danger, modifier = Modifier.padding(bottom = 8.dp)) }
                Box(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (state.canSave) AppColors.ChipSelectedBg else AppColors.DividerStrong)
                        .clickable(enabled = state.canSave) { focus.clearFocus(); onSave() }.testTag("style.body.save"),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.style_body_save), style = AppTypography.CardTitle16, color = AppColors.TextOnPrimary) }
                if (state.hasSaved) Text(
                    stringResource(R.string.style_body_remove), style = AppTypography.Sub13.copy(textDecoration = TextDecoration.Underline), color = AppColors.TextSub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = !state.saving, onClick = onRemove)
                        .padding(vertical = 10.dp).testTag("style.body.remove"),
                )
            }
            if (state.saving) Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), color = AppColors.TextSub, strokeWidth = 2.dp)
            }
        }
    }
    if (state.infoOpen) StyleBodyInfoSheet { onInfo(false) }
    if (state.consentOpen) StyleConsentModal(onClose = { onConsentDoc(false) }, onPolicy = onPolicy)
}

@Composable
private fun NumberField(
    label: String, value: String, hint: String, unit: String, onChange: (String) -> Unit, error: String?,
    imeAction: ImeAction, onIme: () -> Unit, tag: String, modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val line = when {
        error != null -> AppColors.Danger
        focused -> AppColors.TextHead
        else -> AppColors.Divider
    }
    Column {
        Text(label, style = AppTypography.Caption12, color = AppColors.TextHead)
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, style = AppTypography.Body15, color = AppColors.TextHint)
                BasicTextField(
                    value, onChange, singleLine = true, textStyle = AppTypography.Body15.copy(color = AppColors.TextHead),
                    cursorBrush = SolidColor(AppColors.Primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
                    keyboardActions = KeyboardActions(onNext = { onIme() }, onDone = { onIme() }),
                    modifier = modifier.fillMaxWidth().testTag(tag)
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (value.isNotEmpty()) {
                Text(unit, style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(horizontal = 6.dp))
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { onChange("") }.testTag("$tag.clear"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Cancel, stringResource(R.string.style_body_clear), tint = AppColors.DividerStrong, modifier = Modifier.size(18.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        if (error != null) Text(error, style = AppTypography.Caption12, color = AppColors.Danger, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ConsentRow(on: Boolean, onToggle: () -> Unit, onView: () -> Unit) {
    val desc = stringResource(R.string.style_body_consent)
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable(onClick = onToggle).padding(vertical = 6.dp).testTag("style.body.consent")
                .semantics { role = Role.Checkbox; stateDescription = if (on) "✓" else "" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Check, null, tint = if (on) AppColors.TextHead else AppColors.DividerStrong, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(desc, style = AppTypography.Sub13, color = AppColors.TextHead)
        }
        Text(
            stringResource(R.string.style_body_consent_view), style = AppTypography.Caption12.copy(textDecoration = TextDecoration.Underline), color = AppColors.TextHint,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onView).padding(6.dp).testTag("style.body.consentView"),
        )
    }
}

/** ⓘ "맞춤 정보" 안내 시트(IMG_7191) — 제목 + 회색 점 목록 3줄. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleBodyInfoSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.style_body_info_sheet_title), style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.padding(bottom = 6.dp))
            listOf(R.string.style_body_info_line1, R.string.style_body_info_line2, R.string.style_body_info_line3).forEach { res ->
                Row {
                    Text("·", style = AppTypography.Sub13, color = AppColors.TextHint, modifier = Modifier.width(12.dp))
                    Text(stringResource(res), style = AppTypography.Sub13, color = AppColors.TextSub)
                }
            }
        }
    }
}

/**
 * [보기] 동의 전문(IMG_7190) — 전체 화면, 오른쪽 위 ✕ 동그라미, 시스템 뒤로 닫기.
 *   4칸 표(회색 머리줄·테두리), 목적·기간은 밑줄 굵게, 파란 "개인정보 처리방침 전문 보기" → 앱 처리방침 화면.
 */
@Composable
fun StyleConsentModal(onClose: () -> Unit, onPolicy: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        Column(Modifier.fillMaxSize().background(AppColors.Surface).statusBarsPadding().verticalScroll(rememberScrollState()).testTag("style.consent")) {
            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.CenterEnd) {
                Box(
                    Modifier.size(44.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(AppColors.Surface)
                        .border(1.dp, AppColors.Divider, CircleShape).clickable(onClick = onClose).testTag("style.consent.close"),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = AppColors.TextHead, modifier = Modifier.size(20.dp)) }
            }
            Column(Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.style_consent_title), style = AppTypography.Title20, color = AppColors.TextHead, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.style_consent_intro), style = AppTypography.Body14, color = AppColors.TextSub)
                Text(stringResource(R.string.style_consent_section), style = AppTypography.Section16, color = AppColors.TextHead)
                ConsentTable()
                Text(stringResource(R.string.style_consent_refuse), style = AppTypography.Body14, color = AppColors.TextBody)
                Text(stringResource(R.string.style_consent_refuse_bold), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead)
                Text(
                    stringResource(R.string.style_consent_policy), style = AppTypography.Body14, color = LinkBlue,
                    modifier = Modifier.clickable(onClick = onPolicy).testTag("style.consent.policy"),
                )
            }
        }
    }
}

/** 처리방침 링크 글자색 — IMG_7190 의 파란 글자(앱 토큰에 파랑이 없어 이 화면만). */
private val LinkBlue = Color(0xFF3B7DDD)

@Composable
private fun ConsentTable() {
    val border = AppColors.DividerStrong
    val heads = listOf(R.string.style_consent_h_item, R.string.style_consent_h_purpose, R.string.style_consent_h_required, R.string.style_consent_h_period)
    val cells = listOf(
        R.string.style_consent_item to false, R.string.style_consent_purpose to true,
        R.string.style_consent_required to false, R.string.style_consent_period to true,
    )
    Column(Modifier.fillMaxWidth().border(1.dp, border)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(AppColors.SurfaceMuted)) {
            heads.forEachIndexed { i, res ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(border))
                Text(stringResource(res), style = AppTypography.Caption12.copy(fontWeight = FontWeight.SemiBold), color = AppColors.TextHead,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 4.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(border))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            cells.forEachIndexed { i, (res, strong) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(border))
                Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 14.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(res),
                        style = if (strong) AppTypography.Caption12.copy(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline) else AppTypography.Caption12,
                        color = AppColors.TextHead, textAlign = if (i == 0) TextAlign.Start else TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * 화면 위 알림(참고 영상 87초) — 진한 회색 알약 + 체크 아이콘, 위에서 내려와 약 2초 머문 뒤 사라진다.
 *   [seq] 가 바뀔 때마다 다시 센다.
 */
@Composable
fun StyleTopToast(text: String?, seq: Long, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seq) {
        if (text == null) return@LaunchedEffect
        shown = text
        visible = true
        delay(TOP_TOAST_STAY_MS)
        visible = false
    }
    AnimatedVisibility(
        visible, modifier,
        enter = slideInVertically(tween(200)) { -it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(200)) { -it } + fadeOut(tween(200)),
    ) {
        Row(
            Modifier.padding(horizontal = Dimensions.gutter, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Color(0xE6333333)).padding(horizontal = 16.dp, vertical = 12.dp).testTag("style.topToast"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.CheckCircle, null, tint = AppColors.Positive, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(shown.orEmpty(), style = AppTypography.Sub13, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(28.dp))
        }
    }
}

private const val TOP_TOAST_STAY_MS = 2_000L
