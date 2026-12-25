package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.BALANCE_ANCHOR
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.motion.Keys
import com.muyeon.domain.model.points.BeetForm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 하트 일곱 개가 차례로 떠올라 내 포인트로 날아간다. 첫 하트가 닿을 즈음(0.7초) [onArrived] — 숫자가 오른다. 잔액이 화면 밖이면 오른쪽 위로. */
@Composable
internal fun BeetHeartFlyLayer(id: Long?, form: BeetForm?, anchors: RewardAnchors, onArrived: (Long) -> Unit) {
    val arrived by rememberUpdatedState(onArrived)
    val still = rememberReduceMotion(); val scope = rememberCoroutineScope(); val density = LocalDensity.current
    val time = remember { Animatable(TOTAL_MS.toFloat()) }
    var path by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    val corner = remember { arrayOf(Offset.Zero, Offset.Zero) }
    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        val from = anchors[RewardAnchor.HEARTS]
        if (from == null || still) { arrived(id); return@LaunchedEffect }
        val to = anchors[BALANCE_ANCHOR]?.takeIf { it.height > 0f && it.bottom > 0f }?.let { Offset(it.right - with(density) { 24.dp.toPx() }, it.center.y) } ?: with(density) { Offset(corner[1].x - 48.dp.toPx(), corner[0].y + 72.dp.toPx()) }
        path = (from.topLeft - corner[0]) to (to - corner[0])
        scope.launch { time.snapTo(0f); time.animateTo(TOTAL_MS.toFloat(), tween(TOTAL_MS, easing = LinearEasing)); path = null }
        delay(ARRIVE_MS)
        arrived(id)
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { val r = it.boundsInRoot(); corner[0] = r.topLeft; corner[1] = r.bottomRight }) {
        val (from, to) = path ?: return@Box
        val color = remember(form) { form?.let { BeetLook.of(it).strong } ?: BeetLook.DROP.strong }
        repeat(HEARTS) { i ->
            BeetHeart(color, Modifier.testTag("beet.heartFly").graphicsLayer {
                val u = ((time.value - i * GAP_MS) / FLY_MS).coerceIn(0f, 1f).toDouble()
                val x = from.x + i * (HEART_W + HEART_GAP).toPx(); val s = SIZE(u).toFloat()
                translationX = x + (to.x - size.width / 2 - x) * ALONG(u).toFloat()
                translationY = from.y + (to.y - size.height / 2 - from.y) * UP(u).toFloat() - LIFT(u).toFloat() * 14.dp.toPx()
                scaleX = s; scaleY = s; alpha = FADE(u).toFloat(); transformOrigin = TransformOrigin.Center
            })
        }
    }
}

private val ALONG = Keys(.0, .0, .35, .2, .92, 1.0, 1.0, 1.0)
private val UP = Keys(.0, .0, .35, .25, .92, 1.0, 1.0, 1.0)
private val LIFT = Keys(.0, .0, .35, 1.0, .92, .0, 1.0, .0)
private val SIZE = Keys(.0, 1.0, .35, 1.5, .92, .5, 1.0, .2)
private val FADE = Keys(.0, 1.0, .92, 1.0, 1.0, .0)
private const val HEARTS = 7
private const val GAP_MS = 55
private const val FLY_MS = 760f
private const val TOTAL_MS = 1090
private const val ARRIVE_MS = 700L
