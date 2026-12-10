package com.muyeon.app.ui.style.write

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.isStyleTitleEnter

private val TitleStyle = AppTypography.Body15.copy(fontSize = 17.sp)
private val EnterKeys = setOf(Key.Enter, Key.NumPadEnter)

/** 제목 칸에 보이는 줄 수(넘치면 칸 안에서 밀린다). */
private const val TITLE_LINES = 2

/**
 * ★ 2026-12-10 스타일 제목 칸 — 두 줄까지 자동으로 늘고, 줄바꿈은 들어가지 않는다.
 *   키보드 확인 키(화면 키보드 [다음] · 줄바꿈을 보내는 키보드 · 외장 키보드 Enter)는 모두 [onNext](본문).
 */
@Composable
fun StyleTitleField(value: String, onChange: (String) -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    HintBox(value.isEmpty(), stringResource(R.string.style_compose_title_hint, StyleLimits.TITLE_MAX), TitleStyle, modifier) {
        BasicTextField(
            value, { v -> if (isStyleTitleEnter(value, v)) onNext() else onChange(v) },
            maxLines = TITLE_LINES, textStyle = TitleStyle.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.Primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                val enter = e.key in EnterKeys
                if (enter && e.type == KeyEventType.KeyDown) onNext()
                enter
            }.testTag("style.compose.title"),
        )
    }
}

/** 스타일 본문 칸 — 줄바꿈 가능. */
@Composable
fun StyleBodyField(value: String, onChange: (String) -> Unit, focus: FocusRequester, modifier: Modifier = Modifier) {
    HintBox(value.isEmpty(), stringResource(R.string.style_compose_body_hint), AppTypography.Body14, modifier) {
        BasicTextField(
            value, onChange, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.Primary),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("style.compose.body"),
        )
    }
}

/** 테두리 없는 글자 칸 — 비었을 때 회색 안내. */
@Composable
private fun HintBox(empty: Boolean, hint: String, style: TextStyle, modifier: Modifier, field: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth()) {
        if (empty) Text(hint, style = style, color = AppColors.TextHint)
        field()
    }
}
