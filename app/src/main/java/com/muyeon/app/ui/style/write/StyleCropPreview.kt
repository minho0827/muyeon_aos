package com.muyeon.app.ui.style.write

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.muyeon.app.R
import com.muyeon.app.ui.components.imageLoadingPainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-10 고르기 화면의 큰 사진 — 보이는 그대로 잘린다([cropRect]).
 *   두 손가락으로 확대, 한 손가락으로 옮기기. 손을 대는 동안 3분할 선, 떼면 0.2초 동안 올바른 자리로 되돌아간다.
 *   움직이는 동안의 값은 그리기 단계에서만 읽고(다시 구성하지 않는다), 손을 뗄 때 [onCrop] 으로 넘긴다.
 */
@Composable
fun StyleCropPreview(pick: StylePick, ratio: StyleRatio, crop: StyleCropState, onCrop: (String, StyleCropState) -> Unit) {
    val (targetW, targetH) = styleStageFraction(ratio.aspect)
    val frameW by animateFloatAsState(targetW, tween(FRAME_MS), label = "frameW")
    val frameH by animateFloatAsState(targetH, tween(FRAME_MS), label = "frameH")
    val scope = rememberCoroutineScope()
    val commit by rememberUpdatedState(onCrop)
    // 사진·비율이 바뀌면 새로 — 저장된 자리에서 시작.
    val live = remember(pick.id, ratio) { StyleCropLive(pick, ratio.aspect, crop, scope) { commit(pick.id, it) } }
    val label = stringResource(R.string.style_pick_preview)
    val zoom = stringResource(R.string.style_pick_zoom, crop.scaleLabel())
    BoxWithConstraints(
        Modifier.fillMaxWidth(frameW).fillMaxHeight(frameH).clipToBounds().testTag("style.pick.preview")
            .semantics { contentDescription = label; stateDescription = zoom }
            .pointerInput(live) { detectCropGestures(live) },
        contentAlignment = Alignment.Center,
    ) {
        StyleCropImage(pick, live, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        StyleCropGrid(live.touching)
    }
}

/** 손가락으로 움직이는 동안의 값. */
@Stable
internal class StyleCropLive(
    val pick: StylePick, private val aspect: Float, initial: StyleCropState,
    private val scope: CoroutineScope, private val onCommit: (StyleCropState) -> Unit,
) {
    var state by mutableStateOf(initial.valid(pick.width, pick.height, aspect))
        private set
    var touching by mutableStateOf(false)
        private set
    private var settling: Job? = null

    fun begin() {
        settling?.cancel()
        touching = true
    }

    fun move(frameW: Float, frameH: Float, zoom: Float, pan: Offset, fromCenter: Offset) {
        state = state.moved(pick.width, pick.height, frameW, frameH, zoom, pan.x, pan.y, fromCenter.x, fromCenter.y)
    }

    /** 손을 뗌 — 값은 바로 넘기고(바로 [다음]을 눌러도 맞게), 그림만 되돌아간다. */
    fun end() {
        touching = false
        val from = state
        val to = from.valid(pick.width, pick.height, aspect)
        onCommit(to)
        if (from == to) return
        settling = scope.launch {
            Animatable(0f).animateTo(1f, tween(SETTLE_MS)) {
                val t = value
                state = StyleCropState(from.scale + (to.scale - from.scale) * t, from.cx + (to.cx - from.cx) * t, from.cy + (to.cy - from.cy) * t)
            }
            state = to
        }
    }
}

private suspend fun PointerInputScope.detectCropGestures(live: StyleCropLive) = awaitEachGesture {
    awaitFirstDown()
    live.begin()
    var started = false
    var travelled = Offset.Zero
    do {
        val e = awaitPointerEvent()
        val pan = e.calculatePan()
        if (!started) {
            travelled += pan
            started = travelled.getDistance() > viewConfiguration.touchSlop || e.changes.count { it.pressed } > 1
        }
        if (started) {
            val centroid = e.calculateCentroid(useCurrent = false)
            if (centroid.isSpecified) {
                live.move(size.width.toFloat(), size.height.toFloat(), e.calculateZoom(), pan, centroid - Offset(size.width / 2f, size.height / 2f))
            }
            e.changes.forEach { if (it.positionChanged()) it.consume() }
        }
    } while (e.changes.any { it.pressed })
    live.end()
}

/** 틀을 꽉 채운 크기로 놓고 그리기 단계에서 확대·이동([cropPlacement]). 확대해도 흐리지 않게 줄이지 않은 사진. */
@Composable
private fun StyleCropImage(pick: StylePick, live: StyleCropLive, frameW: Float, frameH: Float) {
    val context = LocalContext.current
    val request = remember(pick.uri) { ImageRequest.Builder(context).data(pick.uri).size(SOURCE_MAX, SOURCE_MAX).build() }
    val (w, h) = cropImageSize(pick.width, pick.height, frameW, frameH)
    val size = with(LocalDensity.current) { w.toDp() to h.toDp() }
    val loading = imageLoadingPainter()
    AsyncImage(
        request, null,
        Modifier.requiredSize(size.first, size.second).graphicsLayer {
            val p = cropPlacement(pick.width, pick.height, frameW, frameH, live.state)
            scaleX = p.scale
            scaleY = p.scale
            translationX = p.dx
            translationY = p.dy
        },
        placeholder = loading, error = loading, contentScale = ContentScale.FillBounds,
    )
}

/** 3분할 선 — 손을 대는 동안만, 떼면 0.2초 동안 사라진다. */
@Composable
private fun StyleCropGrid(visible: Boolean) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) GRID_IN_MS else GRID_OUT_MS), label = "cropGrid")
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
        val line = Color.White.copy(alpha = GRID_ALPHA)
        val stroke = 1.dp.toPx()
        for (i in 1..2) {
            val x = size.width * i / 3f
            val y = size.height * i / 3f
            drawLine(line, Offset(x, 0f), Offset(x, size.height), stroke)
            drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
        }
    }
}

private const val FRAME_MS = 200
private const val SETTLE_MS = 200
private const val GRID_IN_MS = 80
private const val GRID_OUT_MS = 200
private const val GRID_ALPHA = 0.6f
private const val SOURCE_MAX = 2048
