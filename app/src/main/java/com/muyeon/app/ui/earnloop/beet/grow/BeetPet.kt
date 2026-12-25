package com.muyeon.app.ui.earnloop.beet.grow

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 움직이는 비트의 시계와 지금 하는 몸짓. 그리기 단계에서만 읽는다(다시 그리기만 일어난다). */
@Stable
class BeetPetState {
    internal var clock by mutableFloatStateOf(0f)
    internal var still by mutableStateOf(false)
    private var play by mutableStateOf<Playing?>(null)
    internal var bubbles by mutableStateOf<Bubbles?>(null)
    private data class Playing(val kind: BeetPlay, val at: Float)
    internal data class Bubbles(val at: Float, val count: Int, val seed: Int, val rise: Boolean)

    /** 하고 있던 몸짓이 끝나기 전에 또 누르면 무시한다. */
    fun play(stage: Int, kind: BeetPlay) {
        if (still || pose(stage).second) return
        play = Playing(kind, clock)
        pop(BeetMotion.bubbles(stage, kind), rise = true)
    }

    internal fun pop(count: Int, rise: Boolean) { if (count > 0 && !still) bubbles = Bubbles(clock, count, (clock * 1000).toInt(), rise) }

    internal fun pose(stage: Int): Pair<BeetPose, Boolean> {
        if (still) return BeetPose() to false
        val idle = BeetMotion.idle(stage, clock)
        val p = play ?: return idle to false
        val u = (clock - p.at) / BeetMotion.seconds(stage, p.kind)
        return if (u >= 1f) idle to false else BeetMotion.act(stage, p.kind, u, idle) to true
    }

    internal suspend fun run() {
        val start = withFrameNanos { it } - (clock * 1e9f).toLong()
        while (true) withFrameNanos { clock = (it - start) / 1e9f }
    }
}

@Composable
fun rememberBeetPetState(): BeetPetState {
    val s = remember { BeetPetState() }
    val still = rememberReduceMotion()
    s.still = still
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(s, still, lifecycle) { if (!still) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { s.run() } }
    return s
}

/** 비트 하나. [pose] 를 주면 평소 움직임 대신 그 자세로 그린다(진화 장면). */
@Composable
fun BeetPet(form: com.muyeon.domain.model.points.BeetForm, state: BeetPetState, modifier: Modifier = Modifier, pose: (() -> BeetPose)? = null) {
    val art = remember(form) { BeetGrowRules.art(form) }
    val body = rememberBeetBitmap(art.body)
    val eyes = rememberBeetBitmap(art.eyes)
    val dropA = rememberBeetBitmap(art.dropA)
    val dropB = rememberBeetBitmap(art.dropB)
    Canvas(modifier.aspectRatio(W / H)) {
        val b = body ?: return@Canvas
        if (art.eyes != null && eyes == null) return@Canvas
        beet(art, b, eyes, dropA, dropB, pose?.invoke() ?: state.pose(art.stage).first, state.clock)
        state.bubbles?.let { bubbles(it, state.clock) }
    }
}

private fun DrawScope.beet(art: BeetArt, body: ImageBitmap, eyes: ImageBitmap?, dropA: ImageBitmap?, dropB: ImageBitmap?, p: BeetPose, clock: Float) {
    val k = size.width / W
    val stage = art.stage
    shadow(stage, p, k)
    val pivot = PIVOT[stage].let { Offset(it.first * size.width, it.second * size.height) }
    withTransform({
        translate(0f, p.y * k)
        rotate(p.rot, pivot)
        scale(p.sx * p.scale, p.sy * p.scale, pivot)
    }) {
        if (stage == BeetMotion.LAST) halo(p, k)
        // 몸 위에만 빛이 얹히도록 한 겹 안에서 그린다(SrcAtop).
        drawIntoCanvas { c ->
            val area = Rect(Offset.Zero, size)
            c.saveLayer(area, Paint())
            image(body)
            if (stage == 1) drawOval(
                Brush.radialGradient(listOf(Color(0xFFFFF0CC), Color(0x66F9B7D2), Color.Transparent), Offset(.46f * size.width, .52f * size.height), .28f * size.width),
                alpha = p.glow * .45f, blendMode = BlendMode.SrcAtop,
            )
            else flow(clock, (if (stage == 2) .05f else .13f) + p.shine * .3f)
            if (p.white > 0f) drawRect(Color.White, alpha = p.white, blendMode = BlendMode.SrcAtop)
            c.restore()
        }
        art.cheeks.takeIf { p.cheek > 0f }?.forEach { (x, y) -> glow(Offset(x * k, y * k), 28f * k, Color(0xFFFF7A93), p.cheek * .55f) }
        if (eyes != null && p.eyeOn) withTransform({ translate(p.eyeX * k, 0f); scale(p.eyeSx, p.eye, Offset(size.width / 2, art.eyeY * k)) }) { image(eyes) }
        if (stage >= 4 && p.shine > 0f) glow(if (stage == 4) Offset(.5f * size.width, .84f * size.height) else Offset(.48f * size.width, .75f * size.height), 50f * k, Color.White, p.shine)
    }
    val out = 1 + p.shine * .1f
    listOf(dropA to p.dropA, dropB to p.dropB).forEach { (img, y) ->
        if (img != null) withTransform({ translate(0f, (p.y * .3f + y) * k); scale(out, out, center) }) { image(img) }
    }
}

private fun DrawScope.image(b: ImageBitmap) = drawImage(b, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))

private fun DrawScope.glow(at: Offset, r: Float, color: Color, alpha: Float) =
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = .5f), Color.Transparent), at, r), r, at, alpha = alpha.coerceIn(0f, 1f))

/** 몸 안을 천천히 지나가는 오로라 빛. */
private fun DrawScope.flow(t: Float, alpha: Float) {
    val span = size.width * 2
    val x = -(t * FLOW_SPEED * size.width) % span
    val brush = Brush.linearGradient(AURORA, Offset(x, 0f), Offset(x + span, span * .18f), androidx.compose.ui.graphics.TileMode.Repeated)
    drawRect(brush, alpha = alpha, blendMode = BlendMode.SrcAtop)
}

private fun DrawScope.shadow(stage: Int, p: BeetPose, k: Float) {
    val (x, y, w) = SHADOW[stage]
    val lift = (-p.y / 60).coerceIn(0f, 1f)
    val r = w * size.width / 2 * (1 - lift * .35f)
    val at = Offset(x * size.width, y * size.height)
    withTransform({ scale(1f, 10.5f * k / r, at) }) {
        drawCircle(Brush.radialGradient(listOf(Color(0x888A6F8C), Color.Transparent), at, r), r, at, alpha = .5f - lift * .28f)
    }
}

/** 머리 위 진주 고리 — 코드로 그려서 천천히 돈다. */
private fun DrawScope.halo(p: BeetPose, k: Float) {
    if (p.haloIn <= 0f) return
    val c = Offset(189.7f * k, (33.8f - (1 - p.haloIn) * 60) * k)
    val rx = 46f * k; val ry = 15f * k
    drawOval(Color(0xFFE3D6E8), Offset(c.x - rx, c.y - ry), Size(rx * 2, ry * 2), alpha = p.haloIn, style = Stroke(1.2f * k))
    repeat(PEARLS) { i ->
        val a = 2 * PI * (i.toFloat() / PEARLS + p.halo)
        val s = sin(a).toFloat()
        val at = Offset(c.x + rx * cos(a).toFloat(), c.y + ry * s)
        val r = (7 + 2.6f * s + (i % 2) * 1.5f + p.shine * 2) * .4f * k
        drawCircle(Brush.radialGradient(0f to Color.White, .55f to Color(0xFFF5EAF1), 1f to Color(0xFFC5B5CE), center = Offset(at.x - r * .3f, at.y - r * .35f), radius = r * 1.3f), r, at, alpha = p.haloIn)
    }
}

private fun DrawScope.bubbles(b: BeetPetState.Bubbles, clock: Float) {
    val rnd = Random(b.seed)
    val k = size.width / W
    repeat(b.count) { i ->
        val r = (5 + rnd.nextFloat() * 8) * k; val dur = .9f + rnd.nextFloat() * .5f
        val x = (14 + 72 * (i + .5f) / b.count) / 100 * size.width
        val y = (if (b.rise) .3f + rnd.nextFloat() * .35f else .64f + rnd.nextFloat() * .14f) * size.height
        val dx = (rnd.nextFloat() - .5f) * 70 * k; val dy = (70 + rnd.nextFloat() * 60) * k
        val u = (clock - b.at - i * .055f) / dur
        if (u in 0f..1f) {
            val e = 1 - (1 - u) * (1 - u)
            val at = Offset(x + dx * e, y - dy * e)
            val a = if (u < .25f) u / .25f else (1 - u) / .75f
            scale(.4f + .7f * e, at) {
                drawCircle(Brush.radialGradient(0f to Color.White, .45f to Color(0xFFDDEBFA), 1f to Color(0xFFEBC9E6), center = Offset(at.x - r * .35f, at.y - r * .4f), radius = r * 1.5f), r, at, alpha = a)
            }
        }
    }
}

/** 그림 하나 — 한 번 읽은 것은 기억한다. [sample] 2 = 가로세로 절반(도감 · 고르는 칸). */
@Composable
internal fun rememberBeetBitmap(@DrawableRes res: Int?, sample: Int = 1): ImageBitmap? {
    if (res == null) return null
    val context = LocalContext.current.applicationContext
    val bitmap by produceState(BeetBitmaps.cached(res, sample), res, sample) { value = BeetBitmaps.cached(res, sample) ?: withContext(Dispatchers.IO) { BeetBitmaps.load(context, res, sample) } }
    return bitmap
}

private object BeetBitmaps {
    private val cache = object : LruCache<Long, ImageBitmap>(32 * 1024) { override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024 }
    private fun key(res: Int, sample: Int) = res.toLong() * 8 + sample
    fun cached(res: Int, sample: Int): ImageBitmap? = cache.get(key(res, sample))
    fun load(context: Context, res: Int, sample: Int): ImageBitmap =
        BitmapFactory.decodeResource(context.resources, res, BitmapFactory.Options().apply { inSampleSize = sample; inScaled = false }).asImageBitmap().also { cache.put(key(res, sample), it) }
}

private const val W = 380f
private const val H = 420f
private const val PEARLS = 10
private const val FLOW_SPEED = .11f
private val AURORA = listOf(Color(0xFFFFD9A8), Color(0xFFFF9ECB), Color(0xFFA9C8FF), Color(0xFFB8F0E2), Color(0xFFFFD9A8))
/** 단계마다 늘고 도는 중심(폭 · 높이 비율). */
private val PIVOT = listOf(.5f to .5f, .46f to .88f, .5f to .74f, .44f to .86f, .5f to .5f, .5f to .5f)
/** 그림자 가운데 x · y, 폭. */
private val SHADOW = listOf(Triple(0f, 0f, 0f), Triple(.46f, .885f, .52f), Triple(.5f, .745f, .38f), Triple(.44f, .845f, .52f), Triple(.46f, .985f, .34f), Triple(.5f, .905f, .28f))
