package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppFonts
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetEmotion
import com.muyeon.domain.model.points.BeetEmotions

/** 마스터의 감정 — 배운 것은 누르면 다시 보여 주고, 못 배운 것은 ? 로만 둔다. 이 앱이 모르는 감정은 보이지 않는다. */
@Composable
internal fun BeetFeelings(e: BeetEmotions, strong: Color, onFeel: (String) -> Unit) {
    val known = e.learned.filter { BeetAct.ofEmotion(it.code) != null }
    val cells: List<BeetEmotion?> = known + List((e.total - e.have).coerceAtLeast(0)) { null }
    Column(Modifier.fillMaxWidth().testTag("beet.feelings"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.beet_grow_feel), style = AppTypography.Body14, color = AppColors.TextHead)
            Text(stringResource(R.string.beet_grow_feel_count, e.have, e.total), style = AppTypography.Chip14Selected, color = AppColors.TextHead, modifier = Modifier.testTag("beet.feel.count"))
        }
        cells.withIndex().chunked(COLS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (i, feel) ->
                    if (feel != null) FeelChip(feel, strong, Modifier.weight(1f)) { onFeel(feel.code) } else UnknownChip(strong.takeIf { i == known.size }, Modifier.weight(1f))
                }
                repeat(COLS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FeelChip(e: BeetEmotion, strong: Color, modifier: Modifier, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Box(
        modifier.beetPress(touch).height(CHIP_H).clip(CHIP).background(BeetColors.tint(strong, .2f)).clickable(touch, ripple(), role = Role.Button, onClick = onClick).testTag("beet.feel.${e.code}"),
        contentAlignment = Alignment.Center,
    ) { Text(e.name, style = AppTypography.Body14.copy(fontFamily = AppFonts.Jua), color = AppColors.TextHead, maxLines = 1) }
}

/** [next] 다음에 배울 자리만 점선. */
@Composable
private fun UnknownChip(next: Color?, modifier: Modifier) {
    val say = stringResource(R.string.beet_grow_feel_unknown)
    Box(
        modifier.height(CHIP_H).background(BeetColors.Unknown, CHIP).then(if (next == null) Modifier else Modifier.dashed(next)).clearAndSetSemantics { contentDescription = say; testTag = "beet.feel.unknown" },
        contentAlignment = Alignment.Center,
    ) { Text(stringResource(R.string.beet_grow_unknown_mark), style = AppTypography.Body14.copy(fontFamily = AppFonts.Jua), color = BeetColors.UnknownText) }
}

private fun Modifier.dashed(color: Color) = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(10.dp.toPx()), Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
}

private val CHIP = RoundedCornerShape(10.dp)
private val CHIP_H = 36.dp
private const val COLS = 4
