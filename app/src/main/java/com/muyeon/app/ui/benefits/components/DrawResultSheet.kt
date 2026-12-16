package com.muyeon.app.ui.benefits.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.DrawSheetUi
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlin.math.roundToLong

/**
 * ★ 2026-12-16 뽑기 결과 시트(시안 draw) — 시트가 올라온 뒤 숫자가 0 → 당첨 포인트로 0.3초 굴러간다 · [확인] → 동전.
 *   닫기(바깥·뒤로)도 [확인]과 같다(받은 포인트는 이미 적립).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun DrawResultSheet(sheet: DrawSheetUi, onOk: () -> Unit) {
    val n = remember(sheet) { Animatable(0f) }
    LaunchedEffect(sheet) { n.animateTo(sheet.amount.toFloat(), tween(ROLL_MS, delayMillis = SHEET_MS, easing = LinearEasing)) }
    ModalBottomSheet(
        onDismissRequest = onOk,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("benefits.drawSheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            PointCoin(size = 56.dp)
            val shown = PointsFormat.number(n.value.roundToLong())
            Text(
                stringResource(R.string.benefits_draw_result, shown), style = AppTypography.Title22, color = AppColors.TextHead,
                modifier = Modifier.testTag("benefits.drawResult"),
            )
            if (sheet.multiplier > 1) DrawMultiplier(sheet.multiplier)
            MdButton(stringResource(R.string.benefits_draw_ok), onOk, modifier = Modifier.padding(top = Dimensions.spacingS), tag = "benefits.drawOk")
        }
    }
}

private const val SHEET_MS = 200
private const val ROLL_MS = 300

@Composable
private fun DrawMultiplier(multiplier: Int) {
    Text(stringResource(R.string.benefits_draw_multiplier, com.muyeon.app.ui.points.rememberPointCosts().drawMaxMultiplier.coerceAtLeast(multiplier)), style = AppTypography.Sub13, color = AppColors.TextSub)
}
