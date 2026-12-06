package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.muyeon.domain.model.style.formatStylePrice
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.muyeon.app.ui.theme.AppColors
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleTag
import kotlin.math.roundToInt

/*
 * ★ 2026-12-05 사진 위 상품 칩 — PACERA ShoeTagComponents(ShoeTagOverlay·imageRect) 를 무용연 토큰으로 옮겼다.
 *   iOS StyleTagViews 와 같은 규칙:
 *   - 태그 x·y 는 **원본 사진 안의 비율 0~1**. 오버레이는 사진과 같은 Box 를 채우고, 사진이 그 안에서 실제로
 *     차지한 사각형을 imageAspect + contentScale 로 계산해 그 위에 점을 놓는다(Crop 으로 잘린 곳의 칩은 그리지 않는다).
 *   - 말풍선: 점(10) + 선(10) + 어두운 칸(검정 72% · 모서리 8 · 높이 40). 폭 = 사진 폭의 40%(120~180dp).
 *     브랜드 굵게 + 상품 이름. bubbleSide auto 면 x<0.5 → 오른쪽, 아니면 왼쪽. 칸이 사진 밖으로 나가면 사진 안으로 민다.
 *   - 편집기: 끌기를 시작하면 지금 보이는 쪽으로 left/right 를 고정한다(끄는 동안 좌우가 튀지 않게 — iOS 같음).
 */

/** 틀 안에서 사진이 실제로 그려진 사각형(px). */
internal data class ImageRect(val left: Float, val top: Float, val width: Float, val height: Float)

internal fun imageRect(boxW: Float, boxH: Float, imageAspect: Float?, contentScale: ContentScale): ImageRect {
    if (imageAspect == null || imageAspect <= 0f || boxW <= 0f || boxH <= 0f) return ImageRect(0f, 0f, boxW, boxH)
    val boxAspect = boxW / boxH
    val fitWidth = when (contentScale) {
        ContentScale.Crop -> imageAspect < boxAspect   // 크롭: 좁은 쪽을 틀에 맞춘다
        else -> imageAspect >= boxAspect               // 핏: 넓은 쪽을 틀에 맞춘다
    }
    val w = if (fitWidth) boxW else boxH * imageAspect
    val h = if (fitWidth) boxW / imageAspect else boxH
    return ImageRect((boxW - w) / 2f, (boxH - h) / 2f, w, h)
}

/** 화면 좌표(px) → 사진 비율(0~1). 사진 밖이면 null(편집기에서 누른 자리 → 새 태그). */
internal fun toImageRatio(rect: ImageRect, px: Float, py: Float, boxW: Float, boxH: Float): Pair<Float, Float>? {
    if (px !in 0f..boxW || py !in 0f..boxH || rect.width <= 0f || rect.height <= 0f) return null
    val x = (px - rect.left) / rect.width
    val y = (py - rect.top) / rect.height
    if (x !in 0f..1f || y !in 0f..1f) return null
    return x to y
}

/** 점·선·말풍선 자리(px). 말풍선은 **사진이 실제로 보이는 사각형** 안에 둔다(레터박스 띠·틀 밖 금지). */
internal data class StyleTagPlacement(
    val dotX: Float, val dotY: Float, val right: Boolean, val stemX: Float,
    val bubbleX: Float, val bubbleY: Float, val bubbleW: Float, val bubbleH: Float,
    /** 점 지름(px) — 버튼·이름표와 겹치는지 볼 때 쓴다. */
    val dot: Float = 0f,
    /** 겹침을 풀기 전 말풍선 위 끝 — 이것과 다르면 옮겨진 것. */
    val naturalBubbleY: Float = bubbleY,
) {
    /** 겹침 때문에 위아래로 옮겨졌는가 — 그러면 점과 말풍선을 가는 선(흰 60%)으로 잇는다. */
    val shifted: Boolean get() = kotlin.math.abs(bubbleY - naturalBubbleY) > 0.5f
    /** 선: 점 가장자리 → 말풍선 가까운 옆 가장자리(말풍선 세로 가운데). iOS stemFrom/stemTo 와 같다. */
    val stemFromX: Float get() = if (right) dotX + dot / 2f else dotX - dot / 2f
    val stemToX: Float get() = if (right) bubbleX else bubbleX + bubbleW
    val stemToY: Float get() = bubbleY + bubbleH / 2f
    /** 말풍선이 점 쪽으로 밀려 점을 덮으면 선은 그리지 않는다. */
    val drawsStem: Boolean get() = if (right) stemToX > stemFromX else stemToX < stemFromX
    val dotRect: ImageRect get() = ImageRect(dotX - dot / 2f, dotY - dot / 2f, dot, dot)
    val bubbleRect: ImageRect get() = ImageRect(bubbleX, bubbleY, bubbleW, bubbleH)
}

internal fun overlapArea(a: ImageRect, b: ImageRect): Float {
    val w = minOf(a.left + a.width, b.left + b.width) - maxOf(a.left, b.left)
    val h = minOf(a.top + a.height, b.top + b.height) - maxOf(a.top, b.top)
    return if (w > 0f && h > 0f) w * h else 0f
}

/** 두 사각형이 넓이를 두고 겹치는가(맞닿기만 하면 아니다). */
internal fun ImageRect.intersects(o: ImageRect, eps: Float = 0.5f): Boolean =
    left < o.left + o.width - eps && o.left < left + width - eps &&
        top < o.top + o.height - eps && o.top < top + height - eps

/** 틀(box)과 사진(rect)이 겹치는 곳 — 말풍선이 놓일 수 있는 영역. */
internal fun visiblePhotoRect(boxW: Float, boxH: Float, rect: ImageRect): ImageRect {
    val l = maxOf(rect.left, 0f)
    val t = maxOf(rect.top, 0f)
    val r = minOf(rect.left + rect.width, boxW)
    val b = minOf(rect.top + rect.height, boxH)
    return ImageRect(l, t, (r - l).coerceAtLeast(0f), (b - t).coerceAtLeast(0f))
}

/**
 * ★ 12-06 태그 자리 계산(화면 그리기와 단위 시험이 같은 함수를 쓴다).
 *   예전엔 말풍선을 틀 전체 안으로만 밀어, 4:3 사진이 레터박스로 들어가면 말풍선이 위·아래 검은 띠에 걸렸다.
 *   이제 사진이 보이는 사각형 안으로 민다. 폭은 사진 폭의 52%(minW~maxW), 고른 쪽 자리가 모자라면 넓은 쪽,
 *   그래도 모자라면 shrinkMinW 까지 줄인다. 보이는 사진이 말풍선보다 작으면 그 폭에 맞춘다.
 */
internal fun styleTagPlacement(
    boxW: Float, boxH: Float, rect: ImageRect, x: Float, y: Float, bubbleOnRight: Boolean,
    dot: Float, stem: Float, bubbleH: Float, minW: Float, maxW: Float, shrinkMinW: Float,
): StyleTagPlacement {
    val vis = visiblePhotoRect(boxW, boxH, rect)
    val px = rect.left + x * rect.width
    val py = rect.top + y * rect.height
    val half = dot / 2f
    val bw0 = (rect.width * BUBBLE_THUMB_WIDTH_RATIO).coerceIn(minW, maxW)
    val roomRight = vis.left + vis.width - (px + half + stem)
    val roomLeft = px - half - stem - vis.left
    val right = when {
        bubbleOnRight && roomRight >= bw0 -> true
        !bubbleOnRight && roomLeft >= bw0 -> false
        else -> roomRight >= roomLeft
    }
    val bw = minOf(bw0, maxOf(if (right) roomRight else roomLeft, shrinkMinW), vis.width).coerceAtLeast(0f)
    val bh = minOf(bubbleH, vis.height).coerceAtLeast(0f)
    val stemX = if (right) px + half else px - half - stem
    val rawX = if (right) px + half + stem else px - half - stem - bw
    val bx = rawX.coerceIn(vis.left, (vis.left + vis.width - bw).coerceAtLeast(vis.left))
    val by = (py - bh / 2f).coerceIn(vis.top, (vis.top + vis.height - bh).coerceAtLeast(vis.top))
    return StyleTagPlacement(px, py, right, stemX, bx, by, bw, bh, dot)
}

/**
 * ★ 12-06 말풍선끼리 겹치면 뒤에 붙인 것(목록 뒤쪽)을 위아래로 옮긴다 — iOS StyleTagGeometry.resolve 와 같은 규칙.
 *   - 먼저 놓인 말풍선은 움직이지 않는다. 점도 그대로.
 *   - 후보: 원래 자리 · 가로로 겹치는 앞 말풍선마다 그 바로 아래(+gap) · 바로 위(-gap).
 *   - 원래 자리에서 [cap](말풍선 높이 56) 넘게는 안 간다. 옮길 수 있는 위아래 끝도 후보.
 *   - 빈자리 중 아래쪽 가장 가까운 곳 → 없으면 위쪽 가장 가까운 곳.
 *   - 빈자리가 없으면 그 안에서 겹치는 넓이가 가장 작은 곳(조금 겹쳐도 점에서 멀리 떨어지지 않게).
 *   - 보이는 사진 사각형 안에서만. null(안 그리는 태그)은 건너뛴다.
 */
internal fun resolveBubbleCollisions(
    placements: List<StyleTagPlacement?>, vis: ImageRect, gap: Float, cap: Float,
): List<StyleTagPlacement?> {
    val done = ArrayList<StyleTagPlacement?>(placements.size)
    for (p in placements) {
        if (p == null) { done += null; continue }
        val before = done.filterNotNull()
        fun at(y: Float) = p.bubbleRect.copy(top = y)
        fun clear(y: Float) = before.none { it.bubbleRect.intersects(at(y)) }
        val y0 = p.bubbleY
        if (clear(y0)) { done += p; continue }
        val minY = maxOf(vis.top, y0 - cap)
        val maxY = minOf(vis.top + vis.height - p.bubbleH, y0 + cap)
        if (maxY < minY) { done += p; continue }
        val eps = 0.01f
        fun overlap(y: Float) = before.sumOf { overlapArea(it.bubbleRect, at(y)).toDouble() }
        // 후보: 원래 자리·옮길 수 있는 위아래 끝 + 가로로 겹치는 앞 말풍선마다 바로 아래·바로 위
        val cands = (listOf(y0, minY, maxY) + before.filter { it.bubbleX < p.bubbleX + p.bubbleW && it.bubbleX + it.bubbleW > p.bubbleX }
            .flatMap { listOf(it.bubbleY + it.bubbleH + gap, it.bubbleY - gap - p.bubbleH) })
            .filter { it >= minY - eps && it <= maxY + eps }.map { it.coerceIn(minY, maxY) }
        val scored = cands.map { it to overlap(it) }
        val free = scored.filter { it.second == 0.0 }.map { it.first }
        val y = free.filter { it >= y0 }.minOrNull()
            ?: free.filter { it < y0 }.maxOrNull()
            // 한 칸 안에 빈자리가 없으면 가장 덜 겹치는 곳(넓이 차이 0.5 안이면 같다고 보고 아래 먼저 · 가까운 쪽)
            ?: scored.reduce { best, c ->
                when {
                    kotlin.math.abs(c.second - best.second) > 0.5 -> if (c.second < best.second) c else best
                    (c.first >= y0) != (best.first >= y0) -> if (c.first >= y0) c else best
                    else -> if (kotlin.math.abs(c.first - y0) < kotlin.math.abs(best.first - y0)) c else best
                }
            }.first
        done += if (y == y0) p else p.copy(bubbleY = y)
    }
    return done
}

/** 사진 한 장의 태그 전체 자리 — 화면에서 벗어난 태그는 null. 오버레이·상세 버튼 흐리기·시험이 함께 쓴다. */
internal fun styleTagLayout(boxW: Float, boxH: Float, rect: ImageRect, tags: List<StyleTag>, density: Float): List<StyleTagPlacement?> {
    val raw = tags.map { t ->
        val px = rect.left + t.x * rect.width
        val py = rect.top + t.y * rect.height
        if (px in 0f..boxW && py in 0f..boxH) styleTagPlacement(boxW, boxH, rect, t.x, t.y, t.bubbleOnRight, density) else null
    }
    return resolveBubbleCollisions(raw, visiblePhotoRect(boxW, boxH, rect), gap = BubbleGap.value * density, cap = BubbleThumbHeight.value * density)
}

/** ★ 12-06 이름표·태그 버튼 같은 사진 위 표시가 점·말풍선과 겹치는가 — 겹치면 흐리게(35%) 한다. */
internal fun tagsHitControl(control: ImageRect, placements: List<StyleTagPlacement?>): Boolean =
    placements.any { p -> p != null && (p.dotRect.intersects(control) || p.bubbleRect.intersects(control)) }

/** 왼쪽 아래 태그 버튼([StyleTagIndicator])의 보이는 동그라미 자리(px) — 바깥 여백 10 · 지름 28. */
internal fun tagIndicatorRect(boxH: Float, density: Float): ImageRect =
    ImageRect(10f * density, boxH - 38f * density, 28f * density, 28f * density)

/** 사진 한 장 기준 — 이 표시 자리가 보이는 태그와 겹치는가. */
internal fun tagsHitControl(
    control: ImageRect, boxW: Float, boxH: Float, imageAspect: Float?, tags: List<StyleTag>, density: Float,
    contentScale: ContentScale = ContentScale.Crop,
): Boolean = tags.isNotEmpty() && tagsHitControl(control, styleTagLayout(boxW, boxH, imageRect(boxW, boxH, imageAspect, contentScale), tags, density))

/** 겹칠 때 표시 투명도·바뀌는 시간. */
internal const val CONTROL_DIM_ALPHA = 0.35f
internal const val CONTROL_DIM_MS = 150

/** 화면에서 쓰는 실제 크기(dp → px)로 [styleTagPlacement] 를 부른다. */
internal fun styleTagPlacement(
    boxW: Float, boxH: Float, rect: ImageRect, x: Float, y: Float, bubbleOnRight: Boolean, density: Float,
): StyleTagPlacement = styleTagPlacement(
    boxW, boxH, rect, x, y, bubbleOnRight,
    dot = DotSize.value * density, stem = StemLength.value * density,
    bubbleH = BubbleThumbHeight.value * density, minW = BubbleThumbMinWidth.value * density,
    maxW = BubbleThumbMaxWidth.value * density, shrinkMinW = BubbleMinWidth.value * density,
)

private val DotSize = 10.dp
private val StemLength = 10.dp
private val BubbleHeight = 40.dp
// ★ 12-05 상품 사진·로고 네모가 있으면(참고: 무신사 스냅 말풍선) — 높이 56, 폭 사진의 52%(170~240).
private val BubbleThumbHeight = 56.dp
private val BubbleThumbMinWidth = 170.dp
private val BubbleThumbMaxWidth = 240.dp
private const val BUBBLE_THUMB_WIDTH_RATIO = 0.52f
private val BubbleMinWidth = 120.dp
/** ★ 12-06 겹침을 풀 때 말풍선 사이 간격 — iOS bubbleGap 과 같이 0(한 칸 56 안에서 바로 붙여 놓을 수 있게). */
private val BubbleGap = 0.dp
private const val SHIFTED_STEM_ALPHA = 0.6f
private val BubbleMaxWidth = 180.dp
private const val BUBBLE_WIDTH_RATIO = 0.4f
private val BubbleBg = Color.Black.copy(alpha = 0.72f)
/** ★ 12-05 3차 숨을 때 크기(0.9배로 줄며 사라짐). */
private const val HIDDEN_SCALE = 0.9f
private val ThumbSize = 40.dp
/** 상품 사진이 없을 때 네모 바탕 — 어두운 말풍선 위에서도 빈칸처럼 안 보이게 진한 회색으로 꽉 채운다. */
private val ThumbEmptyBg = AppColors.TextSub
private val ControlBg = Color.Black.copy(alpha = 0.55f)

/**
 * 편집 전용 — 끌기·누르기. [index] 는 그 사진 안 태그 순서.
 *   ★ 12-06 참고 영상(sh_d): 누르는 순간 말풍선·선이 0.15초 만에 흐려지고 점만 손가락을 따라간다(사진 안으로 가둠).
 *   손을 떼면 [onRelease](자리가 넓은 쪽으로 다시 붙이기) 뒤 0.2초 동안 다시 나타난다. 움직이지 않고 떼면 [onTap].
 */
class StyleTagEditHooks(
    val onDrag: (index: Int, x: Float, y: Float) -> Unit,
    val onTap: (index: Int) -> Unit,
    val onRelease: (index: Int) -> Unit = {},
    /** 방금 붙인 태그 — 0.2초 흐림 → 또렷. */
    val freshIndex: Int? = null,
)

/** ★ 12-06 끌기 흐림 시간(영상 0.1초 간격 분석). */
private const val PRESS_FADE_OUT_MS = 150
private const val RELEASE_FADE_IN_MS = 200
private const val FRESH_FADE_IN_MS = 200

/**
 * 사진 위 칩 전체.
 * @param onTagClick 상세 — 말풍선을 누르면(앱 안 브라우저). null 이면 눌리지 않는다.
 * @param edit 편집기 — 점·말풍선을 바로 끌어 옮기고, 누르면 고치기 시트.
 */
@Composable
fun StyleTagOverlay(
    tags: List<StyleTag>,
    visible: Boolean,
    modifier: Modifier = Modifier,
    imageAspect: Float? = null,
    contentScale: ContentScale = ContentScale.Crop,
    onTagClick: ((StyleTag) -> Unit)? = null,
    edit: StyleTagEditHooks? = null,
    /** ★ 12-05 3차 나타나기·사라지기 시간(ms) — 사진에 닿을 때 150, 누르기 토글 200, 넘기는 중 숨김 100. 0 이면 바로. */
    animMillis: Int = 0,
) {
    // ★ 12-05 3차 보이기 정도 0~1 — 투명도와 크기(0.9 ↔ 1, 점 자리 기준)를 함께 바꾼다.
    val progress by androidx.compose.animation.core.animateFloatAsState(
        if (visible) 1f else 0f, androidx.compose.animation.core.tween(animMillis), label = "styleTags",
    )
    if (tags.isEmpty() || progress <= 0.01f) return
    val scale = HIDDEN_SCALE + (1f - HIDDEN_SCALE) * progress
    BoxWithConstraints(modifier.fillMaxSize()) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val rect = imageRect(boxW, boxH, imageAspect, contentScale)
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        val placements = remember(tags, boxW, boxH, rect, density) { styleTagLayout(boxW, boxH, rect, tags, density) }
        tags.forEachIndexed { index, tag ->
            key(index) {
                val latest by rememberUpdatedState(tag)
                val px = rect.left + tag.x * rect.width
                val py = rect.top + tag.y * rect.height
                val pl = placements.getOrNull(index)
                if (pl != null) {
                    var pressed by remember { mutableStateOf(false) }
                    val bubbleAlpha by androidx.compose.animation.core.animateFloatAsState(
                        if (pressed) 0f else 1f, androidx.compose.animation.core.tween(if (pressed) PRESS_FADE_OUT_MS else RELEASE_FADE_IN_MS), label = "tagBubble",
                    )
                    val fresh = edit?.freshIndex == index
                    val appear = remember { androidx.compose.animation.core.Animatable(if (fresh) 0f else 1f) }
                    LaunchedEffect(fresh) { if (fresh) appear.animateTo(1f, androidx.compose.animation.core.tween(FRESH_FADE_IN_MS)) else appear.snapTo(1f) }
                    val dragMod = if (edit != null) Modifier.pointerInput(index, rect) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            pressed = true
                            var x = latest.x
                            var y = latest.y
                            var moved = 0f
                            var dragging = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                val d = ch.positionChange()
                                moved += d.getDistance()
                                if (!dragging && moved > viewConfiguration.touchSlop) dragging = true
                                if (dragging && rect.width > 0f && rect.height > 0f) {
                                    x = (x + d.x / rect.width).coerceIn(0f, 1f)
                                    y = (y + d.y / rect.height).coerceIn(0f, 1f)
                                    edit.onDrag(index, x, y)
                                }
                                ch.consume()
                            }
                            pressed = false
                            if (dragging) edit.onRelease(index) else edit.onTap(index)
                        }
                    } else Modifier
                    val tapMod = when {
                        edit != null -> Modifier
                        onTagClick != null -> Modifier.clickable { onTagClick(latest) }
                        else -> Modifier
                    }
                    Layout(
                        content = {
                            Box(Modifier.size(DotSize).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White).then(dragMod))
                            // 선 — 점 → 말풍선 옆 가장자리. 겹침 때문에 옮겨진 말풍선은 흰 60% 가는 선으로 어느 점 것인지 잇는다.
                            androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = bubbleAlpha }) {
                                if (pl.drawsStem) drawLine(
                                    Color.White.copy(alpha = if (pl.shifted) SHIFTED_STEM_ALPHA else 0.9f),
                                    androidx.compose.ui.geometry.Offset(pl.stemFromX, pl.dotY),
                                    androidx.compose.ui.geometry.Offset(pl.stemToX, pl.stemToY),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            StyleTagBubble(tag, Modifier.graphicsLayer { alpha = bubbleAlpha }.then(dragMod).then(tapMod))
                        },
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = progress * appear.value
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin((px / boxW).coerceIn(0f, 1f), (py / boxH).coerceIn(0f, 1f))
                        },
                    ) { measurables, c ->
                        val dot = measurables[0].measure(Constraints())
                        val stem = measurables[1].measure(Constraints.fixed(c.maxWidth, c.maxHeight))
                        val bubble = measurables[2].measure(Constraints.fixed(pl.bubbleW.roundToInt(), pl.bubbleH.roundToInt()))
                        layout(c.maxWidth, c.maxHeight) {
                            dot.place((pl.dotX - dot.width / 2f).roundToInt(), (pl.dotY - dot.height / 2f).roundToInt())
                            stem.place(0, 0)
                            val bx = pl.bubbleX
                            val by = pl.bubbleY
                            bubble.place(bx.roundToInt(), by.roundToInt())
                        }
                    }
                }
            }
        }
    }
}

/**
 * 말풍선 — ★ 12-05 참고 화면(무신사 스냅)처럼: 왼쪽 40 흰 네모(상품 사진 → 브랜드 로고 → 없음),
 *   1줄 이름(name, 없으면 brand), 2줄 가격(굵게; 가격 없고 name·brand 둘 다면 brand 굵게), 오른쪽 끝 ›.
 *   iOS·웹 같은 규칙(PLAN_STYLE_TAB.md "상품 사진·가격").
 */
@Composable
fun StyleTagBubble(tag: StyleTag, modifier: Modifier = Modifier) {
    val thumb = tag.thumb
    val line1 = tag.name ?: tag.brand
    val line2Price = tag.price?.let { stringResource(R.string.style_price_format, formatStylePrice(it)) }
    val line2 = line2Price ?: tag.brand.takeIf { tag.name != null }
    androidx.compose.foundation.layout.Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(BubbleBg).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 네모 자리는 늘 있다(위·아래·왼쪽 안쪽 여백 모두 8)
        BubbleThumb(tag)
        Box(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            // 두 줄 자리는 늘 잡는다(값이 없으면 빈 줄)
            Text(line1.orEmpty(), color = Color.White, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal, fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                line2.orEmpty(), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * ★ 12-05 3차 말풍선 왼쪽 네모(40) — 사용자 지적 "왼쪽에 빈 공간":
 *   예전엔 상품 사진도 로고 부품(흰 바탕 + 안쪽 3 여백 + 비율 유지 Fit)으로 그려, 가로·세로가 다른 사진은 흰 띠가 생겨 비어 보였고,
 *   사진이 없을 때는 거의 투명한(흰 15%) 네모라 말풍선 왼쪽이 빈칸처럼 보였다.
 *   → 상품 사진은 흰 바탕 위 네모를 꽉 채워(Crop) 그리고, 로고만 비율 유지(Fit). 아무것도 없으면 진한 회색 바탕 + 태그 아이콘을 꽉 차게.
 */
@Composable
private fun BubbleThumb(tag: StyleTag) {
    val shape = RoundedCornerShape(6.dp)
    val product = tag.productImage
    val logo = tag.shownLogo
    when {
        product != null -> Box(Modifier.size(ThumbSize).clip(shape).background(Color.White)) {
            com.muyeon.app.ui.components.RemoteImage(styleThumb(product), Modifier.size(ThumbSize), contentScale = ContentScale.Crop)
        }
        logo != null -> StyleBrandLogo(logo, ThumbSize)
        else -> Box(Modifier.size(ThumbSize).clip(shape).background(ThumbEmptyBg), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.LocalOffer, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

/** 칩이 있는 사진 왼쪽 아래 작은 태그 표시 — 칩이 있다는 것만 알린다(누르기는 사진 전체가 받는다). */
@Composable
fun StyleTagIndicator(
    on: Boolean, modifier: Modifier = Modifier,
    /** ★ 12-06 태그 점·말풍선과 겹치면 35% 로 흐리게(누르기는 그대로). */
    dimmed: Boolean = false,
    /** 28 동그라미 바깥 여백. 사진 위는 10, 태그 단계 회색 띠(높이 36)는 가로 8·세로 4. */
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(10.dp),
    onClick: (() -> Unit)? = null,
) {
    val label = stringResource(if (on) R.string.style_tag_a11y_hide else R.string.style_tag_a11y_show)
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (dimmed) CONTROL_DIM_ALPHA else 1f, androidx.compose.animation.core.tween(CONTROL_DIM_MS), label = "tagIndicatorDim",
    )
    Box(
        modifier.graphicsLayer { this.alpha = alpha }.padding(padding).size(28.dp).clip(CircleShape).background(ControlBg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (on) Modifier.border(1.dp, Color.White, CircleShape) else Modifier)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}
