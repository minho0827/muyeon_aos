package com.muyeon.app.ui.earnloop.beet.grow

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import com.muyeon.app.ui.earnloop.beet.grow.draw.BeetPainter
import com.muyeon.app.ui.earnloop.beet.grow.draw.BeetSheet
import com.muyeon.app.ui.earnloop.beet.grow.draw.BeetSheets
import com.muyeon.app.ui.earnloop.beet.grow.draw.BubbleTint
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetFollow
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetIdle
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetPose
import com.muyeon.app.ui.earnloop.beet.grow.motion.TAU
import com.muyeon.app.ui.earnloop.beet.grow.motion.clamp01
import com.muyeon.app.ui.earnloop.beet.grow.motion.ease
import com.muyeon.app.ui.earnloop.beet.grow.motion.lerp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 움직이는 비트의 시계와 지금 하는 몸짓. 시계는 그리기 단계에서만 읽는다(다시 그리기만 일어난다). */
@Stable
internal class BeetPetState(internal val still: Boolean, private val random: Random = Random.Default) {
    private var nanos by mutableLongStateOf((random.nextDouble() * 8e9).toLong())
    /** 지금 때(초). */
    val now get() = nanos / 1e9
    private var act: Playing? = null
    private var bubbles = emptyList<Bubble>()
    private var taps = emptyList<Double>()

    private class Playing(val kind: BeetAct, val at: Double, val dir: Int)
    private class Bubble(val at: Double, val sec: Double, val x: Double, val y: Double, val r: Double, val rise: Double, val ph: Double)

    /** 지금 하는 몸짓(시험 · 낭독용). */
    val playing: BeetAct? get() = act?.takeIf { now - it.at <= it.kind.sec }?.kind

    /** 하던 몸짓이 끝나야 다음 것을 한다(톡 건드린 반응은 바로 바뀐다). */
    fun play(look: BeetLook, kind: BeetAct, dir: Int = 1): Boolean {
        val doing = playing
        if (still || (doing != null && doing != BeetAct.TAP)) return false
        act = Playing(kind, now, dir)
        pop(look, kind.bubbles, kind.speed)
        return true
    }

    /** 톡 건드리기 — [x] 는 비트 폭에서의 자리(0~1). 2초 안에 세 번이면 쓰다듬은 것으로 보고 true. */
    fun touch(look: BeetLook, x: Float): Boolean {
        taps = taps.filter { now - it < 2 } + now
        if (taps.size >= 3) { taps = emptyList(); return true }
        play(look, BeetAct.TAP, if (x < .5f) 1 else -1)
        return false
    }

    /** 쓰다듬기 — 하던 몸짓을 멈추고 손길 쪽으로 기댄다. */
    fun stroke(look: BeetLook, kind: BeetAct, dir: Int) { act = null; play(look, kind, dir) }

    fun pop(look: BeetLook, count: Int, speed: Double) {
        if (still || count == 0) return
        val a = look.anatomy
        bubbles = bubbles.filter { now < it.at + it.sec } + List(count) { i ->
            Bubble(
                now + i * .13 / speed, (1.7 + random.nextDouble() * .5) / speed, a.cx + ((i + .5) / count - .5) * 210 + (random.nextDouble() - .5) * 24,
                a.floor - 40 - random.nextDouble() * 110, if (speed < .5) 15.0 else SIZES[(i + 1) % 3], 90 + random.nextDouble() * 50, random.nextDouble(),
            )
        }
    }

    internal fun pose(stage: Int): BeetPose =
        if (still) BeetPose().let { BeetFollow.join(BeetIdle.pose(stage, .0).copy(close = .0), BeetIdle.pose(stage, .0)) } else BeetFollow.pose(now) { at(stage, it) }

    private fun at(stage: Int, t: Double): BeetPose {
        val idle = BeetIdle.pose(stage, t)
        val a = act ?: return idle
        val s = t - a.at
        return if (s < 0 || s >= a.kind.sec) idle else a.kind.pose(stage, s, a.dir, idle)
    }

    internal fun eachBubble(put: (Double, Double, Double, Double) -> Unit) = bubbles.forEach { b ->
        val u = (now - b.at) / b.sec
        if (u < 0 || u >= 1) return@forEach
        val pop = clamp01((u - .84) / .16)
        put(b.x + 9 * sin(TAU * (1.25 * u + b.ph)), b.y - b.rise * u, b.r * lerp(.4, 1.0, ease(clamp01(u / .2))) * (1 + .15 * pop), clamp01(u / .14) * (1 - pop))
    }

    /** 화면이 켜져 있는 동안 시계를 돌린다. 가만히 있을 때는 초당 60번까지만 그린다. */
    internal suspend fun run() {
        val start = withFrameNanos { it } - nanos
        while (true) withFrameNanos { if (it - start - nanos >= FRAME_NANOS) nanos = it - start }
    }

    private companion object {
        val SIZES = doubleArrayOf(11.0, 7.2, 3.9)
        const val FRAME_NANOS = 12_000_000L
    }
}

/** [active] 가 아니면(장면 · 시트에 가려짐) 시계를 멈춘다. 앱이 뒤로 가도 멈춘다. */
@Composable
internal fun rememberBeetPetState(active: Boolean = true): BeetPetState {
    val still = rememberReduceMotion()
    val state = remember(still) { BeetPetState(still) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, active, lifecycle) { if (active && !still) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { state.run() } }
    return state
}

/** 비트 하나 — 폭에 맞춰 380×420 비율로 그린다. 귀 · 고리 · 물방울은 자리 밖으로 조금 나갈 수 있다. */
@Composable
internal fun BeetPet(look: BeetLook, state: BeetPetState, modifier: Modifier = Modifier, ambient: Boolean = true) {
    val sheet = rememberBeetSheet(look)
    val painter = remember { BeetPainter() }
    Canvas(modifier.aspectRatio(BEET_RATIO)) {
        val s = sheet ?: return@Canvas
        val k = size.width / 380f
        drawIntoCanvas { c ->
            val n = c.nativeCanvas
            n.save(); n.scale(k, k)
            painter.draw(n, s, state.pose(look.stage), if (state.still) 1.7 else state.now, ambient)
            state.eachBubble { x, y, r, o -> painter.bubble(n, x, y, r, o, if (look.stage > 3) look.bubble else BubbleTint.PEARL) }
            n.restore()
        }
    }
}

/** 그림 — 처음 한 번만 뒤에서 읽는다. 읽는 동안은 null. */
@Composable
internal fun rememberBeetSheet(look: BeetLook): BeetSheet? {
    val context = LocalContext.current.applicationContext
    val first = remember(look) { BeetSheets.cached(look) }
    val sheet by produceState(first, look) { value = first ?: withContext(Dispatchers.Default) { BeetSheets.load(context, look) } }
    // 금이 간 알을 미리 읽어 둔다 — 간식을 줘서 바뀌는 순간 빈 자리가 보이지 않게.
    LaunchedEffect(look) { if (look === BeetLook.EGG_WHOLE) withContext(Dispatchers.Default) { BeetSheets.load(context, BeetLook.EGG) } }
    return sheet?.takeIf { it.look === look } ?: first
}

internal const val BEET_RATIO = 380f / 420f

/** 멈춘 그림(고르는 칸 · 도감). */
@Composable
internal fun BeetStill(look: BeetLook, modifier: Modifier = Modifier) = BeetPet(look, remember { BeetPetState(still = true) }, modifier, ambient = false)
