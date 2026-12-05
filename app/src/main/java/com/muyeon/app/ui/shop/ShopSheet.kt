package com.muyeon.app.ui.shop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ★ 2026-12-06 쇼핑 시트 움직임(영상 프레임 기준) — 다른 앱 시트(Material3·MuyeonSheetState)는 그대로 두고 쇼핑 시트만 쓴다.
 *   필터 시트: 0.40초 spring — 0.30초쯤 끝까지 와서 살짝 넘쳤다가 자리 잡는다. 어두운 배경은 같은 0.4초 동안 짙어진다.
 *   정렬 시트: 0.35초, 넘침 없이 감속.
 */
object ShopSheetMotion {
    /** 감쇠 0.8(넘침 약 1.5%) · 강성 250 → 꼭짓점 약 0.33초, 0.4초쯤 멈춘 것처럼 보인다. */
    val FILTER_OPEN: AnimationSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 250f)
    val SORT_OPEN: AnimationSpec<Float> = tween(350, easing = FastOutSlowInEasing)
    const val FILTER_SCRIM_MS = 400
    const val SORT_SCRIM_MS = 350
    const val CLOSE_MS = 250
    /** 시트 높이의 이만큼 넘게 끌어 내리거나 빠르게 밀면 닫는다. */
    const val DISMISS_FRACTION = 0.25f
    const val DISMISS_VELOCITY = 1800f
}

@Stable
class ShopSheetMotionState internal constructor(private val scope: CoroutineScope) {
    internal val offset = Animatable(Float.MAX_VALUE)
    internal val scrim = Animatable(0f)
    internal var heightPx by mutableIntStateOf(0)
    internal var closing by mutableStateOf(false)
    internal var onClosed: () -> Unit = {}

    /** 내려 보내고(0.25초) 끝나면 [after] — 적용·정렬처럼 닫힌 뒤에 목록을 바꿀 때. */
    fun hide(after: () -> Unit = onClosed) {
        if (closing) return
        closing = true
        scope.launch {
            launch { scrim.animateTo(0f, tween(ShopSheetMotion.CLOSE_MS, easing = LinearEasing)) }
            offset.animateTo(heightPx.toFloat().coerceAtLeast(1f), tween(ShopSheetMotion.CLOSE_MS, easing = FastOutSlowInEasing))
            after()
        }
    }

    internal fun dragBy(dy: Float) {
        if (closing) return
        scope.launch { offset.snapTo((offset.value + dy).coerceIn(0f, heightPx.toFloat())) }
    }

    internal fun settle(velocity: Float) {
        if (closing) return
        if (offset.value > heightPx * ShopSheetMotion.DISMISS_FRACTION || velocity > ShopSheetMotion.DISMISS_VELOCITY) hide()
        else scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 600f)) }
    }
}

@Composable
fun rememberShopSheetMotionState(): ShopSheetMotionState {
    val scope = rememberCoroutineScope()
    return remember { ShopSheetMotionState(scope) }
}

/**
 * 화면 위에 덮는 시트(창을 따로 띄우지 않는다). 손잡이·내용 맨 위에서 끌어 내리기, 바깥 누르기, 뒤로 가기로 닫는다.
 *   [open] 시트가 올라오는 곡선, [scrimMs] 어두운 배경이 짙어지는 시간.
 */
@Composable
fun ShopSheet(
    state: ShopSheetMotionState,
    onDismiss: () -> Unit,
    open: AnimationSpec<Float>,
    scrimMs: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismiss)
    state.onClosed = { dismiss() }
    BackHandler { state.hide() }
    // 처음 높이를 잰 뒤 한 번만 올린다.
    LaunchedEffect(state.heightPx > 0) {
        if (state.heightPx <= 0) return@LaunchedEffect
        state.offset.snapTo(state.heightPx.toFloat())
        launch { state.scrim.animateTo(1f, tween(scrimMs, easing = LinearEasing)) }
        state.offset.animateTo(0f, open)
    }
    val nested = remember(state) {
        object : NestedScrollConnection {
            // 시트가 내려가 있는 동안 위로 밀면 먼저 시트를 올린다.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && state.offset.value > 0f && state.offset.value != Float.MAX_VALUE) {
                    val use = available.y.coerceAtLeast(-state.offset.value)
                    state.dragBy(use)
                    return Offset(0f, use)
                }
                return Offset.Zero
            }
            // 내용이 맨 위인데 더 내리면 시트를 내린다.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) { state.dragBy(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                val o = state.offset.value
                if (o > 0f && o != Float.MAX_VALUE && state.heightPx > 0) { state.settle(available.y); return available }
                return Velocity.Zero
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = state.scrim.value }
                .background(AppColors.Scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.hide() },
        )
        Column(
            modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .offset { IntOffset(0, if (state.heightPx == 0) constraints.maxHeight else state.offset.value.coerceAtMost(state.heightPx.toFloat()).roundToInt()) }
                .onSizeChanged { state.heightPx = it.height }
                // spring 이 살짝 넘칠 때 시트 밑이 비어 보이지 않게 아래로 바탕을 더 그린다.
                .drawBehind { drawRect(AppColors.Surface, topLeft = Offset(0f, size.height - 1f), size = Size(size.width, 400f)) }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(AppColors.Surface)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {} // 시트 안 빈 곳 누름이 바깥으로 새지 않게
                .navigationBarsPadding()
                .imePadding()
                .nestedScroll(nested),
        ) {
            // 손잡이(Material3 기본과 같은 32×4dp, 위아래 22dp) — 끌어서 내린다.
            Box(
                Modifier.fillMaxWidth()
                    .draggable(rememberDraggableState { state.dragBy(it) }, Orientation.Vertical, onDragStopped = { v -> state.settle(v) })
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(32.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(AppColors.TextHint.copy(alpha = 0.4f))) }
            content()
        }
    }
}
