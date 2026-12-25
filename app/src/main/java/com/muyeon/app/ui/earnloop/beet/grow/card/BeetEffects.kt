package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

/** 물방울 일곱 개가 비트 위로 톡톡 떨어진다. */
@Composable
internal fun BoxScope.BeetRain() {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(RAIN_MS.toFloat(), tween(RAIN_MS, easing = LinearEasing)) }
    BoxWithConstraints(Modifier.matchParentSize().testTag("beet.rain")) {
        val wide = maxWidth
        RAIN_WAIT.forEachIndexed { i, wait ->
            Image(
                painterResource(R.drawable.ic_beet_drop), null,
                Modifier.width((12 + i % 3 * 4).dp).aspectRatio(20f / 26f).graphicsLayer {
                    val u = ((time.value - wait) / DROP_MS).coerceIn(0f, 1f).toDouble()
                    translationX = (wide * (.34f + i * .053f)).toPx(); translationY = (4 + FALL(u).toFloat()).dp.toPx()
                    scaleX = WIDE(u).toFloat(); scaleY = TALL(u).toFloat(); alpha = if (time.value < wait) 0f else SHOW(u).toFloat()
                },
            )
        }
    }
}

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

private val RAIN_WAIT = intArrayOf(0, 190, 70, 260, 120, 320, 30).toList()
private const val DROP_MS = 560f
private const val RAIN_MS = 880
private val FALL = Keys(.0, -14.0, .82, 74.0, 1.0, 80.0)
private val WIDE = Keys(.0, .6, .82, 1.0, 1.0, 1.7)
private val TALL = Keys(.0, .6, .82, 1.0, 1.0, .3)
private val SHOW = Keys(.0, .0, .2, 1.0, .82, 1.0, 1.0, .0)
private val RISE = Keys(.0, 200.0, .3, 150.0, 1.0, 98.0)
private val EAT = Keys(.0, .6, .3, 1.1, 1.0, .2)
private val SEEN = Keys(.0, .0, .3, 1.0, .8, 1.0, 1.0, .0)
internal const val BITE_MS = 620
/** 물방울이 닿을 때 — 하트와 성장 칸이 그때 튄다. */
internal const val WET_MS = 480
