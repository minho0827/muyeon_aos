package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import kotlinx.coroutines.delay

/** 숫자([count])가 늘면 톡 튀어나온다(.3 → 1.45 → 1, 0.42초). [waitMs] 는 물방울이나 간식이 닿을 때까지. */
internal fun Modifier.beetPop(count: Int, waitMs: Int = 0): Modifier = composed {
    val still = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        if (count <= seen || still) { seen = count; return@LaunchedEffect }
        scale.snapTo(FROM); seen = count
        delay(waitMs.toLong())
        scale.animateTo(1f, keyframes { durationMillis = 420; 1.45f at 210 })
    }
    graphicsLayer { val s = if (count > seen && !still) FROM else scale.value; scaleX = s; scaleY = s }
}

private const val FROM = .3f
