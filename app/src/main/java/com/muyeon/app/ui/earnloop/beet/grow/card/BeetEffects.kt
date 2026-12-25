package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.motion.Keys
import com.muyeon.app.ui.earnloop.beet.grow.store.BeetSnackArt

/** 간식이 아래에서 떠올라 비트 입으로 들어간다. */
@Composable
internal fun BoxScope.BeetBite(snack: String?) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(BITE_MS, easing = LinearEasing)) }
    Image(
        painterResource(BeetSnackArt.of(snack)), null,
        Modifier.align(Alignment.TopCenter).size(44.dp).testTag("beet.bite").graphicsLayer {
            val u = time.value.toDouble()
            translationY = RISE(u).toFloat().dp.toPx(); scaleX = EAT(u).toFloat(); scaleY = scaleX; alpha = SEEN(u).toFloat()
        },
    )
}

private val RISE = Keys(.0, 200.0, .3, 150.0, 1.0, 98.0)
private val EAT = Keys(.0, .6, .3, 1.1, 1.0, .2)
private val SEEN = Keys(.0, .0, .3, 1.0, .8, 1.0, 1.0, .0)
/** 간식이 닿을 때 — 하트와 성장 칸이 그때 튄다. */
internal const val BITE_MS = 620
