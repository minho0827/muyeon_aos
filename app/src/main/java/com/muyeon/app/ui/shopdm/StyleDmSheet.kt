package com.muyeon.app.ui.shopdm

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-05 메시지 보내기 창(StyleDmSheet) — 뒤를 어둡게 하고 0.2초에 올라온다. 끌어 내리면 닫힌다.
 *   손잡이 · 제목 "○○님에게 메시지 보내기" · 응답 라벨 · 안내 한 줄 · 인사말 말풍선(0.5초 늦게, 자리는 미리) ·
 *   추천 칩 2개(누르면 바로 보냄) · 입력칸(내 사진 · 보내기). 보내는 중에는 칩·보내기가 눌리지 않는다(연타 막기).
 *   실패하면 시트 안에 한 줄 + [다시 시도](같은 글·같은 id).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleDmSheet(
    state: StyleDmUiState,
    target: StyleDmTarget,
    onDismiss: () -> Unit,
    onInput: (String) -> Unit,
    onSuggestion: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = MuyeonColors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp).padding(bottom = 12.dp).testTag("styleDmSheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.shopdm_sheet_title, target.recipient.name),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            // 응답 라벨이 없어도 자리는 지킨다(invisible).
            Text(
                target.responseLabel ?: " ", fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 17.sp,
                color = MuyeonColors.textSub, modifier = Modifier.fadeAlpha(if (target.responseLabel == null) 0f else 1f),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.shopdm_sheet_guide), fontFamily = customFontFamily, fontSize = 12.sp,
                color = MuyeonColors.secondary, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            GreetingBubble(target)
            Spacer(Modifier.height(14.dp))
            // 추천 칩 — 오른쪽 정렬, 테두리, 포인트색 글자.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                target.suggestions.forEachIndexed { i, s ->
                    val shape = RoundedCornerShape(18.dp)
                    Text(
                        s, fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 19.sp, color = MuyeonColors.primary,
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .clip(shape)
                            .border(1.dp, MuyeonColors.primary.copy(alpha = 0.5f), shape)
                            .clickable(enabled = !state.sending) { onSuggestion(s) }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .fadeAlpha(if (state.sending) 0.5f else 1f)
                            .testTag("styleDmSheet.suggestion$i"),
                    )
                }
            }
            // 실패 한 줄 — 자리는 늘 잡아 두고(높이 고정) 내용만 바꾼다.
            Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val err = state.error
                if (err != null) {
                    Text(
                        stringResource(
                            when (err) {
                                StyleDmError.LIMIT -> R.string.shopdm_send_err_limit
                                StyleDmError.BLOCKED -> R.string.shopdm_send_err_blocked
                                StyleDmError.FAILED -> R.string.shopdm_send_err_network
                                StyleDmError.LOGIN -> R.string.shopdm_send_err_login
                            },
                        ),
                        fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 17.sp, color = MuyeonColors.danger,
                        modifier = Modifier.weight(1f),
                    )
                    if (err == StyleDmError.FAILED) {
                        Text(
                            stringResource(R.string.shopdm_sheet_retry), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp, color = MuyeonColors.textHead,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !state.sending, onClick = onRetry)
                                .padding(horizontal = 8.dp, vertical = 6.dp).testTag("styleDmSheet.retry"),
                        )
                    }
                }
            }
            InputRow(state, onInput, onSend)
        }
    }
}

/** 상대 인사말 — 시트보다 0.5초 늦게(투명→보임 + 0.9→1 크기). 자리는 처음부터 잡혀 있어 아래 칩이 밀리지 않는다. */
@Composable
private fun GreetingBubble(target: StyleDmTarget) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(StyleDmTimings.GREETING_DELAY_MS)
        launch { p.animateTo(1f, tween(StyleDmTimings.GREETING_ENTER_MS)) }
    }
    Row(
        Modifier.fillMaxWidth().graphicsLayer {
            alpha = p.value
            val s = 0.9f + 0.1f * p.value
            scaleX = s; scaleY = s
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
        },
        verticalAlignment = Alignment.Bottom,
    ) {
        com.muyeon.app.ui.quote.QuoteAvatar(target.recipient.image, target.recipient.name, 28.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            target.greeting.ifBlank { " " }, fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp, color = MuyeonColors.textHead,
            modifier = Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(18.dp)).background(MuyeonColors.groupedBg).padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun InputRow(state: StyleDmUiState, onInput: (String) -> Unit, onSend: () -> Unit) {
    val canSend = state.input.isNotBlank() && !state.sending
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // 내 사진 — 앱에 내 사진 주소가 따로 없어 기본 동그라미(이름 첫 글자 없이).
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MuyeonColors.placeholder),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Person, stringResource(R.string.shopdm_sheet_my_photo),
                tint = Color.White, modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        val hint = stringResource(R.string.shopdm_sheet_placeholder)
        BasicTextField(
            value = state.input,
            onValueChange = onInput,
            enabled = !state.sending,
            textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp, color = MuyeonColors.textHead),
            cursorBrush = SolidColor(MuyeonColors.primary),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
            modifier = Modifier.weight(1f).testTag("styleDmSheet.input"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(MuyeonColors.groupedBg)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.input.isEmpty()) Text(hint, fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.secondary)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(6.dp))
        val sendLabel = stringResource(if (state.sending) R.string.shopdm_sheet_sending else R.string.shopdm_sheet_send)
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(enabled = canSend, onClick = onSend).testTag("styleDmSheet.send"),
            contentAlignment = Alignment.Center,
        ) {
            if (state.sending) CircularProgressIndicator(Modifier.size(20.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
            else Icon(Icons.AutoMirrored.Filled.Send, sendLabel, tint = if (canSend) MuyeonColors.primary else MuyeonColors.chevron, modifier = Modifier.size(22.dp))
        }
    }
}
