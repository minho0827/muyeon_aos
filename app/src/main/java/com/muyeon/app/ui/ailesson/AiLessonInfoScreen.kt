package com.muyeon.app.ui.ailesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiBottomBar
import com.muyeon.app.ui.ailesson.components.AiErrorView
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.AiLoadingView
import com.muyeon.app.ui.ailesson.components.AiPriceCard
import com.muyeon.app.ui.ailesson.components.AiPrimaryButton
import com.muyeon.app.ui.ailesson.components.AiScheduleCard
import com.muyeon.app.ui.ailesson.components.AiTopBar
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.ailesson.components.templateMeta

/** L3 내 정보 확인 — 칩 X(되돌리기) · 레슨 시간 · 반복 · 1회 가격 → [레슨 템플릿 만들기]. */
@Composable
fun AiLessonInfoScreen(vm: AiLessonViewModel, onBack: () -> Unit, onMake: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val pick = s.pick ?: return
    Column(Modifier.fillMaxSize().background(Color.White).imePadding()) {
        AiTopBar(stringResource(R.string.ai_lesson_info_title), onBack = onBack)
        Box(Modifier.weight(1f)) {
            when (val i = s.info) {
                AiUiState.Loading -> AiLoadingView()
                AiUiState.Empty -> AiLoadingView()
                is AiUiState.Error -> AiErrorView(stringResource(R.string.ai_lesson_info_error), i, onRetry = vm::loadInfo)
                is AiUiState.Content -> InfoContent(vm, s, pick, i.value)
            }
        }
        AiBottomBar {
            AiPrimaryButton(stringResource(R.string.ai_lesson_make), enabled = s.canMake && s.info is AiUiState.Content, tag = "ai.make", modifier = Modifier.weight(1f)) {
                vm.generate()
                onMake()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoContent(vm: AiLessonViewModel, s: AiFlowState, pick: PickedTemplate, info: MyInfo) {
    val focus = LocalFocusManager.current
    Column(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp).testTag("ai.info"),
    ) {
        Text(pick.template.title, style = aiText(18, FontWeight.Bold), color = AiInk.head)
        Text(templateMeta(pick.template), style = aiText(12), color = AiInk.sub)
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ai_lesson_info_from_profile), style = aiText(14, FontWeight.Bold), color = AiInk.head, modifier = Modifier.weight(1f))
            if (s.excluded.isNotEmpty()) {
                Text(
                    stringResource(R.string.ai_lesson_info_restore_all, s.excluded.size), style = aiText(12, FontWeight.SemiBold), color = AiInk.or700,
                    modifier = Modifier.aiClick(onClick = vm::restoreAllChips).padding(vertical = 6.dp).testTag("ai.chips.restore"),
                )
            }
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoChipView(stringResource(R.string.ai_lesson_info_chip, stringResource(R.string.ai_lesson_info_genre), pick.genreName), null, "ai.chip.genre")
            info.chips.filter { s.uses(it.key) }.forEach { c ->
                InfoChipView(stringResource(R.string.ai_lesson_info_chip, c.label, c.value), { vm.removeChip(c) }, "ai.chip.${c.key}")
            }
        }
        Spacer(Modifier.height(14.dp))
        AiScheduleCard(
            rows = s.rows, repeat = s.repeat, today = vm.todayYmd(),
            onRemove = vm::removeRow, onSave = vm::saveRow, onRepeatMode = vm::setRepeatMode, onRepeatEnd = vm::setRepeatEnd,
            onNeedWeekly = { vm.toast(R.string.ai_lesson_end_need_weekly) },
        )
        Column(
            Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AiInk.fill).padding(14.dp),
        ) {
            AiPriceCard(s.price, allowSkip = true, showHeader = true, onPrice = vm::setPrice)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 내 정보 칩 — X 누르면 바로 빠짐(되돌리기 토스트). 장르는 X 없음. */
@Composable
private fun InfoChipView(text: String, onRemove: (() -> Unit)?, tag: String) {
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(AiInk.or50)
            .border(1.dp, AiInk.or200, RoundedCornerShape(16.dp)).padding(start = 12.dp, end = if (onRemove == null) 12.dp else 0.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = aiText(12, FontWeight.SemiBold), color = AiInk.or700)
        if (onRemove != null) {
            Box(
                Modifier.size(32.dp).aiClick(onClick = onRemove).semantics { contentDescription = "$tag.remove" }.testTag("$tag.remove"),
                Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_web_close), null, tint = AiInk.or700, modifier = Modifier.size(10.dp)) }
        }
    }
}
