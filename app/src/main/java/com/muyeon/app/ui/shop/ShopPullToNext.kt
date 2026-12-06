package com.muyeon.app.ui.shop

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * 지금 아래쪽으로 당긴 정도(0~1, 기준 80dp에 닿으면 1)와 기준을 넘겼는지 — 목록 끝 "다음으로 이동" 안내가 읽는다.
 *   읽기를 람다로 두어 당기는 동안 목록 전체가 다시 그려지지 않게 한다(안내의 graphicsLayer 만 바뀐다).
 */
internal class ShopPullProgress(val next: () -> Float, val armed: () -> Boolean)

internal val LocalShopPull = androidx.compose.runtime.staticCompositionLocalOf { ShopPullProgress({ 0f }, { false }) }

/** 끝에서 당겨 넘기는 기준(영상 약 80pt) · 당김 저항(손가락 1 → 화면 0.5). */
internal object ShopPullTimings {
    val THRESHOLD = 80.dp
    const val RESIST = 0.5f
    const val SETTLE_MS = 200
}

/**
 * ★ 2026-12-06 카테고리 페이지 끝에서 당겨 다음·이전 카테고리로(영상 1.3~36초).
 *   - 맨 아래에서 더 위로 당기면 내용이 따라 올라오며 "다음으로 이동"이 보이고, 기준(80dp)을 넘겨 손을 떼면 [onNext].
 *   - 맨 위에서 아래로 당기면 "이전으로 이동", 같은 기준으로 [onPrev].
 *   - 기준을 넘는 순간 짧은 진동 · 글자가 진해진다. 못 넘기면 0.2초 동안 제자리로.
 *   안쪽 목록의 끝 넘침 효과(늘어남)는 부르는 쪽이 끈다(이 당김과 겹치지 않게).
 */
@Composable
fun ShopPullToNext(
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val threshold = with(density) { ShopPullTimings.THRESHOLD.toPx() }
    val haptic = LocalHapticFeedback.current
    var pullPx by remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }
    val prevOk by rememberUpdatedState(hasPrev)
    val nextOk by rememberUpdatedState(hasNext)
    val goPrev by rememberUpdatedState(onPrev)
    val goNext by rememberUpdatedState(onNext)

    fun setPull(v: Float) {
        pullPx = v
        val nowArmed = kotlin.math.abs(v) >= threshold
        if (nowArmed && !armed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        armed = nowArmed
    }

    val connection = remember(threshold) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val p = pullPx
                // 당겨 둔 만큼을 먼저 되돌린다(반대로 밀면 목록이 아니라 당김이 줄어든다).
                if (p < 0f && available.y > 0f) {
                    val c = minOf(available.y, -p / ShopPullTimings.RESIST)
                    setPull(p + c * ShopPullTimings.RESIST)
                    return Offset(0f, c)
                }
                if (p > 0f && available.y < 0f) {
                    val c = maxOf(available.y, -p / ShopPullTimings.RESIST)
                    setPull(p + c * ShopPullTimings.RESIST)
                    return Offset(0f, c)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && nextOk) { setPull(pullPx + available.y * ShopPullTimings.RESIST); return available }
                if (available.y > 0f && prevOk) { setPull(pullPx + available.y * ShopPullTimings.RESIST); return available }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val p = pullPx
                if (p == 0f) return Velocity.Zero
                armed = false
                when {
                    // 넘기면 지금 페이지는 바로 비우고(당김 0), 다음 페이지가 올라온다.
                    p <= -threshold && nextOk -> { pullPx = 0f; goNext() }
                    p >= threshold && prevOk -> { pullPx = 0f; goPrev() }
                    else -> animate(p, 0f, animationSpec = tween(ShopPullTimings.SETTLE_MS)) { v, _ -> pullPx = v }
                }
                return available
            }
        }
    }

    val progress = remember(threshold) {
        ShopPullProgress(next = { (-pullPx / threshold).coerceIn(0f, 1f) }, armed = { armed && pullPx < 0f })
    }
    Box(modifier.clipToBounds().nestedScroll(connection)) {
        Box(Modifier.graphicsLayer { translationY = pullPx }) {
            androidx.compose.runtime.CompositionLocalProvider(LocalShopPull provides progress) { content() }
        }
        // 위에서 당기면 내용 위로 "이전으로 이동"이 내려온다.
        if (pullPx > 0f) {
            PullLabel(
                text = stringResource(R.string.shop_pull_prev), up = true, armed = armed,
                modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = pullPx - size.height - with(density) { 8.dp.toPx() } }.testTag("shop.pull.prev"),
            )
        }
    }
}

/** 안내 한 줄 — 아이콘(겹 꺾쇠) + 글. 기준을 넘기면 진하게. 맨 아래 안내는 목록 끝 칸으로 부르는 쪽이 둔다. */
@Composable
fun PullLabel(text: String, up: Boolean, armed: Boolean, modifier: Modifier = Modifier) {
    val color = if (armed) AppColors.TextHead else AppColors.TextHint
    Row(
        modifier.fillMaxWidth().height(40.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_shop_next), null, tint = color, modifier = Modifier.size(16.dp).rotate(if (up) 180f else 0f))
        Text(text, style = AppTypography.Caption12, color = color, maxLines = 1)
    }
}

/** 안내가 내용보다 더 올라가는 최대 거리 — 영상처럼 손가락을 따라 올라오되 기준(80dp)에서 멈춘다. */
internal val HINT_FOLLOW_MAX = 28.dp

/**
 * 목록 끝 "다음으로 이동" 칸. 당기기 전에는 흐리게(40%) 있다가, 당기는 만큼 내용보다 더 위로 따라 올라오며(최대 28dp)
 *   진해지고, 기준을 넘기면 진한 글자로 바뀐다(영상 8.2~8.5초).
 */
@Composable
fun ShopNextHint(modifier: Modifier = Modifier) {
    val pull = LocalShopPull.current
    val followPx = with(LocalDensity.current) { HINT_FOLLOW_MAX.toPx() }
    Box(
        modifier.fillMaxWidth().testTag("shop.pull.next").graphicsLayer {
            val p = pull.next()
            translationY = -p * followPx
            alpha = 0.4f + 0.6f * p
        },
    ) {
        PullLabel(stringResource(R.string.shop_pull_next), up = false, armed = pull.armed())
    }
}

