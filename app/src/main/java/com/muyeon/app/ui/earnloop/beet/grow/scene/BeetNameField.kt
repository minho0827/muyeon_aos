package com.muyeon.app.ui.earnloop.beet.grow.scene

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.BeetNaming
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 이름 짓기 — 비워 두고 [확인] 하면 원래 이름으로 부른다. 저장하지 못해도 쓴 이름은 그대로. */
@Composable
internal fun BeetNameField(n: BeetNaming, onName: (String) -> Unit, onDone: () -> Unit) {
    val label = stringResource(R.string.beet_grow_name_label); val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    BeetLineText(stringResource(R.string.beet_grow_name_ask), "beet.scene.ask")
    BasicTextField(
        n.text, onName, enabled = !n.saving, singleLine = true, textStyle = AppTypography.CardTitle16.copy(textAlign = TextAlign.Center, color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.Primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.padding(top = Dimensions.spacingS).width(210.dp).height(46.dp).background(AppColors.Surface, shape).border(1.5.dp, if (focused) AppColors.Primary else AppColors.DividerStrong, shape)
            .onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label }.testTag("beet.name.input"),
        decorationBox = { field -> Box(contentAlignment = Alignment.Center) { if (n.text.isEmpty()) Text(stringResource(R.string.beet_grow_name_hint), style = AppTypography.CardTitle16, color = AppColors.TextHint); field() } },
    )
    n.problem?.let { Text(stringResource(PROBLEM.getValue(it)), style = AppTypography.Body14, color = AppColors.Danger, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Dimensions.spacingS).testTag("beet.name.problem")) }
}

private val PROBLEM = mapOf(BeetNaming.Problem.FAILED to R.string.beet_grow_name_failed, BeetNaming.Problem.BAD_WORD to R.string.beet_grow_name_bad, BeetNaming.Problem.TOO_LONG to R.string.beet_grow_name_long)
