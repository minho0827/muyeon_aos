package com.muyeon.app.ui.chat.chips

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.ChatQuickReply
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone

/** 칩 줄 치수(기획안 5절 시안 CSS) — 줄 52 · 칩 34 · 간격 6 · 좌우 10 · 칩 최대 폭 210. */
private object ChipBarSize {
    val bar = 52.dp
    val chip = 34.dp
    val gap = 6.dp
    val padH = 10.dp
    val chipPadH = 12.dp
    val chipMaxWidth = 210.dp
    val fade = 200
}

/**
 * ★ 2026-12-19 입력창 바로 위 칩 자리 — 늘 같은 높이(52)를 차지한다. 자리를 없애지 않고 투명도(0.2초)만 바꾼다.
 *   빠른 답변 칩(첫 대화 전, 누르면 바로 보냄)과 AI 추천 칩이 같은 자리를 나눠 쓴다 — 빠른 답변이 보이는 동안은 AI 칩을 감춘다.
 *   두 줄은 각각 독립 컴포넌트이고 겹쳐 놓여 있다(if 로 바꿔 그리지 않음).
 */
@Composable
fun ChatChipSlot(
    quickReplies: List<ChatQuickReply>,
    quickVisible: Boolean,
    onQuick: (String) -> Unit,
    aiChips: List<ChatChip>,
    aiVisible: Boolean,
    actionLabel: (ChatChipAction) -> String,
    onAiChip: (ChatChip) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(ChipBarSize.bar).testTag("chat.chipSlot")) {
        ChatQuickReplyRow(quickReplies, visible = quickVisible, onQuick = onQuick)
        ChatAiChipRow(aiChips, visible = aiVisible && !quickVisible, actionLabel = actionLabel, onChip = onAiChip)
    }
}

/** 줄 공통 판 — 흰 바탕 + 위 가는 선, 투명도 0.2초. 안 보일 땐 눌리지 않는다. */
@Composable
private fun ChipRowFrame(visible: Boolean, tag: String, content: @Composable () -> Unit) {
    val a by animateFloatAsState(if (visible) 1f else 0f, tween(ChipBarSize.fade), label = "chipRowAlpha")
    Box(
        // 보이는 줄을 위로 — 투명한 줄이 옆으로 밀기 · 누르기를 가로채지 않게.
        Modifier.fillMaxSize().zIndex(if (visible) 1f else 0f).fadeAlpha(a).background(MuyeonColors.surface)
            .testTag(if (visible) tag else "$tag.hidden"),
    ) {
        HorizontalDivider(Modifier.align(Alignment.TopCenter), thickness = 1.dp, color = MuyeonTone.WARM100)
        content()
    }
}

/** AI 추천 칩 줄 — 맨 앞 작은 "AI", 글 칩 최대 3 + 기능 칩 1. 사라지는 동안엔 직전 칩을 그대로 그린다. */
@Composable
fun ChatAiChipRow(
    chips: List<ChatChip>,
    visible: Boolean,
    actionLabel: (ChatChipAction) -> String,
    onChip: (ChatChip) -> Unit,
) {
    var shown by remember { mutableStateOf(chips) }
    if (visible && chips.isNotEmpty() && chips != shown) shown = chips
    val r1 = ChatChipRules.firstTextKey(shown)
    ChipRowFrame(visible, "chat.aiChips") {
        Row(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = ChipBarSize.padH),
            horizontalArrangement = Arrangement.spacedBy(ChipBarSize.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.chat_chips_ai_mark),
                fontFamily = customFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MuyeonTone.OR700,
                maxLines = 1,
            )
            shown.forEach { c ->
                // 기능 칩 이름은 서버 이름(앱에 있는 이름: 레슨 약속 제안 · 이력서), 비어 오면 앱의 같은 이름.
                val label = if (c.kind == ChatChipKind.ACTION) c.text.ifBlank { c.action?.let(actionLabel).orEmpty() } else c.text
                AiChip(
                    label = label,
                    style = when {
                        c.kind == ChatChipKind.ACTION -> AiChipStyle.ACTION
                        c.key == r1 -> AiChipStyle.FIRST
                        else -> AiChipStyle.PLAIN
                    },
                    enabled = visible,
                    tag = if (c.kind == ChatChipKind.ACTION) "chat.aiChip.action" else "chat.aiReply",
                    onClick = { onChip(c) },
                )
            }
        }
    }
}

private enum class AiChipStyle { PLAIN, FIRST, ACTION }

@Composable
private fun AiChip(label: String, style: AiChipStyle, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ChipBarSize.chip / 2)
    val border = when (style) {
        AiChipStyle.PLAIN -> MuyeonColors.border
        AiChipStyle.FIRST -> MuyeonTone.OR300
        AiChipStyle.ACTION -> MuyeonTone.OR600
    }
    val bg = if (style == AiChipStyle.FIRST) MuyeonTone.OR50 else MuyeonColors.surface
    Box(
        Modifier.height(ChipBarSize.chip).widthIn(max = ChipBarSize.chipMaxWidth)
            .clip(shape).background(bg).border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = ChipBarSize.chipPadH)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp,
            fontWeight = if (style == AiChipStyle.ACTION) FontWeight.Bold else FontWeight.Normal,
            color = if (style == AiChipStyle.ACTION) MuyeonTone.OR800 else MuyeonColors.textHead,
            maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
        )
    }
}

/** 빠른 답변 칩 줄(기존 기능 그대로) — 상대가 등록해 둔 질문, 누르면 바로 보낸다. */
@Composable
fun ChatQuickReplyRow(items: List<ChatQuickReply>, visible: Boolean, onQuick: (String) -> Unit) {
    var shown by remember { mutableStateOf(items) }
    if (visible && items.isNotEmpty() && items != shown) shown = items
    ChipRowFrame(visible, "chat.quickReplies") {
        Row(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = ChipBarSize.padH),
            horizontalArrangement = Arrangement.spacedBy(ChipBarSize.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            shown.forEach { q ->
                Box(
                    Modifier.height(ChipBarSize.chip).widthIn(max = ChipBarSize.chipMaxWidth)
                        .clip(RoundedCornerShape(ChipBarSize.chip / 2))
                        .background(MuyeonColors.primary.copy(alpha = 0.08f))
                        .clickable(enabled = visible) { onQuick(q.text) }
                        .padding(horizontal = ChipBarSize.chipPadH)
                        .testTag("chat.quickReply"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        q.text, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp,
                        color = MuyeonColors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                    )
                }
            }
        }
    }
}
