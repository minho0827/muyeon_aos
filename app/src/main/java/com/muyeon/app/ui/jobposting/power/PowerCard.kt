package com.muyeon.app.ui.jobposting.power

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppFonts
import com.muyeon.domain.model.recruit.PowerAnim
import com.muyeon.domain.model.recruit.PowerColor
import com.muyeon.domain.model.recruit.PowerOutline
import com.muyeon.domain.model.recruit.PowerStyle
import kotlin.math.PI
import kotlin.math.tan

/** 카드 글자 — 그림 칸 두 줄(1줄 "{분야} 강사 구해요!" · 2줄 급여 요약, C만 바뀜) · 흰 칸 제목 · 지역 · 시간. */
@Immutable
data class PowerCardText(val headline: String, val second: String, val title: String, val meta: String)

/** 파워 카드 바깥 크기 — 카드 170 + 테두리 빛 자리 6씩. 목록 줄 · 미리보기 · 안내 모두 같은 크기. */
val PowerCardOuterWidth = 182.dp
private val CARD_W = 170.dp
private val RING = 6.dp
private val IMAGE_H = 92.dp

/**
 * ★ 2026-12-18 파워 공고 카드 하나 — 채용 목록 줄 · 공고 쓰기 미리보기 · 안내 · 내 공고 스타일 시트가 같이 쓴다.
 *   움직임은 기획 시뮬레이션과 같은 속도(PowerMotion). 기기 '애니메이션 끔'(애니메이터 배율 0)이거나 [still] 이면 멈춘 그림.
 *   움직이는 값은 그리기 단계에서만 읽어 카드를 다시 짜지 않는다.
 */
@Composable
fun PowerCard(style: PowerStyle, text: PowerCardText, modifier: Modifier = Modifier, still: Boolean = false, onClick: (() -> Unit)? = null) {
    val moving = !still && !rememberReduceMotion()
    val clock = rememberPowerClock(style.anim, moving)
    val c = PowerPalette.of(style.color)
    val innerShape = RoundedCornerShape(12.dp)
    Box(
        modifier.width(PowerCardOuterWidth).padding(RING).testTag("power.card")
            .semantics(mergeDescendants = true) {
                contentDescription = text.title
                if (onClick != null) role = Role.Button
            }
            // 자르지 않는다(B 테두리 빛이 카드 밖 6dp 에 그려진다).
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        if (style.anim == PowerAnim.B) RingGlow(c, clock.b, Modifier.matchParentSize())
        Column(
            Modifier.width(CARD_W).clip(innerShape).background(Color.White)
                .border(if (style.anim == PowerAnim.B) 2.dp else 1.5.dp, if (style.anim == PowerAnim.B) Color.White else c.c1, innerShape),
        ) {
            ImageArea(style, text, c, clock)
            Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp)) {
                AdChip(c, if (style.anim == PowerAnim.A) clock.a else null)
                Text(
                    text.title, style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 15.sp),
                    color = Color(0xFF101116), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
                )
                Text(
                    text.meta, style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.Medium, fontSize = 9.sp, lineHeight = 13.sp),
                    color = Color(0xFF8E8E8E), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** 카드 색 6 → 화면 색. */
@Immutable
data class PowerPalette(val c0: Color, val c1: Color, val c2: Color, val c3: Color) {
    companion object {
        fun of(color: PowerColor) = PowerPalette(Color(color.c0), Color(color.c1), Color(color.c2), Color(color.c3))
    }
}

/** 주기별 진행 값(0..1). 움직임이 멈추면 [still] 값. */
private class PowerClock(val a: State<Float>, val b: State<Float>, val zoom: State<Float>, val swap: State<Float>, val spark: State<Float>, val moving: Boolean)

@Composable
private fun rememberPowerClock(anim: PowerAnim, moving: Boolean): PowerClock {
    val zero = remember { mutableFloatStateOf(0f) }
    if (!moving) return remember(anim) { PowerClock(zero, zero, zero, zero, zero, false) }
    val t = rememberInfiniteTransition(label = "power")
    fun spec(ms: Int) = infiniteRepeatable<Float>(tween(ms, easing = LinearEasing), RepeatMode.Restart)
    // 고른 움직임의 시계만 돈다(나머지는 0 고정).
    val a = if (anim == PowerAnim.A) t.animateFloat(0f, 1f, spec(PowerMotion.A_MS), label = "a") else zero
    val b = if (anim == PowerAnim.B) t.animateFloat(0f, 1f, spec(PowerMotion.B_MS), label = "b") else zero
    val zoom = if (anim == PowerAnim.C) t.animateFloat(0f, 1f, spec(PowerMotion.C_ZOOM_MS), label = "zoom") else zero
    val swap = if (anim == PowerAnim.C) t.animateFloat(0f, 1f, spec(PowerMotion.C_SWAP_MS), label = "swap") else zero
    val spark = if (anim == PowerAnim.C) t.animateFloat(0f, 1f, spec(PowerMotion.C_SPARK_MS), label = "spark") else zero
    return PowerClock(a, b, zoom, swap, spark, true)
}

/** B — 카드 바깥 6dp 테두리에 도는 원뿔 빛(2.6초 한 바퀴) + 그림자. */
@Composable
private fun RingGlow(c: PowerPalette, p: State<Float>, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val brush = remember(c) {
        Brush.sweepGradient(
            0f to c.c0, 50f / 360 to c.c0, 100f / 360 to c.c1, 150f / 360 to Color.White,
            200f / 360 to c.c1, 250f / 360 to c.c0, 300f / 360 to c.c2, 1f to c.c0,
        )
    }
    Box(
        modifier.layoutOutset(RING).shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = .18f), spotColor = Color.Black.copy(alpha = .18f))
            .clip(shape)
            .drawBehind {
                val angle = PowerMotion.ringAngle(p.value)
                rotate(angle) { drawCircle(brush, radius = size.maxDimension, center = center) }
            }
            .testTag("power.ring"),
    )
}

/** 바깥으로 [d] 만큼 넓혀 그린다(부모 padding 자리까지 — 카드보다 6dp 큰 테두리). */
private fun Modifier.layoutOutset(d: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val px = d.roundToPx()
    val w = constraints.maxWidth + px * 2
    val h = constraints.maxHeight + px * 2
    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w.coerceAtLeast(0), h.coerceAtLeast(0)))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-px, -px) }
}

/** 그림 칸 92dp — 색 바탕 · (A 빛 띠 · B 흰 원 · C 반짝이) · 아이콘 원 · 글자. */
@Composable
private fun ImageArea(style: PowerStyle, text: PowerCardText, c: PowerPalette, clock: PowerClock) {
    val bg = remember(c) { Brush.linearGradient(listOf(c.c1, c.c2)) }
    Box(
        Modifier.fillMaxWidth().height(IMAGE_H).clip(RoundedCornerShape(0.dp))
            .then(if (style.anim == PowerAnim.A) Modifier.shine(clock.a) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                if (style.anim == PowerAnim.C) {
                    val z = if (clock.moving) PowerMotion.zoom(clock.zoom.value) else 0f
                    scaleX = 1 + .14f * z; scaleY = 1 + .14f * z
                    translationX = -0.03f * z * size.width; translationY = -0.02f * z * size.height
                }
            }.background(bg),
        )
        if (style.anim == PowerAnim.C) Sparkles(clock)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            IconBubble(style, c, clock)
            if (style.anim == PowerAnim.C) SwapLines(style, text, c, clock)
            else Text(text.headline, style = HEAD, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp))
            Text(
                stringResource(R.string.power_card_sub),
                style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.SemiBold, fontSize = 9.sp, lineHeight = 9.sp),
                color = Color.White.copy(alpha = .92f), maxLines = 1, modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

private val HEAD = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)

/** A — 흰 빛 띠(기울기 -18도)가 왼쪽 → 오른쪽. */
private fun Modifier.shine(p: State<Float>): Modifier = drawWithContent {
    drawContent()
    val s = PowerMotion.shine(p.value)
    if (s <= 0f || s >= 1f) return@drawWithContent
    val bandW = size.width * .45f
    val left = PowerMotion.shineLeft(p.value) * size.width
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(left, size.height / 2)
    canvas.skew(tan(-18 * PI / 180).toFloat(), 0f)
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .65f), Color.Transparent), startX = 0f, endX = bandW),
        topLeft = Offset(0f, -size.height * .7f), size = Size(bandW, size.height * 1.4f),
    )
    canvas.restore()
}

/** 흰 원 안 아이콘(B 는 흔들림 + 흰 원 퍼짐). */
@Composable
private fun IconBubble(style: PowerStyle, c: PowerPalette, clock: PowerClock) {
    val b = style.anim == PowerAnim.B
    Box(
        Modifier.padding(bottom = 5.dp).size(26.dp)
            .drawBehind {
                if (!b || !clock.moving) return@drawBehind
                val w = PowerMotion.wave(clock.b.value) ?: return@drawBehind
                drawCircle(Color.White.copy(alpha = w.second), radius = size.minDimension / 2 * w.first, style = Stroke(2.dp.toPx()))
            }
            .graphicsLayer { if (b && clock.moving) rotationZ = PowerMotion.wobble(clock.b.value) }
            .background(Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(PowerIcons.of(style.icon), null, tint = c.c1, modifier = Modifier.size(16.dp).testTag("power.icon.${style.icon.key}"))
    }
}

/** C — 두 줄이 5초마다 위아래로 바뀐다(글자 색 · 글자 테두리 색은 원장이 고름). */
@Composable
private fun SwapLines(style: PowerStyle, text: PowerCardText, c: PowerPalette, clock: PowerClock) {
    val fill = Color(style.text.argbOn(style.color))
    val outline = style.outline.argbOn(style.color)?.let { Color(it) }
    Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(0.dp))) {
        Column(
            Modifier.fillMaxWidth().graphicsLayer {
                val y = if (clock.moving) PowerMotion.swap(clock.swap.value) else 0f
                translationY = -20.dp.toPx() * y
            },
        ) {
            OutlinedLine(text.headline, fill, outline)
            OutlinedLine(text.second, fill, outline)
        }
    }
}

/** 테두리 글자 — 굵은 선(4) 위에 채움 글자를 겹친다(웹 paint-order stroke fill 과 같은 모양). */
@Composable
private fun OutlinedLine(s: String, fill: Color, outline: Color?) {
    Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
        if (outline != null) {
            Text(
                s, style = HEAD.copy(drawStyle = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { 4.dp.toPx() }, join = androidx.compose.ui.graphics.StrokeJoin.Round)),
                color = outline, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        Text(s, style = HEAD, color = fill, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

/** C — 반짝이 3개(2.4초 깜빡임). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Sparkles(clock: PowerClock) {
    @Composable
    fun spark(i: Int, align: Alignment, x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp) = Box(
        Modifier.align(align).padding(start = if (x > 0.dp) x else 0.dp, end = if (x < 0.dp) -x else 0.dp, top = if (y > 0.dp) y else 0.dp, bottom = if (y < 0.dp) -y else 0.dp)
            .size(6.dp)
            .graphicsLayer {
                val v = if (clock.moving) PowerMotion.sparkle(clock.spark.value, i) else 1f
                alpha = v; rotationZ = 45f; scaleX = .3f + .7f * v; scaleY = .3f + .7f * v
            }
            .background(Color.White, RoundedCornerShape(1.dp)),
    )
    spark(0, Alignment.TopStart, 16.dp, 14.dp)
    spark(1, Alignment.TopEnd, (-20).dp, 22.dp)
    spark(2, Alignment.BottomStart, 30.dp, (-12).dp)
}

/** [광고] 칩 — 카드 연한 색 바탕 · 진한 색 글자(A 는 60~76% 톡). */
@Composable
private fun AdChip(c: PowerPalette, a: State<Float>?) {
    Text(
        stringResource(R.string.power_ad),
        style = TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, lineHeight = 8.5.sp),
        color = c.c0, maxLines = 1,
        modifier = Modifier.testTag("power.ad")
            .graphicsLayer {
                val s = a?.let { PowerMotion.adScale(it.value) } ?: 1f
                scaleX = s; scaleY = s
            }
            .background(c.c3, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 3.dp),
    )
}

/** 기기 '애니메이션 끔'(설정 · 개발자 옵션 애니메이터 배율 0)이면 true. */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) == 0f
    }
}
