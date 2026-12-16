package com.muyeon.app.ui.benefits.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle

/**
 * ★ 2026-12-16 숫자 굴림(시안 kit.roll) — 바뀐 글자만 아래에서 위로 올라온다(0.25초). 같은 글자는 그대로.
 *   읽기(접근성·UI 시험)는 글자 전체 하나로.
 */
@Composable
fun RollingNumber(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        // 오른쪽 끝(P)을 기준으로 자리를 맞춘다 — 자릿수가 늘어도 뒤 글자가 흔들리지 않게.
        text.reversed().withIndex().reversed().forEach { (fromEnd, ch) ->
            androidx.compose.runtime.key(fromEnd) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(tween(ROLL_MS)) { it } togetherWith slideOutVertically(tween(ROLL_MS)) { -it })
                    },
                    label = "roll",
                ) { c -> Text(c.toString(), style = style, color = color, maxLines = 1) }
            }
        }
    }
}

private const val ROLL_MS = 250
