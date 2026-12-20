package com.muyeon.app.ui.benefits.motion

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ★ 2026-12-16 동전 날아가는 움직임(시안 kit.fly) — 출발 자리 → 잔액 숫자까지 동전 4개가 0.07초 간격으로 곡선을 그리며 0.55초.
 *   자리는 [Modifier.rewardAnchor] 로 이름을 붙여 둔다(화면 좌표). 출발·도착 자리가 화면에 없으면 바로 끝낸다.
 */
@Stable
class RewardAnchors {
    internal val rects = mutableStateMapOf<String, Rect>()
    operator fun get(name: String): Rect? = rects[name]
}

@Composable
fun rememberRewardAnchors(): RewardAnchors = remember { RewardAnchors() }

/** 자리 이름 붙이기 — 그 칸이 목록에서 빠지면(화면 밖) 자리도 지운다(낡은 자리로 날아가지 않게). */
fun Modifier.rewardAnchor(anchors: RewardAnchors, name: String): Modifier = composed {
    androidx.compose.runtime.DisposableEffect(anchors, name) { onDispose { anchors.rects.remove(name) } }
    onGloballyPositioned { anchors.rects[name] = it.boundsInRoot() }
}

/** 잔액 숫자 자리 이름(도착). */
const val BALANCE_ANCHOR = "balance"

/**
 * @param id 움직임 번호 — 바뀔 때마다 새로 돈다.
 */
@Composable
fun CoinFlyLayer(id: Long?, from: String?, anchors: RewardAnchors, onDone: (Long) -> Unit, modifier: Modifier = Modifier) {
    val done by rememberUpdatedState(onDone)
    val coins = remember { List(COUNT) { Animatable(0f) } }
    val density = LocalDensity.current
    val origin = remember { arrayOf(Offset.Zero, Offset.Zero) }
    val layerTopLeft = remember { arrayOf(Offset.Zero) }
    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        val a = from?.let { anchors[it] }
        val b = anchors[BALANCE_ANCHOR]
        // 자리가 화면 밖(목록에서 밀려남)이면 움직임 없이 바로 끝 — 숫자만 바뀐다.
        val visible = { r: Rect -> r.height > 0f && r.bottom > 0f && r.top < with(density) { 4000.dp.toPx() } }
        if (a == null || b == null || !visible(a) || !visible(b)) { done(id); return@LaunchedEffect }
        origin[0] = a.center
        origin[1] = Offset(b.right - with(density) { 14.dp.toPx() }, b.center.y)
        coins.forEach { it.snapTo(0f) }
        coroutineScope {
            coins.forEachIndexed { k, c ->
                launch { c.animateTo(1f, tween(FLY_MS, delayMillis = k * STAGGER_MS, easing = FastOutSlowInEasing)) }
            }
        }
        done(id)
    }
    if (id == null) return
    Box(modifier.fillMaxSize().onGloballyPositioned { layerTopLeft[0] = it.boundsInRoot().topLeft }.testTag("benefits.coinFly")) {
        val s = origin[0] - layerTopLeft[0]
        val e = origin[1] - layerTopLeft[0]
        val half = with(density) { (COIN / 2).toPx() }
        coins.forEachIndexed { k, c ->
            val p = c.value
            if (p <= 0f || p >= 1f) return@forEachIndexed
            // 2차 곡선 — 가운데 조절점은 위로 40dp, 동전마다 옆으로 조금씩 다르게.
            val ctrl = Offset((s.x + e.x) / 2 + with(density) { (50 - k * 18).dp.toPx() }, minOf(s.y, e.y) - with(density) { 40.dp.toPx() })
            val x = (1 - p) * (1 - p) * s.x + 2 * (1 - p) * p * ctrl.x + p * p * e.x
            val y = (1 - p) * (1 - p) * s.y + 2 * (1 - p) * p * ctrl.y + p * p * e.y
            Image(
                painterResource(R.drawable.ic_point_coin), contentDescription = null,
                modifier = Modifier.offset { IntOffset((x - half).roundToInt(), (y - half).roundToInt()) }
                    .size(COIN).scale(1f - 0.4f * p).fadeAlpha(if (p > 0.95f) (1f - p) * 20f else 1f),
            )
        }
    }
}

private const val COUNT = 4
private const val FLY_MS = 550
private const val STAGGER_MS = 70
private val COIN = 26.dp
