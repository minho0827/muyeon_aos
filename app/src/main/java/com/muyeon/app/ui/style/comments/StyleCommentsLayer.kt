package com.muyeon.app.ui.style.comments

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * ★ 2026-12-05 스타일 댓글 시트 — 화면 안 레이어. 무용연 iOS Shell/Style/Comments/StyleCommentsLayer.swift(커밋 2ffbb4c)를 옮겼다.
 *
 *   왜 ModalBottomSheet 가 아닌가: 시스템 시트는 화면 바깥 창(다이얼로그)에 뜬다. 시트 안에서 작성자를 눌러 상대 스타일 페이지로 가면
 *   페이지가 시트 **아래**에 깔린다. 상세 화면 안 레이어로 그리면 상대 페이지가 시트째로 덮고, 뒤로 오면 시트·스크롤·쓰던 글이 그대로다
 *   (열림 여부·글은 ViewModel 의 StyleCommentsModel, 키움·스크롤은 rememberSaveable — 내비 뒤로 쌓인 화면도 저장된다).
 *   ⚠️ 이 시트는 앱 공통 시트의 "30% 끌면 닫기" 규칙을 쓰지 않는다 — iOS 와 같은 "예상 이동량" 규칙(아래 값)을 쓴다.
 *
 *   ── 값 대응표(iOS pt → AOS dp 같은 수, 초 → 밀리초) ───────────────────────────────
 *   어두운 막                 검정 50%(AppColors.scrim)            → AppColors.Scrim · 누르면 닫힘
 *   반쯤 높이(처음)           판 높이 × 0.65                        → 같은 값 [StyleCommentsLayerMetrics.MEDIUM_FRACTION]
 *   거의 전체 높이            판 높이 − 위 안전영역 − 8             → 판 높이 − 상태바 − 8dp
 *   판 높이                   화면 맨 위 ~ 키보드 윗변              → 레이어 높이 − WindowInsets.ime
 *   키보드가 뜨면             거의 전체로(easeOut 0.2)              → 200ms
 *   위 모서리                 24                                    → 24dp
 *   아래 여백                 키보드 없을 때 홈 인디케이터(34)·있을 때 0 → 키보드 없을 때 내비게이션 바 높이·있을 때 0
 *   끌기 영역(손잡이·머리)     위 56pt · 오른쪽 60pt 비움((i) 버튼)  → 56dp · 60dp
 *   몸통 끌기                 10pt 움직였을 때 한 번 판정           → 10dp, [StyleSheetDragRules.owner]
 *   손 뗐을 때(예상 이동량)    < −80 키우기 · 전체에서 >120 이고 남는 높이 > 반쯤×0.5 → 반쯤 · >120 닫기 · 그 밖 제자리
 *                             → 같은 수(dp). 예상 이동량 = 이동량 + 손 뗄 때 속도(dp/s) × 0.499
 *                               (UIKit 기본 감속률 0.998 의 투영식 v/1000 × 0.998/(1−0.998) — iOS predictedEndTranslation 과 같은 꼴)
 *   움직임                    열기 easeOut 0.25 · 닫기 0.2 · 제자리/키우기 0.22 → 250 · 200 · 220ms, easeOut = CubicBezier(0,0,0.58,1)
 *   시스템 뒤로               (iOS 없음)                             → 시트 닫기(갤럭시 뒤로 버튼은 맨 위 레이어부터 닫는 게 기본)
 */
object StyleCommentsLayerMetrics {
    const val MEDIUM_FRACTION = 0.65f
    val LargeTopGap = 8.dp
    val CornerRadius = 24.dp
    val HandleZone = 56.dp
    val HandleZoneTrailingGap = 60.dp
    val ExpandProjected = (-80).dp
    val CloseProjected = 120.dp
    const val COLLAPSE_KEEP_FRACTION = 0.5f
    const val OPEN_MILLIS = 250
    const val CLOSE_MILLIS = 200
    const val SNAP_MILLIS = 220
    const val KEYBOARD_EXPAND_MILLIS = 200
    /** 예상 이동량 = 이동량 + 속도 × 이 값(초). */
    const val PROJECTION_SECONDS = 0.499f
    /** iOS easeOut. */
    val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
}

// ── 끌기 판정 규칙 (iOS StyleSheetDragRules 와 같은 값) ──

enum class StyleSheetDragOwner { SHEET, CONTENT }

object StyleSheetDragRules {
    /** 판정 전 손이 이만큼(dp) 움직여야 한다. 탭·길게 누르기는 판정에 안 들어온다. */
    val DecideDistance = 10.dp

    /** [startY] 시트 윗변에서 손이 처음 닿은 곳까지. 0 ..< handleZone 이면 손잡이·머리(늘 시트). */
    fun owner(startY: Float, handleZone: Float, listAtTop: Boolean, dx: Float, dy: Float): StyleSheetDragOwner {
        if (startY >= 0f && startY < handleZone) return StyleSheetDragOwner.SHEET
        if (abs(dy) <= abs(dx)) return StyleSheetDragOwner.CONTENT
        return if (listAtTop && dy > 0f) StyleSheetDragOwner.SHEET else StyleSheetDragOwner.CONTENT
    }

    /** 손을 뗐을 때 — 키우기 · 반쯤으로 · 닫기 · 제자리. 값은 모두 같은 단위(px). */
    enum class Finish { EXPAND, COLLAPSE, CLOSE, STAY }

    fun finish(projected: Float, expanded: Boolean, base: Float, medium: Float, expandAt: Float, closeAt: Float): Finish = when {
        projected < expandAt -> Finish.EXPAND
        expanded && projected > closeAt && base - projected > medium * StyleCommentsLayerMetrics.COLLAPSE_KEEP_FRACTION -> Finish.COLLAPSE
        projected > closeAt -> Finish.CLOSE
        else -> Finish.STAY
    }
}

/** 시트 안 목록 — 맨 위일 때만 아래로 끄는 손이 시트를 내린다. 시트를 끄는 중엔 목록을 잠근다. */
class StyleCommentsScrollState {
    var atTop by mutableStateOf(true)
    var sheetDragging by mutableStateOf(false)
}

val LocalStyleCommentsScroll = staticCompositionLocalOf<StyleCommentsScrollState?> { null }

/**
 * 상세 화면 맨 위(Box 안 마지막)에 둔다. [onClosed] — 내려가는 움직임이 끝난 뒤 부른다(열림 상태를 내린다).
 *   [content] 는 시트 몸(StyleCommentsSheet).
 */
@Composable
fun StyleCommentsLayer(onClosed: () -> Unit, content: @Composable () -> Unit) {
    val M = StyleCommentsLayerMetrics
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = remember { StyleCommentsScrollState() }

    var expanded by rememberSaveable { mutableStateOf(false) }
    /** 여는 움직임을 이미 했나 — 상대 스타일 페이지에서 돌아오면 다시 올라오지 않고 그 자리에 있다. */
    var shown by rememberSaveable { mutableStateOf(false) }
    val appear = remember { Animatable(if (shown) 1f else 0f) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    var expandMillis by remember { mutableStateOf(M.SNAP_MILLIS) }

    val imeBottom = WindowInsets.ime.getBottom(density)
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val statusTop = WindowInsets.statusBars.getTop(density)

    LaunchedEffect(Unit) {
        if (!shown) { appear.animateTo(1f, tween(M.OPEN_MILLIS, easing = M.EaseOut)); shown = true }
    }
    // 키보드가 뜨면 거의 전체로.
    val imeInsets = WindowInsets.ime
    LaunchedEffect(Unit) {
        snapshotFlow { imeInsets.getBottom(density) > 0 }.collect { up -> if (up) { expandMillis = M.KEYBOARD_EXPAND_MILLIS; expanded = true } }
    }

    fun close() {
        if (closing) return
        closing = true
        focus.clearFocus(force = true)
        keyboard?.hide()
        // dragOffset 은 그대로 둔다 — 0 으로 되돌리는 움직임과 겹치면 위로 한 번 튄다(iOS 같음).
        scope.launch { appear.animateTo(0f, tween(M.CLOSE_MILLIS, easing = M.EaseOut)); onClosed() }
    }
    fun animateDragTo0() {
        val from = dragOffset
        scope.launch { animate(from, 0f, animationSpec = tween(M.SNAP_MILLIS, easing = M.EaseOut)) { v, _ -> dragOffset = v } }
    }

    BackHandler { close() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layerH = constraints.maxHeight.toFloat()
        val stageH = layerH - imeBottom
        val largeH = stageH - statusTop - with(density) { M.LargeTopGap.toPx() }
        val mediumH = min(stageH * M.MEDIUM_FRACTION, largeH)
        val baseH by animateFloatAsState(
            if (expanded) largeH else mediumH, tween(expandMillis, easing = M.EaseOut), label = "commentsBase",
        )
        // 위로 끌면 키우고, 아래로 끌면 크기는 그대로 두고 통째로 내린다(높이를 줄이면 안이 떨린다).
        val height = min(largeH, baseH - min(dragOffset, 0f))
        val dragDown = max(dragOffset, 0f)
        val offsetY = dragDown + (1f - appear.value) * height
        val sheetTop = stageH - height + offsetY

        val geo = rememberUpdatedState(Triple(sheetTop, mediumH, largeH))
        val expandedNow = rememberUpdatedState(expanded)

        fun finishDrag(projected: Float) {
            val (_, medium, large) = geo.value
            val base = if (expandedNow.value) large else medium
            with(density) {
                when (StyleSheetDragRules.finish(projected, expandedNow.value, base, medium, M.ExpandProjected.toPx(), M.CloseProjected.toPx())) {
                    StyleSheetDragRules.Finish.EXPAND -> { expandMillis = M.SNAP_MILLIS; animateDragTo0(); expanded = true }
                    StyleSheetDragRules.Finish.COLLAPSE -> { expandMillis = M.SNAP_MILLIS; animateDragTo0(); expanded = false }
                    StyleSheetDragRules.Finish.CLOSE -> close()
                    StyleSheetDragRules.Finish.STAY -> animateDragTo0()
                }
            }
        }

        Box(
            Modifier.fillMaxSize()
                // 끌기 판정은 움직이지 않는 레이어 좌표로 잰다(시트 좌표면 시트가 따라 움직여 값이 튄다 — iOS global 과 같다).
                .pointerInput(Unit) {
                    val handlePx = M.HandleZone.toPx()
                    val trailingPx = M.HandleZoneTrailingGap.toPx()
                    val decidePx = StyleSheetDragRules.DecideDistance.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (closing) return@awaitEachGesture
                        val top = geo.value.first
                        if (down.position.y < top) return@awaitEachGesture // 어두운 막 — 막이 누름을 받는다
                        val startY = down.position.y - top
                        val inHandle = startY < handlePx && down.position.x < size.width - trailingPx
                        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                        // null: 판정 전, false: 목록 일, true: 시트 일. 손잡이·머리는 처음부터 시트(최소 거리 0 — 툭 내려감 방지).
                        var owner: Boolean? = if (inHandle) true else null
                        var startDy = 0f
                        var lastDy = 0f
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(ch.uptimeMillis, ch.position)
                            val dx = ch.position.x - down.position.x
                            val dy = ch.position.y - down.position.y
                            lastDy = dy
                            if (!ch.pressed) break
                            if (owner == null) {
                                if (hypot(dx, dy) < decidePx) continue
                                owner = StyleSheetDragRules.owner(-1f, 0f, scroll.atTop, dx, dy) == StyleSheetDragOwner.SHEET
                                startDy = dy
                                if (owner == true) scroll.sheetDragging = true
                            }
                            if (owner == true) {
                                ch.consume()
                                dragOffset = if (inHandle) dy else max(dy - startDy, 0f)
                            }
                        }
                        val engaged = owner == true
                        scroll.sheetDragging = false
                        if (engaged && !closing) {
                            val v = tracker.calculateVelocity().y
                            val projected = (lastDy - startDy) + v * M.PROJECTION_SECONDS
                            finishDrag(if (inHandle) projected else max(projected, 0f))
                        }
                    }
                },
        ) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = appear.value }
                    .background(AppColors.Scrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
            )
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = with(density) { imeBottom.toDp() })
                    .offset { IntOffset(0, offsetY.roundToInt()) }
                    .fillMaxWidth()
                    .height(with(density) { height.coerceAtLeast(0f).toDp() })
                    .clip(RoundedCornerShape(topStart = M.CornerRadius, topEnd = M.CornerRadius))
                    .background(AppColors.Surface)
                    // 시트 몸이 누름을 먹어 막까지 내려가지 않게.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(bottom = with(density) { max(navBottom - imeBottom, 0).toDp() }),
            ) {
                CompositionLocalProvider(LocalStyleCommentsScroll provides scroll) { content() }
            }
        }
    }
}
