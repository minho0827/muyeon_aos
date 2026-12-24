package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText

/** 비트가 답을 준비하는 동안 — 단계 줄(있으면) + 점 세 개. */
@Composable
fun TypingView(steps: List<String>) {
    Column {
        if (steps.isNotEmpty()) StepLines(steps)
        TypingDots()
    }
}

/** 지금까지의 단계 — 마지막 줄만 진하게. */
@Composable
private fun StepLines(steps: List<String>) {
    Column(Modifier.padding(start = 4.dp, top = 2.dp, bottom = 8.dp)) {
        steps.forEachIndexed { i, s -> KeepText(s, consultText(13f, 19f, if (i == steps.lastIndex) ConsultColors.ink else ConsultColors.sub)) }
    }
}

/** 점 세 개 — 62×36, 한 주기 1.6초, 0.1초씩 늦게 오르고 흐려진다. */
@Composable
private fun TypingDots() {
    val label = stringResource(R.string.bitc_thinking)
    val time by rememberInfiniteTransition(label = "typing").animateFloat(0f, 1f, infiniteRepeatable(tween(PERIOD_MS, easing = LinearEasing)), label = "t")
    Row(
        Modifier.size(62.dp, 36.dp).background(ConsultColors.bubble, RoundedCornerShape(18.dp)).semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            Box(
                Modifier.size(5.dp).graphicsLayer {
                    val t = Math.floorMod(((time * PERIOD_MS) - i * STAGGER_MS).toInt(), PERIOD_MS) / PERIOD_MS.toFloat()
                    translationY = -3.dp.toPx() * bump(t, 0f, .15f, .31f)
                    alpha = 1f - .7f * bump(t, .44f, .63f, .82f)
                }.background(DotColor, CircleShape),
            )
        }
    }
}

/** [from] 에서 0 → [peak] 에서 1 → [to] 에서 0. */
private fun bump(t: Float, from: Float, peak: Float, to: Float): Float = when {
    t <= from || t >= to -> 0f
    t < peak -> (t - from) / (peak - from)
    else -> (to - t) / (to - peak)
}

private const val PERIOD_MS = 1600
private const val STAGGER_MS = 100
private val DotColor = androidx.compose.ui.graphics.Color(0xFF8E8F94)
