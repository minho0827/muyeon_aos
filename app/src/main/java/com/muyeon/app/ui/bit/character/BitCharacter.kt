package com.muyeon.app.ui.bit.character

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import kotlinx.coroutines.delay

/**
 * ★ 2026-12-25 비트(물방울) — 앱에서 비트 그림은 이 컴포저블 하나로만 그린다. 꾸밈이라 접근성 이름은 없다.
 *   그림자 → 몸 → 볼·모자 → 두 눈 → 떠 있는 것을 겹치고, 표정마다의 차이는 [BitMoods.look] 표에만 있다.
 *   36dp 이하면 숨·깜빡임만(소품 없음). 화면 밖 · 앱이 뒤로 감 · 동작 줄이기면 멈춘다.
 *   12월 18~25일에는 표정과 상관없이 산타 모자를 덧그린다.
 *
 * @param animated false = 가만히(지난 말풍선 옆 작은 얼굴처럼 여럿일 때).
 * @param playful 누르면 폴짝 + 잠깐 love 표정(크게 보이는 곳만).
 * @param act 되풀이하는 몸짓(기다리는 동안).
 * @param calm 이름표 위처럼 가만히 앉아 있는 자리 — 흔들림 · 눈길 · 표정마다의 폴짝이 없다.
 * @param cue 폴짝 · 깜빡임을 바깥에서 시킬 때.
 */
@Composable
fun BitCharacter(
    mood: BitMood, size: Dp, modifier: Modifier = Modifier, animated: Boolean = true, playful: Boolean = false,
    act: BitAct = BitAct.NONE, calm: Boolean = false, cue: BitCue? = null,
) {
    val hat = remember(mood) { BitMoods.wearsHat(System.currentTimeMillis()) }
    var loved by remember { mutableStateOf(0) }
    if (loved > 0) LaunchedEffect(loved) { delay(LOVE_MS); loved = 0 }
    val tap = if (playful) Modifier.pointerInput(Unit) { detectTapGestures { if (loved == 0) loved = 1 } } else Modifier
    BitCharacterArt(if (loved > 0) BitMood.LOVE else mood, size, modifier.then(tap), animated, hopOnEnter = loved > 0, hat = hat, act = act, calm = calm, cue = cue)
}

/** 철(모자)을 직접 정한다 — 디버그 표정 화면도 쓴다. */
@Composable
internal fun BitCharacterArt(
    mood: BitMood, size: Dp, modifier: Modifier = Modifier, animated: Boolean = true, hopOnEnter: Boolean = false,
    hat: Boolean = false, act: BitAct = BitAct.NONE, calm: Boolean = false, cue: BitCue? = null,
) {
    val look = BitMoods.look.getValue(mood)
    val small = size <= SMALL
    val state = remember(small, calm, cue) { BitCharacterState(small, calm, cue) }
    val reduceMotion = rememberReduceMotion()
    var visible by remember { mutableStateOf(true) }
    // 바깥에서 움직이는 동안은 화면 밖에서 들어오는 중일 수 있어 보이는 것으로 친다.
    val still = !animated || reduceMotion || !visible && cue?.drive == null
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, mood, still, lifecycle) {
        if (still) state.rest(mood, look.tiltDeg)
        else lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { state.run(mood, look) }
    }
    LaunchedEffect(state, hopOnEnter) { if (hopOnEnter && !still && !small) state.jump(TAP_HOP, 1) }
    LaunchedEffect(state, act) { state.perform(act) }
    if (cue != null) LaunchedEffect(state, cue.pops) { if (cue.pops > 0 && !still) state.popOnce() }

    Box(modifier.size(size).onGloballyPositioned { visible = it.isAttached && !it.boundsInWindow().isEmpty }) {
        Shadow(state)
        Box(Modifier.fillMaxSize().graphicsLayer { transformOrigin = FloorOrigin; rotationZ = state.tiltDeg; translationY = state.hopY * this.size.height; scaleX = state.hopScaleX(); scaleY = state.hopScaleY() }) {
            Box(Modifier.fillMaxSize().graphicsLayer { transformOrigin = FloorOrigin; val a = state.actPose(); rotationZ = state.sway(look) + a.deg; translationY = a.y * this.size.height; scaleX = state.bodyScaleX(look) * a.sx; scaleY = state.bodyScaleY(look) * a.sy }) {
                Layer(Art(R.drawable.beat_body), size)
                // 모자는 얼굴 밖에 — 표정이 바뀌는 순간에도 사라지지 않는다.
                if (hat && look.on != BitMoods.hat) Layer(BitMoods.hat, size)
                key(mood) { Face(look, state, size) }
            }
            if (!small) key(mood) { look.props.forEach { PropLayer(it, state, size) } }
        }
    }
}

/** 볼 · 모자와 두 눈 — 눈마다 자기 가운데로 깜빡인다. */
@Composable
private fun Face(look: BitLook, state: BitCharacterState, size: Dp) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.faceAlpha; compositingStrategy = CompositingStrategy.ModulateAlpha }) {
        look.on?.let { Layer(it, size) }
        EyeLayer(look.left, left = true, look, state, size)
        EyeLayer(look.right, left = false, look, state, size)
    }
}

@Composable
private fun EyeLayer(eye: Eye, left: Boolean, look: BitLook, state: BitCharacterState, size: Dp) {
    Layer(Art(eye.id), size) { board ->
        transformOrigin = TransformOrigin(eye.x, eye.y)
        val f = state.eyeFrame(left, look)
        scaleX = f.scale
        scaleY = f.scale * state.blinkScale(left, look)
        translationX = (state.eyeX + f.x) * board
        translationY = (state.eyeY + f.y) * board
    }
}

@Composable
private fun PropLayer(prop: BitProp, state: BitCharacterState, size: Dp) {
    Layer(Art(prop.id, prop.wide), size) { board ->
        transformOrigin = TransformOrigin(prop.pivotX, prop.pivotY)
        val f = state.propFrame(prop)
        translationX = f.x * board
        translationY = f.y * board
        rotationZ = f.deg
        scaleX = f.scale; scaleY = f.scale
        alpha = f.alpha * state.faceAlpha
    }
}

/** 그림 한 장 — 큰 판이면 가운데를 맞추고 [WIDE]배로(밖으로 나가도 자르지 않는다). [transform] 은 그리기 단계에서만 불린다(인자 = 판 크기 px). */
@Composable
private fun Layer(art: Art, size: Dp, transform: (GraphicsLayerScope.(Float) -> Unit)? = null) {
    val shown = if (art.wide) size * WIDE else size
    val move = transform?.let { t -> Modifier.graphicsLayer { t(size.toPx()) } } ?: Modifier
    Image(rememberBitArt(art.id, with(LocalDensity.current) { shown.roundToPx() }), null, Modifier.requiredSize(shown).then(move))
}

/** 바닥 그림자 — 뜨면 좁고 옅게. 흔들리지 않는다. */
@Composable
private fun Shadow(state: BitCharacterState) {
    Canvas(Modifier.fillMaxSize().graphicsLayer { transformOrigin = ShadowOrigin; val l = state.lift; scaleX = 1f - .1f * l; scaleY = 1f - .1f * l; alpha = (1f - .45f * l) * state.shadowAlpha }) {
        val center = Offset(size.width / 2, size.height * SHADOW_Y)
        val radius = size.width * SHADOW_W / 2
        scale(1f, size.height * SHADOW_H / (radius * 2), center) {
            drawCircle(Brush.radialGradient(listOf(ShadowColor, ShadowColor.copy(alpha = 0f)), center, radius), radius, center, style = androidx.compose.ui.graphics.drawscope.Fill)
        }
    }
}

@Composable
internal fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        BitAnimatorRules.reduceMotion(runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f))
    }
}

private val SMALL = 36.dp
/** 큰 판 596 / 496. */
private const val WIDE = 1.2016f
private val FloorOrigin = TransformOrigin(.5f, BitMotionCurves.FLOOR)
private const val SHADOW_Y = .915f
private const val SHADOW_W = .52f
private const val SHADOW_H = .05f
private val ShadowOrigin = TransformOrigin(.5f, SHADOW_Y)
/** #6E5A78 14%. */
private val ShadowColor = Color(0x246E5A78)
private const val LOVE_MS = 1_200L
private const val TAP_HOP = .09f
