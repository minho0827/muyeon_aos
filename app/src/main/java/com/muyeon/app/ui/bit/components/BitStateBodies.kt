package com.muyeon.app.ui.bit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitColors
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitRefineUiState
import com.muyeon.app.ui.bit.BitType

/*
 * ★ 2026-12-15 비트 화면 상태별 본문(R11) — Loading / Asking / Done / Error 각각 따로. 설명 문장 없이 말풍선·버튼만.
 */

/** 비트 생각 중 — 원래 글 말풍선 + •••. */
@Composable
fun BitLoadingBody(state: BitRefineUiState.Loading, modifier: Modifier = Modifier) {
    BitChatBody(rows = state.rows, choiceEnabled = false, onChoose = {}, modifier = modifier)
}

/** 질문 중 — 칩(보내는 중 비활성) + 기타 입력창(allowOther 일 때만). */
@Composable
fun BitAskingBody(
    state: BitRefineUiState.Asking,
    otherText: String,
    onOtherText: (String) -> Unit,
    onSendOther: () -> Unit,
    onChoose: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        BitChatBody(rows = state.rows, choiceEnabled = enabled && !state.sending, onChoose = onChoose, modifier = Modifier.weight(1f))
        if (state.question.allowOther && !state.sending) {
            BitInputBar(
                text = otherText,
                onTextChange = onOtherText,
                onSend = onSendOther,
                enabled = enabled,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

/** 정리 끝 — 정리 글 말풍선 아래 [이 글로 채우기](비트 보라). */
@Composable
fun BitDoneBody(state: BitRefineUiState.Done, enabled: Boolean, onFill: () -> Unit, modifier: Modifier = Modifier) {
    BitChatBody(
        rows = state.rows,
        choiceEnabled = false,
        onChoose = {},
        modifier = modifier,
        footerKey = "done",
        footer = {
            item(key = "fill") {
                Box(Modifier.fillMaxWidth().padding(horizontal = BitDimens.screenH).padding(start = BitDimens.agentAvatar + BitDimens.avatarGap)) {
                    BitButton(stringResource(R.string.bit_fill_with_result), BitColors.main, BitColors.onMain, enabled, onFill, Modifier.testTag(BitTags.FILL))
                }
            }
        },
    )
}

/** 실패 — 지금까지의 대화 + 오류 줄 + [다시 시도]. 하단 [이대로 저장]은 화면이 그린다. */
@Composable
fun BitErrorBody(state: BitRefineUiState.Error, enabled: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    BitChatBody(
        rows = state.rows,
        choiceEnabled = false,
        onChoose = {},
        modifier = modifier,
        footerKey = "error",
        footer = {
            item(key = "error") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = BitDimens.screenH * 2, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BitPoseImage(com.muyeon.app.ui.bit.BitPose.CONSULT)
                    Text(stringResource(R.string.bit_error_title), style = BitType.headline, color = BitColors.textPrimary, textAlign = TextAlign.Center)
                    BitButton(
                        stringResource(R.string.bit_retry), BitColors.surface1, BitColors.textPrimary, enabled, onRetry,
                        Modifier.testTag(BitTags.RETRY), border = BitColors.glassBorder,
                    )
                }
            }
        },
    )
}

/** 공통 버튼 — 높이 52 · 반경 12 · 글자 길면 한 줄 말줄임(MuyeonTokens 크기 규칙). */
@Composable
fun BitButton(
    text: String,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    border: Color? = null,
) {
    val shape = RoundedCornerShape(BitDimens.buttonRadius)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = BitDimens.buttonHeight)
            .clip(shape)
            .background(if (enabled) bg else BitColors.disabledButton)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BitType.button, color = if (enabled) fg else BitColors.onDisabledButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
