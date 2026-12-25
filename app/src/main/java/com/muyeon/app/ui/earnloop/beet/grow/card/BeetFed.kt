package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors

/** 이 단계에서 먹은 간식 — 몇 개면 칸으로, 많으면 긴 막대로. 더 먹을 것이 없으면 자리만 둔다. */
@Composable
internal fun BeetFed(have: Int, need: Int, strong: Color, popMs: Int) {
    val say = stringResource(R.string.beet_grow_fed, need, have)
    val modifier = Modifier.padding(top = 10.dp).testTag("beet.fed").semantics { contentDescription = say }
    when {
        need <= 0 -> Spacer(Modifier.padding(top = 10.dp).height(BAR_H))
        need <= FEW -> BeetFedCells(have, need, strong, popMs, modifier)
        else -> BeetFedBar(have.toFloat() / need, strong, popMs, modifier)
    }
}

@Composable
private fun BeetFedCells(have: Int, need: Int, strong: Color, popMs: Int, modifier: Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    repeat(need) { i -> Box(Modifier.beetPop(if (i < have) 1 else 0, popMs).width(24.dp).height(BAR_H).background(if (i < have) strong else AppColors.Surface, RoundedCornerShape(4.dp))) }
}

@Composable
private fun BeetFedBar(ratio: Float, strong: Color, popMs: Int, modifier: Modifier) {
    val shown by animateFloatAsState(ratio.coerceIn(0f, 1f), tween(FILL_MS, delayMillis = popMs), label = "beet.fed")
    Box(modifier.width(BAR_W).height(BAR_H).clip(RoundedCornerShape(4.dp)).background(AppColors.Surface)) { Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(strong, RoundedCornerShape(4.dp))) }
}

private const val FEW = 7
private const val FILL_MS = 420
private val BAR_W = 200.dp
private val BAR_H = 8.dp
